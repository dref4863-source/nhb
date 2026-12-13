package com.dref.nhb

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Interfaz de NHB (v0.9.0) con VISTAS NATIVAS (sin Compose, para que el APK siga
 * siendo diminuto).
 *
 * Novedades de esta version:
 *  - 3 toques ademas de 1, 2 y pulsacion larga.
 *  - Selector de accion AGRUPADO (linterna, navegacion, abrir, Operit, sistema, macro).
 *  - "Abrir app": se ELIGE de la lista de apps instaladas (antes habia que
 *    escribir el paquete exacto y por eso no funcionaba).
 *  - "Ejecutar workflow de Operit": se escribe el id (o se pone uno por defecto).
 *  - PERFILES POR APP: acciones distintas segun la app en primer plano.
 */
class MainActivity : Activity() {

    private lateinit var tvUltima: TextView
    private lateinit var contenedorBotones: LinearLayout
    private lateinit var contenedorPerfiles: LinearLayout

    /** null = acciones generales; si no, paquete del perfil que se esta editando. */
    private var perfilActivo: String? = null

    private val reloj = Handler(Looper.getMainLooper())
    private val cadaSegundo = object : Runnable {
        override fun run() {
            refrescarUltimaTecla()
            reloj.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCtx.ctx = applicationContext
        Prefs.init(this)
        setContentView(construirPantalla())
    }

    override fun onResume() {
        super.onResume()
        reloj.post(cadaSegundo)
    }

    override fun onPause() {
        super.onPause()
        reloj.removeCallbacks(cadaSegundo)
    }

    // ---------------------------------------------------------------- interfaz

    private fun construirPantalla(): View {
        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF101418.toInt())
            layoutParams = ViewGroup.LayoutParams(MATCH, MATCH)
        }

