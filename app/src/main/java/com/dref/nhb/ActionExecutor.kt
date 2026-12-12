package com.dref.nhb

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import java.io.DataOutputStream

/**
 * Ejecuta las acciones. Cada accion se intenta por la via mas limpia posible
 * (API publica -> accesibilidad -> Shizuku) para que funcione en Android 10
 * sin root.
 */
object ActionExecutor {

    /** @param payload argumento de la accion (paquete de app, URL, comando...) */
    fun perform(ctx: Context, action: Action, payload: String = ""): String {
        return try {
            when (action) {
                Action.NONE -> "Sin accion"

                // ---------- Navegacion (API publica, sin shell) ----------
                Action.BACK -> performBack(ctx)
                Action.HOME -> performHome(ctx)
                Action.RECENTS -> performRecents(ctx)

                // ---------- Multimedia (AudioManager) ----------
                Action.PLAY_PAUSE -> sendKey(ctx, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                Action.NEXT_TRACK -> sendKey(ctx, KeyEvent.KEYCODE_MEDIA_NEXT)
                Action.PREV_TRACK -> sendKey(ctx, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                Action.VOLUME_UP -> adjustVolume(ctx, +1)
                Action.VOLUME_DOWN -> adjustVolume(ctx, -1)
                Action.VOLUME_PANEL -> "Sube/baja el volumen con los botones"

                // ---------- Linterna (Camera2) ----------
                Action.FLASHLIGHT -> toggleFlashlight(ctx)

                // ---------- Modos de sonido / No molestar ----------
                Action.SILENT_MODE -> setRinger(ctx, AudioManager.RINGER_MODE_SILENT)
                Action.VIBRATE_MODE -> setRinger(ctx, AudioManager.RINGER_MODE_VIBRATE)
                Action.NORMAL_MODE -> setRinger(ctx, AudioManager.RINGER_MODE_NORMAL)
                Action.DND_ON -> setDnd(ctx, true)
                Action.DND_OFF -> setDnd(ctx, false)

                // ---------- Abrir cosas con Intent ----------
                Action.LAUNCH_APP -> launchApp(ctx, payload)
                Action.OPEN_URL -> openUrl(ctx, payload)
                Action.OPEN_SETTINGS -> openSettings(ctx)
                Action.OPEN_CAMERA -> openCamera(ctx)

                // ---------- Requieren Shizuku ----------
                Action.LAST_APP -> sh(ctx, "input keyevent KEYCODE_APP_SWITCH; sleep 0.2; input keyevent KEYCODE_APP_SWITCH")
                Action.SPLIT_SCREEN -> splitScreen(ctx)
                Action.SCREENSHOT -> screenshot(ctx)
                Action.ROTATE -> sh(ctx, "content insert --uri content://settings/system --bind name:s:accelerometer_rotation --bind value:i:0; " +
                        "v=\$(settings get system user_rotation); n=\$(( (v + 1) % 4 )); settings put system user_rotation \$n")
                Action.SCREEN_OFF -> sh(ctx, "input keyevent 223")
                Action.POWER_MENU -> sh(ctx, "input keyevent 26")
                Action.TOGGLE_ROTATION -> sh(ctx, "content insert --uri content://settings/system --bind name:s:accelerometer_rotation --bind value:i:0; " +
                        "v=\$(settings get system user_rotation); n=\$(( (v + 1) % 4 )); settings put system user_rotation \$n")
                Action.TOGGLE_BLUETOOTH -> sh(ctx, "svc bluetooth toggle")
                Action.TOGGLE_WIFI -> sh(ctx, "svc wifi enable")
                Action.BRIGHTNESS_UP -> sh(ctx, "settings put system screen_brightness 200")
                Action.BRIGHTNESS_DOWN -> sh(ctx, "settings put system screen_brightness 60")
                Action.OPEN_ASSISTANT -> sh(ctx, "input keyevent 219")
                Action.KILL_APP -> sh(ctx, "am force-stop \$(dumpsys activity activities | grep mResumedActivity | sed 's/.*u0 \\([^\\/]*\\).*/\\1/' | head -1)")
                Action.SHELL_COMMAND -> if (payload.isBlank()) "Falta el comando" else sh(ctx, payload)
                Action.BROADCAST_ACTION -> if (payload.isBlank()) "Falta la accion" else sh(ctx, "am broadcast -a $payload")
            }
        } catch (t: Throwable) {
            "Error: ${t.message}"
        }
    }

    // ---------------------------------------------------------------- navegacion

    private fun performBack(ctx: Context): String {
        val svc = KeysAccessibilityService.instance
        if (svc != null && svc.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK))
            return "Atras (accesibilidad)"
        return sh(ctx, "input keyevent 4")
    }

    private fun performHome(ctx: Context): String {
        val svc = KeysAccessibilityService.instance
        if (svc != null && svc.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME))
            return "Inicio (accesibilidad)"
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        return "Inicio"
    }

