package com.dref.nhb

import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.lang.reflect.Method

/**
 * Ejecuta comandos shell con privilegios de Shizuku (uid 2000, sin root).
 *
 * Nota: en la version 13.1.5 del API de Shizuku, el metodo que crea procesos
 * (newProcess) NO es publico. Se invoca por reflexion; devuelve un objeto que
 * implementa java.lang.Process. Si el metodo no existe o cambia de firma, se
 * degrada de forma segura devolviendo null (la accion solo se marca como no
 * disponible en vez de romper la app).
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
        Shizuku.pingBinder()
    } catch (t: Throwable) {
        false
    }

    fun startProcess(cmd: String): Process? {
        return try {
            if (!Shizuku.pingBinder()) return null
            val m = newProcess ?: return null
            // newProcess(cmd: String[], env: String[]?, dir: String?)
            m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as? Process
        } catch (t: Throwable) {
            null
        }
    }

    /** Ejecuta y devuelve la salida; null si Shizuku no esta disponible. */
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