package com.dref.nhb

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Ejecuta las acciones configuradas.
 *
 * REGLA DE ORO (esto era lo que colgaba el equipo):
 *  - Nada de trabajo pesado en el hilo de entrada ni en el UI thread.
 *  - Cada accion se ejecuta en su HILO propio.
 *  - Si es un comando de shell, NUNCA se espera (waitFor) su salida:
 *    se lanza y se deja terminar en segundo plano.
 */
object ActionExecutor {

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

            // --- Navegacion (via shell, sin bloquear) ---
            Action.BACK -> shell("input keyevent 4")
            Action.HOME -> shell("input keyevent 3")
            Action.RECENTS -> shell("input keyevent 187")

            // --- Multimedia (permitido desde hilo secundario) ---
            Action.PLAY_PAUSE -> media(ctx, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            Action.NEXT_TRACK -> media(ctx, KeyEvent.KEYCODE_MEDIA_NEXT)
            Action.PREV_TRACK -> media(ctx, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            Action.VOLUME_UP -> shell("input keyevent 24")
            Action.VOLUME_DOWN -> shell("input keyevent 25")

            // --- Linterna / sonido ---
            Action.FLASHLIGHT -> TorchController.alternar(ctx)
            Action.FLASHLIGHT_ON -> TorchController.encender(ctx)
            Action.FLASHLIGHT_OFF -> TorchController.apagar(ctx)
            Action.SILENT_MODE -> shell("cmd media_session volume --stream 0 --set 0")
            Action.VIBRATE_MODE -> shell("input keyevent 164")
            Action.NORMAL_MODE -> shell("input keyevent 164")
            Action.DND_ON -> shell("cmd notification set_dnd on")
            Action.DND_OFF -> shell("cmd notification set_dnd off")

            // --- Sistema por shell ---
            Action.SCREENSHOT -> shell("screencap -p /sdcard/Pictures/NHB_${sello()}.png")
            Action.ROTATE -> shell("settings put system accelerometer_rotation 0; settings put system user_rotation 1")
            Action.TOGGLE_ROTATION -> shell("settings put system accelerometer_rotation 0; settings put system user_rotation 1")
            Action.SCREEN_OFF -> shell("input keyevent 26")
            Action.POWER_MENU -> shell("input keyevent 223")
            Action.LAST_APP -> shell("input keyevent 187")
            Action.SPLIT_SCREEN -> shell("input keyevent 187")
            Action.BRIGHTNESS_UP -> shell("settings put system screen_brightness 200")
            Action.BRIGHTNESS_DOWN -> shell("settings put system screen_brightness 60")
            Action.TOGGLE_WIFI -> shell("svc wifi enable")
            Action.TOGGLE_BLUETOOTH -> shell("svc bluetooth toggle")

            // --- Abrir cosas ---
            Action.OPEN_ASSISTANT -> shell("input keyevent 219")
            Action.OPEN_CAMERA -> shell("input keyevent 27")
            Action.OPEN_SETTINGS -> abrir(ctx, Intent(Settings.ACTION_SETTINGS))
            Action.LAUNCH_APP -> if (payload.isNotBlank())
                abrir(ctx, ctx.packageManager.getLaunchIntentForPackage(payload))
            Action.OPEN_URL -> if (payload.isNotBlank())
                abrir(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(payload)))
            Action.KILL_APP -> shell("am force-stop $payload")
            Action.SHELL_COMMAND -> if (payload.isNotBlank()) shell(payload)
            Action.BROADCAST_ACTION -> if (payload.isNotBlank()) shell("am broadcast -a $payload")
        }
    }

    // ------------------------------------------------------------------ utilidades

    /** Lanza un keyevent por shell SIN esperar a que termine. */
    private fun media(ctx: Context, code: Int) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun abrir(ctx: Context, i: Intent?) {
        if (i == null) return
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            ctx.startActivity(i)
        } catch (t: Throwable) {
        }
    }

    private fun toggleFlashlight(ctx: Context) {
        TorchController.alternar(ctx)
    }

    /**
     * Ejecuta un comando shell con Shizuku.
     * Se lanza el proceso y se devuelve el control SIN esperar (clave para no colgar).
     * Solo se gasta un hilo secundario leyendo la salida.
     */
    fun shell(cmd: String) {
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

    /** Para mostrar un aviso breve por consola de logs. */
    fun toast(msg: String) {
        Handler(Looper.getMainLooper()).post { }
    }
}