    private fun performRecents(ctx: Context): String {
        val svc = KeysAccessibilityService.instance
        if (svc != null && svc.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_RECENTS))
            return "Recientes (accesibilidad)"
        return sh(ctx, "input keyevent 187")
    }

    // ---------------------------------------------------------------- multimedia

    private fun sendKey(ctx: Context, code: Int): String {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        return "Multimedia OK"
    }

    private fun adjustVolume(ctx: Context, dir: Int): String {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI)
        return if (dir > 0) "Volumen +" else "Volumen -"
    }

    // ---------------------------------------------------------------- linterna

    private var torchOn = false
    private fun toggleFlashlight(ctx: Context): String {
        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull {
            val c = cm.getCameraCharacteristics(it)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return "Sin linterna"
        torchOn = !torchOn
        return try {
            cm.setTorchMode(id, torchOn)
            if (torchOn) "Linterna ON" else "Linterna OFF"
        } catch (e: Throwable) {
            "Linterna: ${e.message}"
        }
    }

    // ---------------------------------------------------------------- sonido / DND

    private fun setRinger(ctx: Context, mode: Int): String {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val label = when (mode) {
            AudioManager.RINGER_MODE_SILENT -> "Silencioso"
            AudioManager.RINGER_MODE_VIBRATE -> "Vibrar"
            else -> "Con sonido"
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !am.isVolumeFixed) {
            try {
                am.ringerMode = mode
                "Modo: $label"
            } catch (e: SecurityException) {
                // Android 7+ suele exigir politica de notificaciones: pedirla
                openIntent(ctx, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                "Concede 'No molestar' y reintenta"
            }
        } else {
            am.ringerMode = mode
            "Modo: $label"
        }
    }

    private fun setDnd(ctx: Context, on: Boolean): String {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!nm.isNotificationPolicyAccessGranted) {
                openIntent(ctx, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                return "Concede acceso a 'No molestar'"
            }
            nm.setInterruptionFilter(
                if (on) NotificationManager.INTERRUPTION_FILTER_NONE
                else NotificationManager.INTERRUPTION_FILTER_ALL
            )
            return if (on) "No molestar ON" else "No molestar OFF"
        }
        return "No soportado"
    }

    // ---------------------------------------------------------------- intents

    private fun launchApp(ctx: Context, pkg: String): String {
        if (pkg.isBlank()) return "Falta el paquete"
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg)
            ?: return "No encuentro $pkg"
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        return "Abriendo $pkg"
    }

    private fun openUrl(ctx: Context, url: String): String {
        if (url.isBlank()) return "Falta la URL"
        openIntent(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return "Abriendo $url"
    }

    private fun openSettings(ctx: Context): String {
        openIntent(ctx, Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return "Ajustes"
    }

    private fun openCamera(ctx: Context): String {
        openIntent(ctx, Intent("android.media.action.STILL_IMAGE_CAMERA").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return "Camara"
    }

    private fun openIntent(ctx: Context, i: Intent) {
        try {
            ctx.startActivity(i)
        } catch (e: ActivityNotFoundException) {
            // ignorar
        }
    }

    // ---------------------------------------------------------------- shell (Shizuku)

    /** Ejecuta un comando shell. 1) via servicio de accesibilidad (Shizuku),
     *  2) pidiendo a Shizuku directamente, 3) fallback genérico. */
    private fun sh(ctx: Context, cmd: String): String {
        val svc = KeysAccessibilityService.instance
        if (svc != null) {
            svc.runShell(cmd) { code, _ -> }
            return "OK (shizuku)"
        }
        val out = Shell.runViaShizuku(cmd)
        return out ?: "Necesita Shizuku activo"
    }

    fun screenshot(ctx: Context): String {
        val dir = "/sdcard/Pictures"
        val path = "$dir/NHB_${timestamp()}.png"
        return sh(ctx, "mkdir -p $dir; screencap -p $path")
    }

    private fun splitScreen(ctx: Context): String {
        // Android 10: no hay API publica; se intenta por shell.
        return sh(ctx, "am start -a android.intent.action.MAIN -c android.intent.category.HOME")
    }

    private fun timestamp(): String =
        java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US)
            .format(java.util.Date())
}
