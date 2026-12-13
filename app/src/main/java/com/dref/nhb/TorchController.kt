package com.dref.nhb

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.PowerManager

/**
 * Control de la linterna (torch) por Camera2.
 *
 * Detalles importantes para que funcione bien en el Note 9:
 *  - Se coge un PARTIAL_WAKE_LOCK mientras esta encendida: asi el sistema no
 *    suspende el proceso y la linterna NO se apaga sola con la pantalla apagada.
 *  - Si el flash esta ocupado (p. ej. la camara abierta), se reintenta.
 *  - Encender / Apagar / Alternar son operaciones independientes.
 */
object TorchController {

    @Volatile private var encendida = false
    private var cm: CameraManager? = null
    private var torchId: String? = null
    private var wake: PowerManager.WakeLock? = null

    fun estado(): Boolean = encendida

    fun alternar(ctx: Context) {
        if (encendida) apagar(ctx) else encender(ctx)
    }

    fun encender(ctx: Context) {
        if (encendida) return
        preparar(ctx)
        val cam = cm ?: return
        val id = torchId ?: return
        var intentos = 0
        while (intentos < 3) {
            try {
                cam.setTorchMode(id, true)
                encendida = true
                cogerWake(ctx)
                return
            } catch (t: Throwable) {
                intentos++
                try {
                    Thread.sleep(120)
                } catch (e: InterruptedException) {
                }
            }
        }
    }

    fun apagar(ctx: Context) {
        val cam = cm
        val id = torchId
        try {
            if (cam != null && id != null) cam.setTorchMode(id, false)
        } catch (t: Throwable) {
        } finally {
            encendida = false
            soltarWake()
        }
    }

    private fun preparar(ctx: Context) {
        if (cm != null && torchId != null) return
        try {
            val c = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cm = c
            torchId = c.cameraIdList.firstOrNull {
                c.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (t: Throwable) {
        }
    }

    private fun cogerWake(ctx: Context) {
        try {
            if (wake == null) {
                val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
                wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NHB:linterna")
                wake?.setReferenceCounted(false)
            }
            wake?.acquire(30 * 60 * 1000L) // maximo 30 min por seguridad
        } catch (t: Throwable) {
        }
    }

    private fun soltarWake() {
        try {
            if (wake?.isHeld == true) wake?.release()
        } catch (t: Throwable) {
        }
    }
}