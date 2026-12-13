package com.dref.nhb

import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent

/**
 * Convierte pulsaciones (down/up) en gestos: 1 toque, 2 toques o pulsacion larga,
 * y lanza la accion configurada. Se alimenta de dos fuentes:
 *   1) el lector de logcat (principal, sin Shizuku)
 *   2) el servicio de accesibilidad (respaldo, sin Shizuku)
 * Si ambas estan activas, se ignora la accesibilidad mientras el logcat responda,
 * para no contar dos veces la misma pulsacion.
 */
object KeyGestures {

    private const val DOBLE_MS = 350L
    private const val LARGO_MS = 500L
    private const val DEDUP_MS = 150L

    private val abajoEn = HashMap<Key, Long>()
    private val ultimoTap = HashMap<Key, Long>()
    private val ultimoLogcat = HashMap<Key, Long>()

    /** Desde el lector de logcat. */
    fun onEvent(ctx: Context, key: Key, pulsado: Boolean) {
        val ahora = SystemClock.elapsedRealtime()
        ultimoLogcat[key] = ahora
        if (pulsado) {
            abajoEn[key] = ahora
            return
        }
        resolver(ctx, key, ahora)
    }

    /** Desde el servicio de accesibilidad (respaldo). */
    fun onKeyEvent(e: KeyEvent): Boolean {
        val ctx = AppCtx.ctx ?: return false
        val key = Key.byKeyCode(e.keyCode) ?: return false
        val ahora = SystemClock.elapsedRealtime()
        // Si el logcat acaba de ver esta tecla, es la misma pulsacion: se ignora.
        if (ahora - (ultimoLogcat[key] ?: 0L) < DEDUP_MS) return false
        if (e.action == KeyEvent.ACTION_DOWN) {
            abajoEn[key] = ahora
            return false
        }
        if (e.action != KeyEvent.ACTION_UP) return false
        resolver(ctx, key, ahora)
        return false // no consumir: solo observar
    }

    private fun resolver(ctx: Context, key: Key, ahora: Long) {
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
        Log.d("NHB", "boton=${key.name} gesto=${gesto.name} accion=${accion.name} payload=${Prefs.getPayload(key, gesto).take(40)}")
        ActionExecutor.run(ctx, accion, Prefs.getPayload(key, gesto))
    }
}