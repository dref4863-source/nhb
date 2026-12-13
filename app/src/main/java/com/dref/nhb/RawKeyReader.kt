package com.dref.nhb

import android.content.Context
import android.util.Log
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.regex.Pattern

/**
 * CAPTURA DEL HARDWARE (imprescindible para BIXBY).
 *
 * Motivo: el boton Bixby de este Note 9 emite el codigo Linux 0x2bf (703), que
 * NO esta mapeado en ningun .kl. Android, al no reconocerlo, lo DESCARTA y
 * nunca lo entrega ni a la app ni al servicio de accesibilidad.
 *
 * Un app normal no puede leer /dev/input, pero el proceso de Shizuku si: corre
 * como uid 2000 (shell), que pertenece al grupo "input". Por eso se lanza
 * `getevent -lt` A TRAVES DE SHIZUKU y se interpreta su salida.
 *
 * Para las teclas de volumen esta captura es REDUNDANTE (ya llegan por
 * accesibilidad); se acepta igualmente y el motor de gestos deduplica.
 *
 * NOTA: se lanza `getevent -lt` restringido a las teclas que nos interesan
 * (-S mostraria todos los switches; sin filtro es mas barato no pedir nada).
 */
object RawKeyReader {

    private const val TAG = "NHB-RAWKEY"
    private val RE = Pattern.compile("EV_KEY\\s+([0-9a-fA-F]+)\\s+(DOWN|UP)")

    @Volatile private var proceso: Process? = null
    @Volatile private var activo = false

    fun estaActivo(): Boolean = activo

    fun iniciar(ctx: Context) {
        if (activo) return
        if (!Shell.disponible()) {
            Log.w(TAG, "Shizuku no disponible: sin captura de hardware (Bixby no funcionara)")
            return
        }
        val p = Shell.startProcess("exec getevent -lt") ?: run {
            Log.w(TAG, "no se pudo lanzar getevent")
            return
        }
        proceso = p
        activo = true
        Log.i(TAG, "captura de hardware iniciada (getevent por Shizuku)")

        Thread {
            try {
                BufferedReader(InputStreamReader(p.inputStream)).use { r ->
                    while (true) {
                        val linea = r.readLine() ?: break
                        interpretar(ctx, linea)
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "captura terminada: ${t.message}")
            } finally {
                activo = false
                proceso = null
            }
        }.apply { isDaemon = true }.start()
    }

    fun detener() {
        activo = false
        try {
            proceso?.destroy()
        } catch (t: Throwable) {
        }
        proceso = null
    }

    /** Linea tipo: "[ 931188.61] /dev/input/event9: EV_KEY  02bf  DOWN" */
    private fun interpretar(ctx: Context, linea: String) {
        if (!linea.contains("EV_KEY")) return
        val m = RE.matcher(linea)
        if (!m.find()) return
        val hex = m.group(1) ?: return
        val abajo = m.group(2) == "DOWN"
        val codigo = try {
            Integer.parseInt(hex, 16)
        } catch (t: Throwable) {
            return
        }
        // Solo interesan las teclas que NO llegan por accesibilidad. En este equipo
        // eso es unicamente Bixby: el volumen ya lo entrega la accesibilidad, asi
        // que si lo procesasemos tambien aqui se contaria DOS veces (una por
        // cada via) y ademas gastaria de mas. De este modo las dos fuentes se
        // reparten el trabajo sin solaparse.
        val key = Key.byLinuxCode(codigo) ?: return
        if (key != Key.BIXBY) return
        KeyGestures.onHardware(ctx, key, abajo)
    }
}