        raiz.addView(TextView(this).apply {
            text = "NHB · remapeo de botones"
            setTextColor(Color.WHITE)
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(14), dp(16), dp(14), dp(16))
            setBackgroundColor(0xFF1B2430.toInt())
        })

        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(24))
        }
        scroll.addView(col, ViewGroup.LayoutParams(MATCH, WRAP))
        raiz.addView(scroll, LinearLayout.LayoutParams(MATCH, MATCH))

        // --- Ultima tecla ---
        col.addView(tarjeta().apply {
            addView(etiqueta("ÚLTIMA TECLA DETECTADA", 0xFFFFC107.toInt()))
            tvUltima = TextView(this@MainActivity).apply {
                text = "(ninguna todavía)"
                setTextColor(0xFF64B5F6.toInt())
                textSize = 16f
                setPadding(0, dp(4), 0, 0)
            }
            addView(tvUltima)
        })

        // --- Estado ---
        col.addView(titulo("ESTADO"))
        col.addView(tarjeta().apply {
            addView(filaAccion("Accesibilidad (botones)", { abrirAccesibilidad() }))
            addView(separador())
            addView(filaAccion("Captura de hardware · Bixby (Shizuku)", { reintentarHardware() }))
        })

        // --- Linterna ---
        col.addView(titulo("LINTERNA"))
        col.addView(tarjeta().apply {
            orientation = LinearLayout.HORIZONTAL
            addView(botonLleno("ENCENDER", 0xFFFFB300.toInt(),
                { TorchController.encender(applicationContext) }),
                LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(View(this@MainActivity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(8), 0)
            })
            addView(botonContorno("Apagar", { TorchController.apagar(applicationContext) }),
                LinearLayout.LayoutParams(0, WRAP, 1f))
        })

        // --- Ambiento que se esta editando (general o perfil de app) ---
        col.addView(titulo("ÁMBITO DE EDICIÓN"))
        col.addView(tarjeta().apply {
            addView(TextView(this@MainActivity).apply {
                text = "Editas: ACCIONES GENERALES"
                setTextColor(0xFF4CAF50.toInt())
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                tag = "ambito"
            })
            addView(TextView(this@MainActivity).apply {
                text = "Los perfiles por app se configuran aquí abajo."
                setTextColor(0xFF9FB3C8.toInt())
                textSize = 12f
            })
        })

        // --- Botones y gestos ---
        col.addView(titulo("BOTONES Y GESTOS"))
        contenedorBotones = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(contenedorBotones)

        // --- Perfiles por app ---
        col.addView(titulo("PERFILES POR APP"))
        col.addView(tarjeta().apply {
            addView(TextView(this@MainActivity).apply {
                text = "Crea un perfil para que un boton haga cosas distintas " +
                        "cuando estas en una app concreta."
                setTextColor(0xFF9FB3C8.toInt())
                textSize = 12f
            })
            addView(Button(this@MainActivity).apply {
                text = "Añadir perfil de app"
                setOnClickListener { elegirAppParaPerfil() }
            })
            contenedorPerfiles = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
            }
            addView(contenedorPerfiles)
        })

        dibujarBotones()
        dibujarPerfiles()
        return raiz
    }

    /** (Re)construye la lista de botones/gestos segun el ambito activo. */
    private fun dibujarBotones() {
        contenedorBotones.removeAllViews()
        Buttons.ALL.forEach { btn ->
            contenedorBotones.addView(tarjeta().apply {
                addView(TextView(this@MainActivity).apply {
                    text = btn.label
                    setTextColor(Color.WHITE)
                    textSize = 16f
                    setTypeface(null, Typeface.BOLD)
                })
                Gesture.entries.forEach { g ->
                    val (accion, tiene) = accionActual(btn.key, g)
                    addView(filaGesto(g.label, accion.label, tiene,
                        { abrirSelector(btn.key, g) }))
                    addView(separador())
                }
            })
        }
    }

    private fun accionActual(key: Key, g: Gesture): Pair<Action, Boolean> {
        val pkg = perfilActivo
        if (pkg != null) {
            val a = Prefs.getActionPerfil(pkg, key, g)
            if (a != null) return Pair(a, a != Action.NONE)
            return Pair(Prefs.getAction(key, g), false) // heredado
        }
        val a = Prefs.getAction(key, g)
        return Pair(a, a != Action.NONE)
    }

    private fun dibujarPerfiles() {
        contenedorPerfiles.removeAllViews()
        val lista = Prefs.perfiles()
        if (lista.isEmpty()) {
            contenedorPerfiles.addView(TextView(this).apply {
                text = "(no hay perfiles todavía)"
                setTextColor(0xFF7A8A99.toInt())
                textSize = 12f
                setPadding(0, dp(8), 0, 0)
            })
            return
        }
        lista.forEach { pkg ->
            val etiquetaApp = nombreApp(pkg)
            contenedorPerfiles.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(10), 0, dp(10))
                addView(TextView(this@MainActivity).apply {
                    text = etiquetaApp + "\n" + pkg
                    setTextColor(if (perfilActivo == pkg) 0xFF4CAF50.toInt() else Color.WHITE)
                    textSize = 13f
                }, LinearLayout.LayoutParams(0, WRAP, 1f))
                addView(Button(this@MainActivity).apply {
                    text = if (perfilActivo == pkg) "Editando" else "Editar"
                    setOnClickListener {
                        perfilActivo = if (perfilActivo == pkg) null else pkg
                        recrearVista()
                    }
                })
                addView(Button(this@MainActivity).apply {
                    text = "Borrar"
                    setOnClickListener {
                        Prefs.quitarPerfil(pkg)
                        if (perfilActivo == pkg) perfilActivo = null
                        recrearVista()
                    }
                })
            })
            contenedorPerfiles.addView(separador())
        }
    }

    // ------------------------------------------------------- hojas de dialogo

    /** Selector de accion agrupado por categorias. */
    private fun abrirSelector(key: Key, gesto: Gesture) {
        val botonLabel = Buttons.ALL.firstOrNull { it.key == key }?.label ?: key.label
        val acciones = Action.entries.toList()

        // Encabezados de grupo + opciones, todo como una sola lista con titulos.
        val etiquetas = ArrayList<String>()
        var ultimoGrupo: ActionGroup? = null
        for (a in acciones) {
            if (a.group != ultimoGrupo) {
                etiquetas.add("— ${a.group.label} —")
                ultimoGrupo = a.group
            }
            etiquetas.add(a.label)
        }
        // posicion real de cada accion dentro de la lista visible
        val posDeAccion = HashMap<Int, Int>() // indice visible -> indice de accion
        run {
            var vi = 0
            var ug: ActionGroup? = null
            for ((i, a) in acciones.withIndex()) {
                if (a.group != ug) { vi++; ug = a.group }
                posDeAccion[vi] = i
                vi++
            }
        }

        val actual = accionActual(key, gesto).first
        var seleccion = -1
        for ((vi, ai) in posDeAccion) if (acciones[ai] == actual) seleccion = vi

        val modo = if (perfilActivo == null) "" else " [${nombreApp(perfilActivo!!)}]"
        AlertDialog.Builder(this)
            .setTitle("Asignar a $botonLabel · ${gesto.label}$modo")
            .setSingleChoiceItems(etiquetas.toTypedArray(), seleccion) { dlg, which ->
                val ai = posDeAccion[which]
                if (ai == null) return@setSingleChoiceItems // era un titulo de grupo
                val a = acciones[ai]
                guardarAccion(key, gesto, a)
                dlg.dismiss()
                if (a.needsPayload) pedirPayload(key, gesto, a) else recrearVista()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun guardarAccion(key: Key, gesto: Gesture, a: Action) {
        val pkg = perfilActivo
        if (pkg == null) Prefs.setAction(key, gesto, a)
        else Prefs.setActionPerfil(pkg, key, gesto, a)
    }

    private fun pedirPayload(key: Key, gesto: Gesture, a: Action) {
        // Casos especiales con selector propio:
        if (a == Action.LAUNCH_APP) {
            elegirApp(key, gesto)
            return
        }
        if (a == Action.OPERIT_WORKFLOW) {
            elegirWorkflow(key, gesto)
            return
        }
        // Caso general: campo de texto.
        val campo = EditText(this).apply {
            hint = a.hint
            val pkg = perfilActivo
            setText(if (pkg == null) Prefs.getPayload(key, gesto)
                    else Prefs.getPayloadPerfil(pkg, key, gesto))
        }
        AlertDialog.Builder(this)
            .setTitle("${a.label}\n(${a.hint})")
            .setView(campo)
            .setPositiveButton("Guardar") { _, _ ->
                guardarPayload(key, gesto, campo.text.toString())
                recrearVista()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun guardarPayload(key: Key, gesto: Gesture, v: String) {
        val pkg = perfilActivo
        if (pkg == null) Prefs.setPayload(key, gesto, v)
        else Prefs.setPayloadPerfil(pkg, key, gesto, v)
    }

    /** Liste de apps instaladas con lanzador, para elegir una. */
    private fun elegirApp(key: Key, gesto: Gesture) {
        val pm = packageManager
        val apps = pm.getInstalledApplications(0)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
            .map { Pair(it.packageName, pm.getApplicationLabel(it).toString()) }
            .sortedBy { it.second.lowercase() }
        if (apps.isEmpty()) return

        val etiquetas = apps.map { "${it.second}\n${it.first}" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Elige la app para ${Buttons.ALL.firstOrNull{it.key==key}?.label} · ${gesto.label}")
            .setItems(etiquetas) { _, which ->
                guardarPayload(key, gesto, apps[which].first)
                recrearVista()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    /** Pide el id del workflow de Operit (con los tuyos como sugerencia). */
    private fun elegirWorkflow(key: Key, gesto: Gesture) {
        val campo = EditText(this).apply {
            hint = "id del workflow (ej. 27e0d3af)"
            val pkg = perfilActivo
            setText(if (pkg == null) Prefs.getPayload(key, gesto)
                    else Prefs.getPayloadPerfil(pkg, key, gesto))
        }
        AlertDialog.Builder(this)
            .setTitle("Workflow de Operit (id)")
            .setView(campo)
            .setPositiveButton("Guardar") { _, _ ->
                guardarPayload(key, gesto, campo.text.toString())
                recrearVista()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    /** Elegir una app para crear un perfil. */
    private fun elegirAppParaPerfil() {
        val pm = packageManager
        val apps = pm.getInstalledApplications(0)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
            .map { Pair(it.packageName, pm.getApplicationLabel(it).toString()) }
            .sortedBy { it.second.lowercase() }
        if (apps.isEmpty()) return
        val etiquetas = apps.map { "${it.second}\n${it.first}" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Perfil para ¿que app?")
            .setItems(etiquetas) { _, which ->
                val pkg = apps[which].first
                perfilActivo = pkg
                recrearVista()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // -------------------------------------------------------- estados y acciones

    private fun refrescarUltimaTecla() {
        tvUltima.text = KeyGestures.ultimaTecla
        val ms = KeyGestures.ultimaTeclaMs
        if (ms > 0) {
            val seg = (SystemClock.elapsedRealtime() - ms) / 1000
            tvUltima.text = "${KeyGestures.ultimaTecla}  (hace ${seg} s)"
        }
    }

    private fun accesibilidadActiva(): Boolean {
        val esperado = "$packageName/${KeysAccessibilityService::class.java.name}"
        val activos = try {
            Settings.Secure.getString(
                contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
        } catch (t: Throwable) {
            null
        } ?: return false
        return activos.split(':').any { it.equals(esperado, true) }
    }

    private fun abrirAccesibilidad() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (t: Throwable) {
        }
    }

    private fun reintentarHardware() {
        RawKeyReader.detener()
        RawKeyReader.iniciar(applicationContext)
    }

    private fun recrearVista() {
        setContentView(construirPantalla())
    }

    private fun nombreApp(pkg: String): String = try {
        val ai = packageManager.getApplicationInfo(pkg, 0)
        packageManager.getApplicationLabel(ai).toString()
    } catch (t: Throwable) {
        pkg
    }

    // ---------------------------------------------------------------- ayudantes UI

    private fun tarjeta(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(0xFF1A2330.toInt())
        setPadding(dp(12), dp(12), dp(12), dp(12))
        layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(8) }
    }

    private fun titulo(t: String): TextView = TextView(this).apply {
        text = t
        setTextColor(0xFF9FB3C8.toInt())
        textSize = 12f
        setTypeface(null, Typeface.BOLD)
        setPadding(0, dp(10), 0, dp(6))
    }

    private fun etiqueta(t: String, color: Int): TextView = TextView(this).apply {
        text = t
        setTextColor(color)
        textSize = 12f
        setTypeface(null, Typeface.BOLD)
    }

    private fun separador(): View = View(this).apply {
        setBackgroundColor(0xFF22303C.toInt())
        layoutParams = LinearLayout.LayoutParams(MATCH, 1)
            .apply { topMargin = dp(8); bottomMargin = dp(8) }
    }

    private fun filaAccion(texto: String, onClick: () -> Unit): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
            addView(TextView(this@MainActivity).apply {
                text = texto
                setTextColor(Color.WHITE)
                textSize = 14f
            }, LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(Button(this@MainActivity).apply {
                text = "Abrir"
                setOnClickListener { onClick() }
            })
        }

    private fun filaGesto(
        gesto: String, accion: String, tieneAccion: Boolean, onClick: () -> Unit
    ): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(12), 0, dp(12))
        isClickable = true
        setOnClickListener { onClick() }
        addView(TextView(this@MainActivity).apply {
            text = gesto
            setTextColor(0xFF9FB3C8.toInt())
            textSize = 14f
        }, LinearLayout.LayoutParams(0, WRAP, 1f))
        addView(TextView(this@MainActivity).apply {
            text = accion
            setTextColor(if (tieneAccion) 0xFF64B5F6.toInt() else 0xFF7A8A99.toInt())
            textSize = 14f
        })
    }

    private fun botonLleno(texto: String, color: Int, onClick: () -> Unit): Button =
        Button(this).apply {
            text = texto
            setBackgroundColor(color)
            setTextColor(Color.BLACK)
            setOnClickListener { onClick() }
        }

    private fun botonContorno(texto: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = texto
            setOnClickListener { onClick() }
        }

    private fun dp(n: Int): Int = (n * resources.displayMetrics.density).toInt()

    companion object {
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    }
}