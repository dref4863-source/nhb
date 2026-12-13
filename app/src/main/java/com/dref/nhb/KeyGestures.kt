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
 * ARREGLO DEL "DOBLE TOQUE" (esto era un fallo real):
 * El problema era que el 2 toques lleva SIEMPRE un "1 toque" delante (el primer
 * toque de la pareja), asi que al pulsar dos veces se disparaba la accion de
 * 1 toque Y la de 2 toques (se pisaban).
 *
 * Solucion (doble decision en dos fases, como hacen los remapeadores serios):
 *   1) Al soltar la tecla se espera una ventana corta (VENTANA_DOBLE_MS).
 *   2) Si en esa ventana llega un SEGUNDO toque  -> se ejecuta la accion de
 *      2 TOQUES y se CANCELA la de 1 toque.
 *   3) Si la ventana termina sin segundo toque -> recien ahi se ejecuta la
 *      accion de 1 TOQUE.
 * Resultado: pulsar una vez ejecuta SOLO 1 toque; pulsar dos veces ejecuta
 * SOLO 2 toques.
 *
 * FUENTES (solo las dos necesarias):
 *   - Accesibilidad -> volumen (y cualquier tecla estandar).
 *   - Hardware (getevent por Shizuku) -> Bixby.
 * Ambas se deduplican por si una tecla llega por las dos vias.
 */
object KeyGestures {

    /** Ventana para decidir entre 1 y 2 toques. */
    private const val VENTANA_DOBLE_MS = 400L

    /** A partir de aqui se considera pulsacion larga. */
    private const val LARGO_MS = 500L

    /** Para no contar dos veces la misma pulsacion que llega por dos vias. */
    private const val DEDUP_MS = 120L

    // --- estado por boton ---
    private val abajoEn = HashMap<Key, Long>()
    private val ultimaActividad = HashMap<Key, Long>()
    private val ultimaCancelada = HashMap<Key, Long>()
    private val primerToquePendiente = HashMap<Key, Long>()

    /** Ultima tecla detectada, para mostrarla en pantalla (diagnostico). */
    var ultimaTecla by mutableStateOf("(ninguna todavia)")
    @Volatile var ultimaTeclaMs: Long = 0L

    fun reset() {
        abajoEn.clear()
        ultimaActividad.clear()
        ultimaCancelada.clear()
        primerToquePendiente.clear()
    }

    /** Lanza directamente la accion de un boton (boton de prueba de la UI). */
    fun directo(ctx: Context, key: Key) {
        val a = Prefs.getAction(key, Gesture.TAP)
        if (a != Action.NONE) ActionExecutor.run(ctx, a, Prefs.getPayload(key, Gesture.TAP))
    }

    /** Fuente 1: servicio de accesibilidad (volumen y teclas estandar). */
    fun onAccessibilityKey(e: KeyEvent): Boolean {
        val ctx = AppCtx.ctx ?: return false
        val key = Key.byKeyCode(e.keyCode) ?: return false
        registrarTecla("${key.label} (accesibilidad, codigo ${e.keyCode})")
        procesarFuente(ctx, key, e.action == KeyEvent.ACTION_DOWN, e.repeatCount)
        return false // nunca consumir: solo observar
    }

    /** Fuente 2: hardware (/dev/input via Shizuku). Imprescindible para Bixby. */
    fun onHardware(ctx: Context, key: Key, pulsado: Boolean) {
        registrarTecla("${key.label} (hardware/${key.name})")
        procesarFuente(ctx, key, pulsado, 0)
    }

    // ------------------------------------------------------------------ interno

    private fun procesarFuente(ctx: Context, key: Key, abajo: Boolean, repeticiones: Int) {
        val ahora = SystemClock.elapsedRealtime()

        // Deduplicacion: si la misma pulsacion ya se proceso por la otra via
        // hace un instante, se ignora por completo.
        if (ahora - (ultimaActividad[key] ?: 0L) < DEDUP_MS) return
        ultimaActividad[key] = ahora

        if (abajo) {
            if (repeticiones == 0) {
                abajoEn[key] = ahora
                largoDisparado[key] = false
            }
            return
        }

        val inicio = abajoEn[key] ?: ahora
        val duracion = ahora - inicio
        abajoEn.remove(key)

        if (duracion >= LARGO_MS) {
            // Pulsacion larga: se ejecuta de inmediato y no participa en 1/2 toques.
            val largo = Prefs.getAction(key, Gesture.LONG)
            if (largo != Action.NONE) {
                Log.d("NHB", "boton=${key.name} gesto=LONG accion=$largo")
                ActionExecutor.run(ctx, largo, Prefs.getPayload(key, Gesture.LONG))
            }
            primerToquePendiente.remove(key)
            return
        }

        // Toque corto.
        // ¿Habia ya un primer toque esperando dentro de la ventana? Entonces
        // ESTE es el segundo toque: se cancela el "1 toque" y se hace "2 toques".
        val pendiente = primerToquePendiente[key]
        if (pendiente != null && (inicio - pendiente) <= VENTANA_DOBLE_MS) {
            primerToquePendiente.remove(key)
            dispararDoble(ctx, key)
            return
        }

        // Es el primer toque: se programa la accion de 1 TOQUE con un retardo,
        // para dar tiempo a que llegue (o no) un segundo toque.
        primerToquePendiente[key] = inicio
        ultimaCancelada[key] = inicio
        programarToqueUnico(ctx, key, inicio)
    }

    private fun programarToqueUnico(ctx: Context, key: Key, marca: Long) {
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            // Si la marca ya no es la ultima, este toque quedo cancelado
            // (llego un segundo toque y se ejecuto "2 toques").
            if (ultimaCancelada[key] != marca) return@postDelayed
            // Si hay un toque pendiente mas reciente, este ya no vale.
            if (primerToquePendiente[key] != marca) return@postDelayed
            // Si la tecla volvio a estar pulsada, tambien se descarta.
            if (abajoEn.containsKey(key)) return@postDelayed

            val accion = Prefs.getAction(key, Gesture.TAP)
            if (accion != Action.NONE) {
                Log.d("NHB", "boton=${key.name} gesto=TAP accion=$accion")
                ActionExecutor.run(ctx, accion, Prefs.getPayload(key, Gesture.TAP))
            }
        }, VENTANA_DOBLE_MS)
    }

    /** Se llama al detectar el segundo toque: cancela el 1 toque y hace el 2. */
    private fun dispararDoble(ctx: Context, key: Key) {
        ultimaCancelada[key] = -1L
        val accion = Prefs.getAction(key, Gesture.DOUBLE)
        if (accion != Action.NONE) {
            Log.d("NHB", "boton=${key.name} gesto=DOUBLE accion=$accion")
            ActionExecutor.run(ctx, accion, Prefs.getPayload(key, Gesture.DOUBLE))
        }
    }

    private fun registrarTecla(texto: String) {
        ultimaTecla = texto
        ultimaTeclaMs = SystemClock.elapsedRealtime()
    }
}