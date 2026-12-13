package com.dref.nhb

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent

/**
 * Convierte las pulsaciones en gestos (1, 2, 3 toques o pulsacion larga) y
 * lanza la accion configurada.
 *
 * v0.9.0:
 *  - NUEVO gesto de 3 toques.
 *  - PERFIL POR APP: si la app en primer plano tiene acciones propias, se usan;
 *    si no, las generales (ver decidir()).
 *  - Se avisa a ActionExecutor de la app en primer plano.
 *
 * FUENTES: accesibilidad (volumen) y hardware/getevent (Bixby).
 */
object KeyGestures {

    private const val VENTANA_DOBLE_MS = 400L   // ventana para el 2º toque
    private const val VENTANA_TRIPLE_MS = 350L  // ventana extra para el 3er toque
    private const val LARGO_MS = 500L           // a partir de aqui, pulsacion larga

    private val abajoEn = HashMap<Key, Long>()
    private val pendiente = HashMap<Key, Long>()
    private val contador = HashMap<Key, Int>()

    @Volatile private var paqueteFrente: String? = null

    @Volatile var ultimaTecla: String = "(ninguna todavía)"
    @Volatile var ultimaTeclaMs: Long = 0L

    fun reset() {
        abajoEn.clear()
        pendiente.clear()
        contador.clear()
    }

    /** App en primer plano (lo envia el servicio de accesibilidad). */
    fun setFrente(pkg: String?) {
        paqueteFrente = pkg
    }

    /** Resuelve la accion segun el gesto y el perfil de la app en primer plano. */
    private fun decidir(key: Key, g: Gesture): Pair<Action, String> {
        val pkg = paqueteFrente
        if (pkg != null) {
            val a = Prefs.getActionPerfil(pkg, key, g)
            if (a != null) return Pair(a, Prefs.getPayloadPerfil(pkg, key, g))
        }
        return Pair(Prefs.getAction(key, g), Prefs.getPayload(key, g))
    }

    /** Fuente 1: servicio de accesibilidad (volumen y teclas estandar). */
    fun onAccessibilityKey(e: KeyEvent): Boolean {
        val ctx = AppCtx.ctx ?: return false
        val key = Key.byKeyCode(e.keyCode) ?: return false
        registrarTecla("${key.label} (accesibilidad, codigo ${e.keyCode})")
        procesarFuente(ctx, key, e.action == KeyEvent.ACTION_DOWN, e.repeatCount)
        return false
    }

    /** Fuente 2: hardware (/dev/input via Shizuku). Imprescindible para Bixby. */
    fun onHardware(ctx: Context, key: Key, pulsado: Boolean) {
        registrarTecla("${key.label} (hardware/${key.name})")
        procesarFuente(ctx, key, pulsado, 0)
    }

    // ------------------------------------------------------------------ interno

    private fun procesarFuente(ctx: Context, key: Key, abajo: Boolean, repeticiones: Int) {
        val ahora = SystemClock.elapsedRealtime()

        if (abajo) {
            if (repeticiones == 0) abajoEn[key] = ahora
            return
        }

        val inicio = abajoEn[key] ?: ahora
        val duracion = ahora - inicio
        abajoEn.remove(key)

        // --- Pulsacion larga: se ejecuta ya y no cuenta para 1/2/3 toques ---
        if (duracion >= LARGO_MS) {
            contador.remove(key)
            pendiente.remove(key)
            val (accion, payload) = decidir(key, Gesture.LONG)
            if (accion != Action.NONE) {
                Log.d("NHB", "boton=${key.name} gesto=LONG accion=$accion")
                ActionExecutor.run(ctx, accion, payload)
            }
            return
        }

        // --- Toque corto: cuenta y se programa la decision (1/2/3) ---
        val n = (contador[key] ?: 0) + 1
        contador[key] = n
        pendiente[key] = ahora
        programar(ctx, key, ahora, n)
    }

    /**
     * Programa la decision de gesto para el toque numero [n].
     *  - Si n==1: espera VENTANA_DOBLE_MS. Si no llega un 2º toque -> 1 toque.
     *  - Si n==2: espera VENTANA_TRIPLE_MS. Si no llega un 3er toque -> 2 toques.
     *  - Si n>=3: ejecuta 3 toques inmediatamente.
     */
    private fun programar(ctx: Context, key: Key, marca: Long, n: Int) {
        val espera = when {
            n >= 3 -> 0L
            n == 2 -> VENTANA_TRIPLE_MS
            else -> VENTANA_DOBLE_MS
        }
        Handler(Looper.getMainLooper()).postDelayed({
            // si el estado cambio (llego otro toque o se reinicio), este ya no vale
            if (pendiente[key] != marca) return@postDelayed
            if ((contador[key] ?: 0) != n) return@postDelayed
            contador.remove(key)
            pendiente.remove(key)
            val gesto = when (n) {
                1 -> Gesture.TAP
                2 -> Gesture.DOUBLE
                else -> Gesture.TRIPLE
            }
            val (accion, payload) = decidir(key, gesto)
            if (accion != Action.NONE) {
                Log.d("NHB", "boton=${key.name} gesto=$gesto accion=$accion")
                ActionExecutor.run(ctx, accion, payload)
            }
        }, espera)
    }

    private fun registrarTecla(texto: String) {
        ultimaTecla = texto
        ultimaTeclaMs = SystemClock.elapsedRealtime()
    }
}