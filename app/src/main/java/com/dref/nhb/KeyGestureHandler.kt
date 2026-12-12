package com.dref.nhb

import android.os.SystemClock
import android.view.KeyEvent

/** Punto de enganche entre el servicio de accesibilidad y la logica de gestos. */
object KeyRouter {
    interface Handler {
        /** @return true si la tecla se ha consumido (no pasa a la app). */
        fun onKeyEvent(e: KeyEvent): Boolean
    }

    @Volatile var handler: Handler? = null
}

/**
 * Distingue 1 toque / 2 toques / pulsacion larga por cada boton y ejecuta
 * la accion configurada en preferencias.
 */
object KeyGestureHandler : KeyRouter.Handler {

    private const val DOBLE_MS = 320L
    private const val LARGO_MS = 500L

    private val downEn = HashMap<Int, Long>()
    private val ultimoTap = HashMap<Int, Long>()

    override fun onKeyEvent(e: KeyEvent): Boolean {
        val ctx = AppCtx.ctx ?: return false
        val btn = Buttons.ALL.firstOrNull { it.keyCode == e.keyCode } ?: return false
        if (!Prefs.enabled(btn.id)) return false

        val ahora = SystemClock.uptimeMillis()

        if (e.action == KeyEvent.ACTION_DOWN) {
            downEn[e.keyCode] = ahora
            return false
        }
        if (e.action != KeyEvent.ACTION_UP) return false

        val duracion = ahora - (downEn[e.keyCode] ?: ahora)
        val gesto: Gesture = when {
            duracion >= LARGO_MS -> Gesture.LONG
            ahora - (ultimoTap[e.keyCode] ?: 0L) < DOBLE_MS -> {
                ultimoTap[e.keyCode] = 0L
                Gesture.DOUBLE
            }
            else -> {
                ultimoTap[e.keyCode] = ahora
                Gesture.TAP
            }
        }

        val accion = Prefs.getAction(btn.id, gesto)
        if (accion == Action.NONE) return false

        android.util.Log.d("NHB-KEY", "gesto=${gesto.name} boton=${btn.id} accion=${accion.name}")
        ActionExecutor.perform(ctx, accion, Prefs.getPayload(btn.id, gesto))
        return true
    }
}