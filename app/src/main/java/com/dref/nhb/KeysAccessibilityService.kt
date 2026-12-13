package com.dref.nhb

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Deteccion por accesibilidad (sin Shizuku).
 *
 * IMPORTANTE (fallo real del Android 10 de este equipo):
 * el atributo del XML NO se aplicaba al vincular (requestFilterKeyEvents=false),
 * asi que se FUERZA en tiempo de ejecucion (ver aplicarFlagsDeTeclado).
 *
 * v0.9.0: ademas usa los eventos TYPE_WINDOW_STATE_CHANGED para saber que APP
 * esta en primer plano (perfiles por app) y registra el servicio en
 * ActionExecutor (para navegacion, captura y bloquear pantalla).
 */
class KeysAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile var instance: KeysAccessibilityService? = null
    }

    override fun onServiceConnected() {
        instance = this
        ActionExecutor.servicio = this
        aplicarFlagsDeTeclado()
        KeyGestures.reset()
        try {
            RawKeyReader.iniciar(applicationContext)
        } catch (t: Throwable) {
        }
    }

    /** Fuerza el filtrado de teclas aunque el XML no se haya aplicado. */
    private fun aplicarFlagsDeTeclado() {
        try {
            val info: AccessibilityServiceInfo = serviceInfo ?: return
            // Necesitamos los eventos de ventana para saber la app en primer plano
            // (perfiles por app). Se mantiene el filtrado de teclas.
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
        ActionExecutor.detenerMacros()
        try {
            RawKeyReader.detener()
        } catch (t: Throwable) {
        }
        super.onDestroy()
    }

    /**
     * Eventos de ventana: se guarda el paquete en primer plano para los perfiles
     * por app. Ojo: cuando el evento lo origina NHB, se ignora.
     */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        try {
            if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                val pkg = event.packageName?.toString()
                if (pkg != null && pkg != packageName) {
                    KeyGestures.setFrente(pkg)
                }
            }
        } catch (t: Throwable) {
        }
    }

    override fun onInterrupt() {}

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        val e = event ?: return false
        return try {
            KeyGestures.onAccessibilityKey(e)
        } catch (t: Throwable) {
            false
        }
    }
}