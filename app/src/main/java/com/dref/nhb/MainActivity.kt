package com.dref.nhb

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
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.app.Activity

/**
 * Interfaz de NHB con VISTAS NATIVAS de Android (v0.8.0).
 *
 * Antes se usaba Jetpack Compose, que añadia ~40 MB de codigo al APK y lo
 * dejaba en ~50 MB. Con vistas nativas (LinearLayout, TextView, Button...) el
 * APK baja a unos pocos MB, porque no hay que empaquetar ninguna libreria de
 * interfaz.
 *
 * Se construye la pantalla a mano, sin XML, para que sea facil de leer.
 */
class MainActivity : Activity() {

    private lateinit var tvUltima: TextView
    private lateinit var puntoAcc: TextView
    private lateinit var estadoAcc: TextView
    private lateinit var puntoHw: TextView
    private lateinit var estadoHw: TextView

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
        refrescarEstado()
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

        // --- Barra de titulo ---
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

        // --- 0) Ultima tecla detectada ---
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

        // --- 1) Estado (solo dos: accesibilidad y hardware) ---
        col.addView(titulo("ESTADO"))
        col.addView(tarjeta().apply {
            puntoAcc = punto()
            estadoAcc = estadoTexto()
            addView(filaEstado(
                "Accesibilidad (volumen, navegación)",
                puntoAcc, estadoAcc,
                "Activar", { abrirAccesibilidad() }
            ))
            addView(separador())
            puntoHw = punto()
            estadoHw = estadoTexto()
            addView(filaEstado(
                "Captura de hardware · Bixby (Shizuku)",
                puntoHw, estadoHw,
                "Reintentar", { reintentarHardware() }
            ))
        })

        // --- 2) Linterna ---
        col.addView(titulo("LINTERNA"))
        col.addView(tarjeta().apply {
            orientation = LinearLayout.HORIZONTAL
            addView(botonLleno("ENCENDER", 0xFFFFB300.toInt(), { TorchController.encender(applicationContext) }),
                LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(View(this@MainActivity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(8), 0)
            })
            addView(botonContorno("Apagar", { TorchController.apagar(applicationContext) }),
                LinearLayout.LayoutParams(0, WRAP, 1f))
        })

        // --- 3) Botones y gestos ---
        col.addView(titulo("BOTONES Y GESTOS"))
        Buttons.ALL.forEach { btn ->
            col.addView(tarjeta().apply {
                addView(TextView(this@MainActivity).apply {
                    text = btn.label
                    setTextColor(Color.WHITE)
                    textSize = 16f
                    setTypeface(null, Typeface.BOLD)
                })
                Gesture.entries.forEach { g ->
                    val actual = Prefs.getAction(btn.key, g)
                    addView(filaGesto(g.label, actual.label,
                        actual != Action.NONE,
                        { abrirSelector(btn.key, g) }))
                    addView(separador())
                }
            })
        }

        return raiz
    }

    /** Panel con fondo y esquinas redondeadas. */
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

    private fun punto(): TextView = TextView(this).apply {
        text = "●"
        textSize = 14f
        setTextColor(0xFFF44336.toInt())
    }

    private fun estadoTexto(): TextView = TextView(this).apply {
        text = "DESACTIVADO"
        setTextColor(0xFFF44336.toInt())
        textSize = 11f
    }

    private fun separador(): View = View(this).apply {
        setBackgroundColor(0xFF22303C.toInt())
        layoutParams = LinearLayout.LayoutParams(MATCH, 1).apply { topMargin = dp(8); bottomMargin = dp(8) }
    }

    private fun filaEstado(
        texto: String, punto: TextView, estado: TextView,
        etiquetaBoton: String, onClick: () -> Unit
    ): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(punto, LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(10) })
        addView(LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@MainActivity).apply {
                text = texto
                setTextColor(Color.WHITE)
                textSize = 14f
            })
            addView(estado)
        }, LinearLayout.LayoutParams(0, WRAP, 1f))
        addView(Button(this@MainActivity).apply {
            text = etiquetaBoton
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

    // -------------------------------------------------------- estados y acciones

    private fun refrescarUltimaTecla() {
        tvUltima.text = KeyGestures.ultimaTecla
        val ms = KeyGestures.ultimaTeclaMs
        if (ms > 0) {
            val seg = (SystemClock.elapsedRealtime() - ms) / 1000
            tvUltima.text = "${KeyGestures.ultimaTecla}  (hace ${seg} s)"
        }
    }

    private fun refrescarEstado() {
        val acc = accesibilidadActiva()
        puntoAcc.setTextColor(if (acc) 0xFF4CAF50.toInt() else 0xFFF44336.toInt())
        estadoAcc.text = if (acc) "ACTIVO" else "DESACTIVADO (pulsa Activar)"
        estadoAcc.setTextColor(if (acc) 0xFF4CAF50.toInt() else 0xFFF44336.toInt())

        val hw = RawKeyReader.estaActivo()
        puntoHw.setTextColor(if (hw) 0xFF4CAF50.toInt() else 0xFFF44336.toInt())
        estadoHw.text = if (hw) "ACTIVO" else "DESACTIVADO (pulsa Reintentar)"
        estadoHw.setTextColor(if (hw) 0xFF4CAF50.toInt() else 0xFFF44336.toInt())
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
        refrescarEstado()
    }

    /** Selector de accion: dialogo nativo a pantalla completa, LINterna arriba. */
    private fun abrirSelector(key: Key, gesto: Gesture) {
        val botonLabel = Buttons.ALL.firstOrNull { it.key == key }?.label ?: key.label
        val acciones = Action.entries
        val etiquetas = acciones.map { it.label }.toTypedArray()
        val actual = Prefs.getAction(key, gesto)

        android.app.AlertDialog.Builder(this)
            .setTitle("Asignar a $botonLabel · ${gesto.label}")
            .setSingleChoiceItems(etiquetas, acciones.indexOf(actual)) { dlg, which ->
                val a = acciones[which]
                Prefs.setAction(key, gesto, a)
                dlg.dismiss()
                if (a.needsPayload) pedirPayload(key, gesto)
                else { findViewById<View>(android.R.id.content).post { recrearVista() } }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun pedirPayload(key: Key, gesto: Gesture) {
        val campo = android.widget.EditText(this).apply {
            setText(Prefs.getPayload(key, gesto))
            hint = "paquete de app o URL"
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("Dato extra")
            .setView(campo)
            .setPositiveButton("Guardar") { _, _ ->
                Prefs.setPayload(key, gesto, campo.text.toString())
                recrearVista()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    /** Reconstruye la pantalla para reflejar los cambios de accion. */
    private fun recrearVista() {
        setContentView(construirPantalla())
        refrescarEstado()
    }

    private fun dp(n: Int): Int = (n * resources.displayMetrics.density).toInt()

    companion object {
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    }
}