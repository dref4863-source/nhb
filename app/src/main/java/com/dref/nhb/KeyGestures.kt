package com.dref.nhb

import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Convierte las pulsaciones en gestos (1 toque / 2 toques / pulsacion larga)
 * y lanza la accion configurada.
 *
 * FUENTE PRINCIPAL: el servicio de accesibilidad (con filtrado de teclas),
 * que es exactamente el mismo mecanismo que usa Button Mapper. Es la unica
 * via que captura el volumen y Bixby en este equipo.
 * FUENTE SECUNDARIA: el lector de logcat (por si el equipo emite Btn_xxx).
 * Las dos fuentes se deduplican con DEDUP_MS para no contar doble.
 */
object KeyGestures {

    private const val DOBLE_MS = 400L
    private const val LARGO_MS = 450L
    private const val DEDUP_MS = 150L

    /** Se alimenta desde que la pantalla esta bloqueada, si la accion existe. */
    @Volatile var soloDesbloqueado = false

    /** ULTIMA tecla detectada, para verla en pantalla al momento (diagnostico). */
    var ultimaTecla by mutableStateOf("(ninguna todavia)")

    @Volatile var ultimaTeclaMs: Long = 0L

    private fun registrarTecla(texto: String) {
        ultimaTecla = texto
        ultimaTeclaMs = SystemClock.elapsedRealtime()
    }

    private val abajoEn = HashMap<Key, Long>()
    private val ultimoTap = HashMap<Key, Long>()
    private val ultimoAcc = HashMap<Key, Long>()
    private val ultimoLog = HashMap<Key, Long>()
    private val ultimoHw = HashMap<Key, Long>()
    private val abajoHw = HashMap<Key, Long>()

    /** Atajos: llama a la accion del GESTO 1 TOQUE (para pruebas). */
    fun directo(ctx: Context, key: Key) {
        val a = Prefs.getAction(key, Gesture.TAP)
        if (a != Action.NONE) ActionExecutor.run(ctx, a, Prefs.getPayload(key, Gesture.TAP))
    }

    /** Fuente principal: accesibilidad. */
    fun onAccessibilityKey(e: KeyEvent): Boolean {
        val ctx = AppCtx.ctx ?: return false
        val key = Key.byKeyCode(e.keyCode) ?: return false
        val ahora = SystemClock.elapsedRealtime()
        if (ahora - (ultimoLog[key] ?: 0L) < DEDUP_MS) return false
        ultimoAcc[key] = ahora
        Log.d("NHB-RAW", "tecla code=${e.keyCode} boton=${key.name} action=${e.action}")
        registrarTecla("${key.label} (${key.name}) — codigo ${e.keyCode}, accion ${e.action}")
        if (e.action == KeyEvent.ACTION_DOWN) {
            if (e.repeatCount == 0) abajoEn[key] = ahora
            return false
        }
        if (e.action != KeyEvent.ACTION_UP) return false
        resolver(ctx, key, ahora)
        return false // nunca consumir: solo observar
    }

    /**
     * FUENTE PRINCIPAL PARA BIXBY: eventos leidos del hardware por Shizuku.
     * Aqui no se deduplica contra la accesibilidad salvo para las teclas que
     * SI llegan por las dos vias (volumen): asi Bixby, que solo existe aqui,
     * nunca se pierde.
     */
    fun onHardware(ctx: Context, key: Key, pulsado: Boolean) {
        val ahora = SystemClock.elapsedRealtime()
        if (ahora - (ultimoAcc[key] ?: 0L) < DEDUP_MS) return
        ultimoHw[key] = ahora
        abajoHw[key] = if (pulsado) ahora else abajoHw[key]
        registrarTecla("${key.label} (HARDWARE/${key.name}) — ${if (pulsado) "DOWN" else "UP"}")
        if (pulsado) {
            abajoEn[key] = ahora
            return
        }
        resolver(ctx, key, ahora)
    }

    /** Fuente secundaria: lector de logcat. */
    fun onEvent(ctx: Context, key: Key, pulsado: Boolean) {
        val ahora = SystemClock.elapsedRealtime()
        if (ahora - (ultimoAcc[key] ?: 0L) < DEDUP_MS) return
        ultimoLog[key] = ahora
        Log.d("NHB-RAW", "logcat boton=${key.name} pulsado=$pulsado")
        registrarTecla("${key.label} (logcat) — pulsado=$pulsado")
        if (pulsado) {
            abajoEn[key] = ahora
            return
        }
        resolver(ctx, key, ahora)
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
        Log.d("NHB", "boton=${key.name} gesto=${gesto.name} duracion=${duracion}ms accion=${accion.name}")
        if (accion == Action.NONE) return
        ActionExecutor.run(ctx, accion, Prefs.getPayload(key, gesto))
    }
}