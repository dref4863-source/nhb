package com.dref.nhb

import android.annotation.SuppressLint
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * Ejecuta las acciones configuradas.
 *
 * REGLA DE ORO (evita el "cuelgue" que se reporto antes):
 *  - Nada de trabajo pesado en el hilo de entrada ni en el UI thread.
 *  - Cada accion se ejecuta en su HILO propio (daemon).
 *
 * NO se usa Shizuku para las acciones: la navegacion va por las acciones
 * globales del servicio de accesibilidad (lo mismo que hace Button Mapper) y
 * abrir apps/URLs por Intent normal. Asi hay una sola fuente de gasto: la
 * accesibilidad.
 */
object ActionExecutor {

    /** Lo fija KeysAccessibilityService al conectarse. */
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

            // --- Linterna (Camera2 / API publica) ---
            Action.FLASHLIGHT -> TorchController.alternar(ctx)
            Action.FLASHLIGHT_ON -> TorchController.encender(ctx)
            Action.FLASHLIGHT_OFF -> TorchController.apagar(ctx)

            // --- Navegacion (acciones globales de accesibilidad, sin Shizuku) ---
            Action.BACK -> global(AccessibilityService.GLOBAL_ACTION_BACK)
            Action.HOME -> global(AccessibilityService.GLOBAL_ACTION_HOME)
            Action.RECENTS -> global(AccessibilityService.GLOBAL_ACTION_RECENTS)

            // --- Abrir cosas ---
            Action.OPEN_CAMERA -> abrir(ctx, Intent("android.media.action.IMAGE_CAPTURE"))
            Action.OPEN_SETTINGS -> abrir(ctx, Intent(Settings.ACTION_SETTINGS))
            Action.LAUNCH_APP -> if (payload.isNotBlank())
                abrir(ctx, ctx.packageManager.getLaunchIntentForPackage(payload))
            Action.OPEN_URL -> if (payload.isNotBlank())
                abrir(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(payload)))
        }
    }

    private fun global(accion: Int) {
        val s = servicio ?: return
        try {
            s.performGlobalAction(accion)
        } catch (t: Throwable) {
        }
    }

    private fun abrir(ctx: Context, i: Intent?) {
        if (i == null) return
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            ctx.startActivity(i)
        } catch (t: Throwable) {
        }
    }
}