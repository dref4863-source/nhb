package com.dref.nhb

import android.content.Context
import android.os.SystemClock

/**
 * Convierte la secuencia de pulsaciones (down/up) que llega del logcat en
 * gestos: 1 toque, 2 toques o pulsacion larga; y lanza la accion configurada.
 *
 * Todo se ejecuta en el hilo del lector de logcat (no es el hilo de entrada del
 * sistema), asi que no puede colgar el dispositivo.
 */
object KeyGestures {

    private const val DOBLE_MS = 350L
    private const val LARGO_MS = 500L

    private val abajoEn = HashMap<Key, Long>()
    private val ultimoTap = HashMap<Key, Long>()

    fun onEvent(ctx: Context, key: Key, pulsado: Boolean) {
        val ahora = SystemClock.elapsedRealtime()

        if (pulsado) {
            abajoEn[key] = ahora
            return
        }

        val duracion = ahora - (abajoEn[key] ?: ahora)
        val gesto = when {
            duracion >= LARGO_MS -> Gesture.LONG
            ahora - (ultimoTap[key] ?: 0L) < DOBLE_MS -> {
                ultimoTap[key] = 0L
                Gesture.DOUBLE
            }
            else -> {
                ultimoTap[key] = ahora
                Gesture.TAP
            }
        }

        val accion = Prefs.getAction(key, gesto)
        if (accion == Action.NONE) return
        android.util.Log.d("NHB", "boton=${key.name} gesto=${gesto.name} accion=${accion.name} payload=${Prefs.getPayload(key, gesto).take(40)}")
        ActionExecutor.run(ctx, accion, Prefs.getPayload(key, gesto))
    }
}