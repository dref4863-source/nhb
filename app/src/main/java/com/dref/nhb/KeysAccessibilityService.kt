package com.dref.nhb

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Servicio de accesibilidad. En Android 10 es la unica via (sin root) para
 * recibir las teclas de hardware. Delega en KeyRouter, que decide el gesto.
 */
class KeysAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile var instance: KeysAccessibilityService? = null
    }

    override fun onServiceConnected() {
        instance = this
        // El servicio puede estar activo sin que la Activity se haya abierto:
        // aqui se deja todo listo para que las teclas se enruten igualmente.
        Prefs.init(applicationContext)
        AppCtx.ctx = applicationContext
        KeyRouter.handler = KeyGestureHandler
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) { /* no hace falta */ }

    override fun onInterrupt() { /* no hace falta */ }

    /** Aqui llegan las pulsaciones de teclas fisicas. */
    override fun onKeyEvent(event: KeyEvent?): Boolean {
        val e = event ?: return false
        Log.d("NHB-KEY", "recibida code=${e.keyCode} action=${e.action}")
        val h = KeyRouter.handler ?: return false
        return try {
            h.onKeyEvent(e)
        } catch (t: Throwable) {
            false
        }
    }

    /** Ejecuta un comando shell con privilegios de Shizuku. */
    fun runShell(cmd: String, cb: (Int, String) -> Unit) {
        try {
            val p = Shell.startProcess(cmd)
            if (p == null) {
                cb(-1, "sin shizuku")
                return
            }
            p.waitFor()
            cb(p.exitValue(), "")
        } catch (t: Throwable) {
            cb(-1, t.message ?: "error")
        }
    }
}