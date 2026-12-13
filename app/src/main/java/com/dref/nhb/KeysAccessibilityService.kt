package com.dref.nhb

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Respaldo SIN Shizuku. Recibe las teclas de hardware por accesibilidad
 * (segun el equipo) y las enruta al mismo detector de gestos.
 * NO filtra ni consume las teclas: solo observa.
 */
class KeysAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile var instance: KeysAccessibilityService? = null
    }

    override fun onServiceConnected() {
        instance = this
        Log.i("NHB-KEY", "servicio de accesibilidad conectado")
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        val e = event ?: return false
        return try {
            KeyGestures.onKeyEvent(e)
        } catch (t: Throwable) {
            false
        }
    }
}