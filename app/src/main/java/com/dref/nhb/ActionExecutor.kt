package com.dref.nhb

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent

/**
 * Ejecuta las acciones configuradas (v0.9.0, nivel avanzado).
 *
 * REGLA DE ORO: nada de trabajo pesado en el hilo de entrada ni en el de UI;
 * cada accion va en su propio hilo daemon (asi no se cuelga nada).
 *
 * Se usan tres mecanismos:
 *  - Acciones globales de accesibilidad (navegacion, captura, bloquear).
 *  - Shizuku (uid shell 2000) para lo que un app normal no puede: leer /dev/input,
 *    alternar WiFi/Bluetooth/DND, comandos de shell y, si hace falta, lanzar
 *    actividades saltandose la restriccion de "background activity start".
 *  - Intents normales (abrir apps/URLs y hablar con Operit).
 */
object ActionExecutor {

    /** Lo fija KeysAccessibilityService al conectarse. */
    @Volatile var servicio: AccessibilityService? = null

    private val macroActiva = HashMap<String, Boolean>()

    fun run(ctx: Context, action: Action, payload: String = "") {
        Thread {
            try {
                ejecutar(ctx, action, payload)
            } catch (t: Throwable) {
            }
        }.apply { isDaemon = true }.start()
    }

    fun detenerMacros() {
        macroActiva.clear()
    }

    @SuppressLint("MissingPermission")
    private fun ejecutar(ctx: Context, action: Action, payload: String) {
        when (action) {
            Action.NONE -> {}

            // --- Linterna ---
            Action.FLASHLIGHT -> TorchController.alternar(ctx)
            Action.FLASHLIGHT_ON -> TorchController.encender(ctx)
            Action.FLASHLIGHT_OFF -> TorchController.apagar(ctx)

            // --- Navegacion ---
            Action.BACK -> global(AccessibilityService.GLOBAL_ACTION_BACK)
            Action.HOME -> global(AccessibilityService.GLOBAL_ACTION_HOME)
            Action.RECENTS -> global(AccessibilityService.GLOBAL_ACTION_RECENTS)

            // --- Abrir (CORREGIDO) ---
            Action.OPEN_CAMERA -> abrir(ctx, Intent("android.media.action.IMAGE_CAPTURE"))
            Action.OPEN_SETTINGS -> abrir(ctx, Intent(Settings.ACTION_SETTINGS))
            Action.LAUNCH_APP -> abrirApp(ctx, payload)
            Action.OPEN_URL -> abrirUrl(ctx, payload)

            // --- Operit ---
            Action.OPERIT_WORKFLOW -> operitWorkflow(payload)
            Action.OPERIT_ACTION -> enviarAOperit(payload)
            Action.OPERIT_JS -> operitJs(payload)

            // --- Sistema ---
            Action.SCREENSHOT -> global(9)  // GLOBAL_ACTION_TAKE_SCREENSHOT (API 28+)
            Action.LOCK_SCREEN -> global(8) // GLOBAL_ACTION_LOCK_SCREEN (API 28+)
            Action.TOGGLE_WIFI -> shell("svc wifi " + (if (wifiEncendido(ctx)) "disable" else "enable"))
            Action.TOGGLE_BT -> shell("svc bluetooth " + (if (btEncendido(ctx)) "disable" else "enable"))
            Action.TOGGLE_DND -> shell("cmd notification set_dnd " + (if (dndActivo(ctx)) "off" else "on"))
            Action.TOGGLE_ROTATION -> {
                val actual = settingsGet(ctx, "system", "accelerometer_rotation")
                settingsPut(ctx, "system", "accelerometer_rotation", if (actual == "1") "0" else "1")
            }
            Action.MEDIA_PLAY_PAUSE -> keyevent(85)
            Action.MEDIA_NEXT -> keyevent(87)
            Action.MEDIA_PREV -> keyevent(88)
            Action.VOL_UP_10 -> ajustarVolumen(ctx, +1)
            Action.VOL_DOWN_10 -> ajustarVolumen(ctx, -1)
            Action.BRIGHT_UP -> ajustarBrillo(ctx, +20)
            Action.BRIGHT_DOWN -> ajustarBrillo(ctx, -20)
            Action.SHELL_COMMAND -> shell(payload)
            Action.PASTE_TEXT -> escribirTexto(ctx, payload)

            // --- Macro / secuencia ---
            Action.MACRO_RUN -> ejecutarPasos(ctx, payload)
            Action.MACRO_TOGGLE -> alternarMacro(ctx, action, payload)
        }
    }

