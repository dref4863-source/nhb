package com.dref.nhb

import rikka.shizuku.Shizuku
import java.io.BufferedReader

/** Ejecuta comandos shell con privilegios de Shizuku (uid 2000, sin root). */
object Shell {

    fun disponible(): Boolean = try {
        Shizuku.pingBinder()
    } catch (t: Throwable) {
        false
    }

    fun startProcess(cmd: String): Process? {
        return try {
            if (!Shizuku.pingBinder()) null
            else Shizuku.newProcess(arrayOf("sh", "-c", cmd), null, null)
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