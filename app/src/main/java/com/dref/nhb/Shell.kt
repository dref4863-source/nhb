package com.dref.nhb

import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.lang.reflect.Method

/**
 * Puente con Shizuku.
 *
 * En esta version se usa SOLO para una cosa: lanzar `getevent` y poder leer
 * /dev/input (captura del hardware), que es la unica via de captar el boton
 * Bixby de este Note 9 (su codigo 0x2bf no esta mapeado en ningun .kl).
 *
 * En la version 13.1.5 del API de Shizuku, newProcess no es publico: se invoca
 * por reflexion. Si no esta disponible se degrada devolviendo null.
 */
object Shell {

    private val newProcess: Method? by lazy {
        try {
            val m = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            m.isAccessible = true
            m
        } catch (t: Throwable) {
            null
        }
    }

    fun disponible(): Boolean = try {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED
    } catch (t: Throwable) {
        false
    }

    fun startProcess(cmd: String): Process? {
        return try {
            if (!Shizuku.pingBinder()) return null
            val m = newProcess ?: return null
            m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as? Process
        } catch (t: Throwable) {
            null
        }
    }

    fun runViaShizuku(cmd: String): String? {
        val p = startProcess(cmd) ?: return null
        return try {
            val out = BufferedReader(p.inputStream.reader()).readText().trim()
            p.waitFor()
            out.ifBlank { "OK" }
        } catch (t: Throwable) {
            null
        }
    }
}