package com.dref.nhb

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.KeyEvent
import android.accessibilityservice.AccessibilityService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Ejecuta las acciones configuradas.
 *
 * REGLA DE ORO (evita el "cuelgue" que se reporto):
 *  - Nada de trabajo pesado en el hilo de entrada ni en el UI thread.
 *  - Cada accion se ejecuta en su HILO propio (daemon).
 *  - Los comandos de shell (solo como ULTIMO recurso) no se esperan nunca.
 *
 * CAMBIO IMPORTANTE (v0.4.0): la mayoria de acciones YA NO usan Shizuku.
 * Se ejecutan con APIs publicas de Android, y las que tienen que ver con
 * navegacion/botones usan los GLOBAL_ACTION del servicio de accesibilidad
 * (que es justo lo que hace Button Mapper). Shizuku queda solo como respaldo
 * opcional (captura antigua, force-stop, comandos shell).
 */
object ActionExecutor {

    /** Lo fija KeysAccessibilityService al conectarse. Sin el, pocas cosas funcionan. */
    @Volatile var servicio: AccessibilityService? = null

    fun run(ctx: Context, action: Action, payload: String = "") {
        Thread {
            try {
                ejecutar(ctx, action, payload)
            } catch (t: Throwable) {
                // nunca propagar: no queremos tumbar nada
            }
        }.apply { isDaemon = true }.start()
    }

