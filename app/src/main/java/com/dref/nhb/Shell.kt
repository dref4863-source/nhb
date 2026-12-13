package com.dref.nhb

import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.lang.reflect.Method

/**
 * Puente con Shizuku. Es OPCIONAL: la deteccion de botones NO lo necesita.
 * Solo se usa para acciones que requieren shell (captura, force-stop, etc.)
 * y para conceder el permiso READ_LOGS de forma comoda desde la propia app.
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