package com.dref.nhb

import android.app.Application
import android.content.Context

/**
 * Contexto global de la aplicacion.
 *
 * Se inicializa en Application.onCreate, de modo que SIEMPRE esta disponible
 * (incluso si el servicio de accesibilidad arranca antes de que el usuario abra
 * la pantalla principal). Tambien lo fija MainActivity por si acaso.
 */
object AppCtx {
    @Volatile var ctx: Context? = null
}

/** Application propia: garantiza que AppCtx siempre tenga contexto. */
class NhbApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppCtx.ctx = applicationContext
        Prefs.init(this)
    }
}