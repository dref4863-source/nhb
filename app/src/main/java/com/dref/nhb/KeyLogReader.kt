package com.dref.nhb

import android.content.Context
import android.util.Log
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.regex.Pattern

/**
 * Lee los logs del sistema con Shizuku y detecta las pulsaciones de botones.
 * Es el MISMO metodo que usa Button Mapper (logcat -s InputReader:D WindowManager:D).
 *
 * Formatos que maneja:
 *   InputReader: Btn_bixby(0): value=1 when=...
 *   InputReader: Btn_vol_up(0): value=1 when=...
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
        val cmd = "logcat -T 200 -s InputReader:D WindowManager:D"
        val p = Shell.startProcess(cmd)
        if (p == null) {
            Log.w(TAG, "no se pudo lanzar logcat (Shizuku no disponible)")
            return
        }
        proceso = p
        Log.i(TAG, "logcat iniciado")
        val t = Thread {
            try {
                BufferedReader(InputStreamReader(p.inputStream)).use { r ->
                    var linea: String?
                    while (r.readLine().also { linea = it } != null) {
                        procesar(ctx, linea!!)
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

    private fun procesar(ctx: Context, linea: String) {
        // 1) Pulsaciones de boton fisico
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
        // 2) Fallback: keycode del WindowManager
        val k = RE_KEYCODE.matcher(linea)
        if (k.find()) {
            val code = k.group(1)?.toIntOrNull() ?: return
            Key.byKeyCode(code)?.let { KeyGestures.onEvent(ctx, it, true) }
        }
    }
}