    // ------------------------------------------------------------------ navegacion

    private fun global(accion: Int) {
        val s = servicio ?: return
        try {
            s.performGlobalAction(accion)
        } catch (t: Throwable) {
        }
    }

    // ------------------------------------------------------------------ abrir cosas

    private fun abrir(ctx: Context, i: Intent?) {
        if (i == null) return
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            ctx.startActivity(i)
        } catch (t: Throwable) {
            // Fallback: lanzar por Shizuku (evita la restriccion de segundo plano)
            lanzarPorShell(ctx, i)
        }
    }

    private fun abrirApp(ctx: Context, payload: String) {
        val paquete = payload.trim()
        if (paquete.isEmpty()) return
        try {
            val i = ctx.packageManager.getLaunchIntentForPackage(paquete)
            if (i != null) {
                abrir(ctx, i)
                return
            }
        } catch (t: Throwable) {
        }
        // No parece un paquete valido: intenta por nombre de app o abre ajustes
        val pm = ctx.packageManager
        val resuelto = pm.getInstalledApplications(0).firstOrNull { app ->
            app.packageName.contains(paquete, true) ||
            pm.getApplicationLabel(app).toString().equals(paquete, true)
        }
        if (resuelto != null) {
            val li = pm.getLaunchIntentForPackage(resuelto.packageName)
            if (li != null) {
                abrir(ctx, li)
                return
            }
        }
        abrir(ctx, Intent(Settings.ACTION_APPLICATION_SETTINGS))
    }

    private fun abrirUrl(ctx: Context, payload: String) {
        var url = payload.trim()
        if (url.isEmpty()) return
        if (!url.contains("://")) url = "https://$url"
        abrir(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    /** Lanza por Shizuku: 'am start -a <action> -d <data> [-n component]'. */
    private fun lanzarPorShell(ctx: Context, i: Intent) {
        try {
            val sb = StringBuilder("am start")
            i.action?.let { sb.append(" -a ").append(it) }
            i.data?.let { sb.append(" -d ").append(it.toString()) }
            i.component?.let { sb.append(" -n ").append(it.flattenToShortString()) }
            i.flags = i.flags or Intent.FLAG_ACTIVITY_NEW_TASK
            shell(sb.toString())
        } catch (t: Throwable) {
        }
    }

    // ------------------------------------------------------------------ Operit

    /** Dispara un workflow de Operit por broadcast (CONFIRMADO que funciona). */
    private fun operitWorkflow(id: String) {
        val wf = id.trim()
        if (wf.isEmpty()) return
        try {
            val i = Intent("com.ai.assistance.operit.TRIGGER_WORKFLOW").apply {
                setClassName("com.ai.assistance.operit",
                    "com.ai.assistance.operit.integrations.tasker.WorkflowTaskerReceiver")
                putExtra("workflow_id", wf)
                putExtra("workflowId", wf)
            }
            AppCtx.ctx?.sendBroadcast(i)
        } catch (t: Throwable) {
        }
    }

    /** Envia una accion/intent suelta a Operit (broadcast). */
    private fun enviarAOperit(action: String) {
        val a = action.trim()
        if (a.isEmpty()) return
        try {
            val i = Intent(a).setPackage("com.ai.assistance.operit")
            AppCtx.ctx?.sendBroadcast(i)
        } catch (t: Throwable) {
        }
    }

    /** Pide a Operit que ejecute un script JS (broadcast EXECUTE_JS). */
    private fun operitJs(codigo: String) {
        if (codigo.isEmpty()) return
        try {
            val i = Intent("com.ai.assistance.operit.EXECUTE_JS").apply {
                setPackage("com.ai.assistance.operit")
                putExtra("script", codigo)
                putExtra("code", codigo)
            }
            AppCtx.ctx?.sendBroadcast(i)
        } catch (t: Throwable) {
        }
    }

    // ------------------------------------------------------------------ sistema

    private fun shell(cmd: String) {
        if (cmd.isBlank()) return
        try {
            Shell.runViaShizuku(cmd)
        } catch (t: Throwable) {
        }
    }

    private fun keyevent(code: Int) {
        shell("input keyevent $code")
    }

    private fun wifiEncendido(ctx: Context): Boolean = try {
        Settings.Global.getInt(ctx.contentResolver, Settings.Global.WIFI_ON) == 1
    } catch (t: Throwable) {
        true
    }

    private fun btEncendido(ctx: Context): Boolean = try {
        Settings.Global.getInt(ctx.contentResolver, Settings.Global.BLUETOOTH_ON) == 1
    } catch (t: Throwable) {
        true
    }

    private fun dndActivo(ctx: Context): Boolean = try {
        val n = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as
                android.app.NotificationManager
        n.currentInterruptionFilter != android.app.NotificationManager.INTERRUPTION_FILTER_ALL
    } catch (t: Throwable) {
        false
    }

    private fun settingsGet(ctx: Context, tabla: String, clave: String): String = try {
        when (tabla) {
            "system" -> Settings.System.getString(ctx.contentResolver, clave)
            else -> Settings.Secure.getString(ctx.contentResolver, clave)
        } ?: ""
    } catch (t: Throwable) {
        ""
    }

    private fun settingsPut(ctx: Context, tabla: String, clave: String, valor: String) {
        try {
            when (tabla) {
                "system" -> Settings.System.putString(ctx.contentResolver, clave, valor)
                else -> Settings.Secure.putString(ctx.contentResolver, clave, valor)
            }
        } catch (t: Throwable) {
            // si el sistema no deja, se intenta por Shizuku
            shell("settings put $tabla $clave $valor")
        }
    }

    private fun ajustarVolumen(ctx: Context, delta: Int) {
        try {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val paso = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) / 10
            val actual = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, actual + delta * paso, 0)
        } catch (t: Throwable) {
        }
    }

    private fun ajustarBrillo(ctx: Context, delta: Int) {
        try {
            val actual = Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
            var nuevo = actual + delta
            if (nuevo < 10) nuevo = 10
            if (nuevo > 255) nuevo = 255
            Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, nuevo)
        } catch (t: Throwable) {
            // el brillo casi siempre exige permiso; se intenta por Shizuku
            shell("settings put system screen_brightness ${if (delta > 0) 200 else 60}")
        }
    }

    private fun escribirTexto(ctx: Context, texto: String) {
        if (texto.isEmpty()) return
        try {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("NHB", texto))
            shell("input keyevent 279") // KEYCODE_PASTE
        } catch (t: Throwable) {
        }
    }

    // ------------------------------------------------------------------ macros

    /**
     * Ejecuta una secuencia de acciones encadenadas.
     * Formato: "NOMBRE1;NOMBRE2;NOMBRE3" (los nombres son los de la lista de acciones).
     * Se permite "NOMBRE:payload" para las que necesitan dato.
     */
    private fun ejecutarPasos(ctx: Context, secuencia: String) {
        val pasos = secuencia.split(";").map { it.trim() }.filter { it.isNotEmpty() }
        if (pasos.isEmpty()) return
        Thread {
            for (p in pasos) {
                try {
                    val partes = p.split(":", limit = 2)
                    val acc = Action.byNameOrNull(partes[0])
                    val pay = if (partes.size > 1) partes[1] else ""
                    if (acc != null && acc != Action.MACRO_RUN && acc != Action.MACRO_TOGGLE) {
                        ejecutar(ctx, acc, pay)
                    }
                } catch (t: Throwable) {
                }
                try {
                    Thread.sleep(400)
                } catch (t: Throwable) {
                }
            }
        }.apply { isDaemon = true }.start()
    }

    /** Macro que se repite cada 3 s hasta que se vuelve a pulsar el boton. */
    private fun alternarMacro(ctx: Context, action: Action, payload: String) {
        val clave = action.name + "|" + payload
        if (macroActiva[clave] == true) {
            macroActiva[clave] = false
            return
        }
        macroActiva[clave] = true
        Thread {
            while (macroActiva[clave] == true) {
                try {
                    ejecutarPasos(ctx, payload)
                } catch (t: Throwable) {
                }
                try {
                    Thread.sleep(3000)
                } catch (t: Throwable) {
                    break
                }
            }
        }.apply { isDaemon = true }.start()
    }
}