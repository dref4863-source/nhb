package com.dref.nhb

import android.content.Context
import android.util.Log
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.regex.Pattern

/**
 * FUENTE SECUNDARIA de deteccion (sin Shizuku): lee los logs del sistema.
 *
 * En este Note 9 la deteccion real la hace el servicio de accesibilidad (con
 * filtrado de teclas), y NO se ha observado ninguna linea "Btn_vol_up" ni
 * "keycode=" en los logs. Aun asi, se mantiene este lector porque:
 *   - registra TODO en el log "NHB-RAW" (diagnostico),
 *   - en otros equipos/versiones si aparecen las lineas Btn_xxx,
 *   - y aporta un respaldo cuando el usuario no quiere activar accesibilidad.
 *
 * Se lanza `logcat -s InputReader:D WindowManager:D` (necesita READ_LOGS).
 */
object KeyLogReader {

    private const val TAG = "NHB"
    private val RE_BTN = Pattern.compile("Btn_([a-z_0-9]+)")
    private val RE_VALUE = Pattern.compile("value=(\\d)")

    @Volatile private var proceso: Process? = null

    fun iniciar(ctx: Context) {
        if (proceso != null) return
        val p: Process = try {
            ProcessBuilder("logcat", "-s", "InputReader:D", "WindowManager:D")
                .redirectErrorStream(true)
                .start()
        } catch (t: Throwable) {
            Log.e(TAG, "no se pudo lanzar logcat: ${t.message}")
            return
        }
        proceso = p
        Log.i(TAG, "logcat iniciado (pid=${pidDe(p)})")
        val hilo = Thread {
            try {
                BufferedReader(InputStreamReader(p.inputStream)).use { r ->
                    while (true) {
                        val linea = r.readLine() ?: break
                        procesar(ctx, linea)
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "lector terminado: ${t.message}")
            } finally {
                proceso = null
            }
        }
        hilo.isDaemon = true
        hilo.start()
    }

    fun detener() {
        try {
            proceso?.destroy()
        } catch (t: Throwable) {
        }
        proceso = null
    }

    fun activo(): Boolean = proceso != null

    private fun pidDe(p: Process): Long = try {
        val f = p.javaClass.getDeclaredField("pid")
        f.isAccessible = true
        f.getLong(p)
    } catch (t: Throwable) {
        -1
    }

    private fun procesar(ctx: Context, linea: String) {
        val m = RE_BTN.matcher(linea)
        if (!m.find()) return
        val raw = m.group(1) ?: return
        val key = Key.byLogName("Btn_$raw") ?: return
        val vm = RE_VALUE.matcher(linea)
        val presionado = !vm.find() || vm.group(1) == "1"
        KeyGestures.onEvent(ctx, key, presionado)
    }
}