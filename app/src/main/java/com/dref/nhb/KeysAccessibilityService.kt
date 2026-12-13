package com.dref.nhb

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Deteccion por accesibilidad (sin Shizuku). Es la via que SI recibe las teclas
 * de hardware en este Note 9 (incluido Bixby): es el MISMO mecanismo que usa
 * Button Mapper, que aparece en el sistema con requestFilterKeyEvents=true.
 *
 * IMPORTANTE (fallo detectado con datos reales el 2026-12-12):
 * En este Android 10 el atributo "android:accessibilityFlags" del XML NO se
 * aplicaba al vincular el servicio (quedaba "requestFilterKeyEvents=false",
 * capabilities=0) y por eso onKeyEvent NUNCA se invocaba. La solucion es
 * forzar el flag FLAG_REQUEST_FILTER_KEY_EVENTS EN TIEMPO DE EJECUCION,
 * reasignando serviceInfo dentro de onServiceConnected.
 *
 * Ademas este servicio se registra en ActionExecutor: asi las acciones de
 * navegacion (atras, inicio, recientes...) se hacen por accesibilidad, que es
 * lo que funciona de verdad, sin depender de Shizuku.
 */
class KeysAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile var instance: KeysAccessibilityService? = null
    }

    override fun onServiceConnected() {
        instance = this
        ActionExecutor.servicio = this
        aplicarFlagsDeTeclado()
        // Captura del hardware (imprescindible para Bixby): lee /dev/input
        // a traves de Shizuku. Si Shizuku no esta, no pasa nada: el resto de
        // botones siguen funcionando por accesibilidad.
        try {
            RawKeyReader.iniciar(applicationContext)
        } catch (t: Throwable) {
        }
    }

    /** Fuerza el filtrado de teclas aunque el XML no se haya aplicado. */
    private fun aplicarFlagsDeTeclado() {
        try {
            val info: AccessibilityServiceInfo = serviceInfo ?: return
            info.flags = info.flags or
                    AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
            info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            info.notificationTimeout = 0
            serviceInfo = info
            Log.i("NHB-KEY", "conectado; flags=0x" +
                    Integer.toHexString(serviceInfo.flags) +
                    " filtradoTeclas=" + ((serviceInfo.flags and
                    AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS) != 0))
        } catch (t: Throwable) {
            Log.e("NHB-KEY", "no se pudieron fijar los flags: ${t.message}")
        }
    }

    override fun onDestroy() {
        instance = null
        if (ActionExecutor.servicio === this) ActionExecutor.servicio = null
        try {
            RawKeyReader.detener()
        } catch (t: Throwable) {
        }
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        val e = event ?: return false
        Log.d("NHB-KEY", "tecla nombre=${e.keyCode} action=${e.action} repeat=${e.repeatCount}")
        return try {
            KeyGestures.onAccessibilityKey(e)
        } catch (t: Throwable) {
            false
        }
    }
}