    @SuppressLint("MissingPermission")
    private fun ejecutar(ctx: Context, action: Action, payload: String) {
        when (action) {
            Action.NONE -> {}

            // --- Navegacion: por accesibilidad (sin Shizuku) ---
            Action.BACK -> global(AccessibilityService.GLOBAL_ACTION_BACK, "input keyevent 4")
            Action.HOME -> global(AccessibilityService.GLOBAL_ACTION_HOME, "input keyevent 3")
            Action.RECENTS -> global(AccessibilityService.GLOBAL_ACTION_RECENTS, "input keyevent 187")
            Action.LAST_APP -> global(AccessibilityService.GLOBAL_ACTION_RECENTS, "input keyevent 187")
            Action.SPLIT_SCREEN -> global(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN, null)
            Action.SCREEN_OFF -> global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN, "input keyevent 26")
            Action.POWER_MENU -> global(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG, "input keyevent 223")

            // --- Multimedia (API publica) ---
            Action.PLAY_PAUSE -> media(ctx, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            Action.NEXT_TRACK -> media(ctx, KeyEvent.KEYCODE_MEDIA_NEXT)
            Action.PREV_TRACK -> media(ctx, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            Action.VOLUME_UP -> volumen(ctx, true)
            Action.VOLUME_DOWN -> volumen(ctx, false)

            // --- Linterna ---
            Action.FLASHLIGHT -> TorchController.alternar(ctx)
            Action.FLASHLIGHT_ON -> TorchController.encender(ctx)
            Action.FLASHLIGHT_OFF -> TorchController.apagar(ctx)

            // --- Sonido / no molestar (API publica) ---
            Action.SILENT_MODE -> modoSonido(ctx, AudioManager.RINGER_MODE_SILENT)
            Action.VIBRATE_MODE -> modoSonido(ctx, AudioManager.RINGER_MODE_VIBRATE)
            Action.NORMAL_MODE -> modoSonido(ctx, AudioManager.RINGER_MODE_NORMAL)
            Action.DND_ON -> dnd(ctx, true)
            Action.DND_OFF -> dnd(ctx, false)

            // --- Sistema ---
            Action.SCREENSHOT -> captura(ctx)
            Action.ROTATE -> rotar(ctx)
            Action.TOGGLE_ROTATION -> rotar(ctx)
            Action.BRIGHTNESS_UP -> brillo(ctx, +40)
            Action.BRIGHTNESS_DOWN -> brillo(ctx, -40)

            // --- Conexiones: panel del sistema (funciona sin Shizuku) ---
            Action.TOGGLE_WIFI -> panel(ctx, "android.settings.panel.action.INTERNET_CONNECTIVITY",
                "svc wifi enable")
            Action.TOGGLE_BLUETOOTH -> abrir(ctx, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))

            // --- Abrir cosas ---
            Action.OPEN_ASSISTANT -> shell("input keyevent 219")
            Action.OPEN_CAMERA -> abrir(ctx, Intent("android.media.action.IMAGE_CAPTURE"))
            Action.OPEN_SETTINGS -> abrir(ctx, Intent(Settings.ACTION_SETTINGS))
            Action.LAUNCH_APP -> if (payload.isNotBlank())
                abrir(ctx, ctx.packageManager.getLaunchIntentForPackage(payload))
            Action.OPEN_URL -> if (payload.isNotBlank())
                abrir(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(payload)))

            // --- Avanzadas (necesitan Shizuku) ---
            Action.KILL_APP -> if (payload.isNotBlank()) shell("am force-stop $payload")
            Action.SHELL_COMMAND -> if (payload.isNotBlank()) shell(payload)
            Action.BROADCAST_ACTION -> if (payload.isNotBlank())
                try {
                    ctx.sendBroadcast(Intent(payload))
                } catch (t: Throwable) {
                }
        }
    }

    // ------------------------------------------------------------- accesibilidad
    /**
     * Ejecuta una accion global del servicio de accesibilidad. Si no esta
     * disponible (servicio apagado), usa el comando de shell indicado.
     */
    private fun global(accion: Int, respaldo: String?) {
        val s = servicio
        if (s != null) {
            try {
                if (s.performGlobalAction(accion)) return
            } catch (t: Throwable) {
            }
        }
        if (respaldo != null) shell(respaldo)
    }

    // ------------------------------------------------------------------ multimedia
    private fun media(ctx: Context, code: Int) {
        try {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        } catch (t: Throwable) {
        }
    }

    private fun volumen(ctx: Context, subir: Boolean) {
        try {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                if (subir) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                AudioManager.FLAG_SHOW_UI
            )
        } catch (t: Throwable) {
            shell(if (subir) "input keyevent 24" else "input keyevent 25")
        }
    }

    private fun modoSonido(ctx: Context, modo: Int) {
        try {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.ringerMode = modo
        } catch (t: Throwable) {
            if (modo != AudioManager.RINGER_MODE_NORMAL) shell("input keyevent 164")
            else shell("input keyevent 164")
        }
    }

    /** No molestar. Requiere "acceso a No molestar"; si no, se abre su ajuste. */
    private fun dnd(ctx: Context, activar: Boolean) {
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.setInterruptionFilter(
                if (activar) NotificationManager.INTERRUPTION_FILTER_NONE
                else NotificationManager.INTERRUPTION_FILTER_ALL
            )
        } catch (t: Throwable) {
            try {
                abrir(ctx, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            } catch (e: Throwable) {
            }
        }
    }

    private fun brillo(ctx: Context, delta: Int) {
        try {
            val actual = Settings.System.getInt(
                ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128
            )
            val nuevo = (actual + delta).coerceIn(10, 255)
            Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, nuevo)
        } catch (t: Throwable) {
            shell("settings put system screen_brightness_mode 0")
        }
    }

    private fun rotar(ctx: Context) {
        try {
            val auto = Settings.System.getInt(
                ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1
            )
            if (auto == 1) {
                Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0)
                val actual = Settings.System.getInt(
                    ctx.contentResolver, Settings.System.USER_ROTATION, 0
                )
                Settings.System.putInt(
                    ctx.contentResolver, Settings.System.USER_ROTATION, if (actual == 1) 0 else 1
                )
            } else {
                Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1)
            }
        } catch (t: Throwable) {
            shell("settings put system user_rotation 1")
        }
    }

    /** Captura de pantalla: accion global (Android 11+) o respaldo por Shizuku. */
    private fun captura(ctx: Context) {
        val s = servicio
        if (s != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                if (s.performGlobalAction(9)) return // GLOBAL_ACTION_TAKE_SCREENSHOT
            } catch (t: Throwable) {
            }
        }
        shell("screencap -p /sdcard/Pictures/NHB_${sello()}.png")
    }

    private fun panel(ctx: Context, accionPanel: String, respaldo: String) {
        try {
            ctx.startActivity(Intent(accionPanel).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (t: Throwable) {
            shell(respaldo)
        }
    }

    // ------------------------------------------------------------------ utilidades
    private fun abrir(ctx: Context, i: Intent?) {
        if (i == null) return
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            ctx.startActivity(i)
        } catch (t: Throwable) {
        }
    }

    /**
     * Respaldo por shell (Shizuku). Se lanza y NO se espera: la salida se lee en
     * otro hilo para no bloquear nunca.
     */
    private fun shell(cmd: String) {
        val p = Shell.startProcess(cmd) ?: return
        Thread {
            try {
                p.inputStream.readBytes()
                p.errorStream.readBytes()
                p.waitFor()
            } catch (t: Throwable) {
            }
        }.apply { isDaemon = true }.start()
    }

    private fun sello(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
}