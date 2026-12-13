package com.dref.nhb

import android.content.Context
import android.util.Log
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.regex.Pattern

/**
 * DETECCION PRINCIPAL (sin Shizuku ni root).
 *
 * Lanza el propio proceso `logcat -s InputReader:D WindowManager:D` con la app
 * misma: funciona en cuanto la app tiene el permiso READ_LOGS concedido UNA vez
 * (`pm grant com.dref.nhb android.permission.READ_LOGS`), exactamente igual que
 * hace Button Mapper. No hace falta Shizuku para esto.
 *
 * Formatos que maneja:
 *   InputReader: Btn_bixby(0): value=1 when=...
 *   InputReader: Btn_touch(5): value=1 when=...
 *   WindowManager: interceptKeyTq keycode=3
 */
object KeyLogReader {

    private const val TAG = "NHB"
    private val RE_BTN = Pattern.compile("Btn_([a-z_0-9]+)")
    private val RE_VALUE = Pattern.compile("value=(\\d)")
    private val RE_KEYCODE = Pattern.compile("interceptKeyTq keycode=(\\d+)")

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
        val t = Thread {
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
        t.isDaemon = true
        t.start()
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
        if (m.find()) {
            val nombre = m.group(1) ?: return
            val key = Key.byName("Btn_$nombre") ?: return
            val vm = RE_VALUE.matcher(linea)
            val presionado = !vm.find() || vm.group(1) == "1"
            Log.d("NHB-RAW", "$nombre pulsado=$presionado | $linea")
            KeyGestures.onEvent(ctx, key, presionado)
            return
        }
        val k = RE_KEYCODE.matcher(linea)
        if (k.find()) {
            val code = k.group(1)?.toIntOrNull() ?: return
            Key.byKeyCode(code)?.let { KeyGestures.onEvent(ctx, it, true) }
        }
    }
}