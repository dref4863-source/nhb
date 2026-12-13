package com.dref.nhb

import android.content.Context
import android.util.Log
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.regex.Pattern

/**
 * CAPTURA AVANZADA: lee las pulsaciones DIRECTAMENTE DEL HARDWARE.
 *
 * Por que hace falta: en este Note 9 el boton Bixby emite el codigo Linux
 * 0x2bf (703), que NO esta mapeado en ningun fichero .kl del sistema. Al no
 * estar mapeado, Android lo descarta y NUNCA lo entrega a la app ni al servicio
 * de accesibilidad. Se ha comprobado con datos:
 *   - `getevent -lt` SI muestra "EV_KEY 02bf DOWN/UP" en /dev/input/event9
 *     cuando se pulsa Bixby.
 *   - el servicio de accesibilidad, en cambio, solo recibe 24 (volumen).
 *
 * Un app normal no puede leer /dev/input, pero Shizuku SI: su proceso corre
 * como uid 2000 (shell), que pertenece al grupo "input". Por eso se lanza
 * `getevent -lt` A TRAVES DE SHIZUKU y se interpreta su salida.
 *
 * Sin Shizuku, esta funcion simplemente no se activa (el resto de botones
 * -volumen, sobre todo- siguen funcionando por accesibilidad).
 */
object RawKeyReader {

    private const val TAG = "NHB-RAWKEY"
    private val RE = Pattern.compile("EV_KEY\\s+([0-9a-fA-F]+)\\s+(DOWN|UP)")

    @Volatile private var proceso: Process? = null
    @Volatile private var activo = false

    fun estaActivo(): Boolean = activo

    /** Lanza `getevent -lt` con Shizuku y empieza a interpretar su salida. */
    fun iniciar(ctx: Context) {
        if (activo) return
        if (!Shell.disponible()) {
            Log.w(TAG, "Shizuku no esta disponible: no se puede leer el hardware")
            return
        }
        val p = Shell.startProcess("exec getevent -lt") ?: run {
            Log.w(TAG, "no se pudo lanzar getevent por Shizuku")
            return
        }
        proceso = p
        activo = true
        Log.i(TAG, "getevent iniciado por Shizuku (captura del hardware)")

        val hilo = Thread {
            try {
                BufferedReader(InputStreamReader(p.inputStream)).use { r ->
                    while (true) {
                        val linea = r.readLine() ?: break
                        interpretar(ctx, linea)
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "lector de hardware terminado: ${t.message}")
            } finally {
                activo = false
                proceso = null
                Log.w(TAG, "captura de hardware detenida")
            }
        }
        hilo.isDaemon = true
        hilo.start()
    }

    fun detener() {
        activo = false
        try {
            proceso?.destroy()
        } catch (t: Throwable) {
        }
        proceso = null
        // Por si quedase suelto algun getevent dentro del proceso de Shizuku.
        try {
            Shell.startProcess("killall getevent")
        } catch (t: Throwable) {
        }
    }

    /** Una linea tipo: "[ 931188.61] /dev/input/event9: EV_KEY  02bf  DOWN" */
    private fun interpretar(ctx: Context, linea: String) {
        if (!linea.contains("EV_KEY")) return
        val m = RE.matcher(linea) ?: return
        if (!m.find()) return
        val hex = m.group(1) ?: return
        val abajo = m.group(2) == "DOWN"
        val codigo = try {
            Integer.parseInt(hex, 16)
        } catch (t: Throwable) {
            return
        }
        val key = Key.byLinuxCode(codigo) ?: run {
            Log.d(TAG, "codigo de hardware sin mapear: $hex ($codigo)")
            return
        }
        Log.d("NHB-KEY", "HARDWARE codigo=$hex ($codigo) boton=${key.name} down=$abajo")
        KeyGestures.onHardware(ctx, key, abajo)
    }
}