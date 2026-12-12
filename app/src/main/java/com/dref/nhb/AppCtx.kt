package com.dref.nhb

import android.content.Context

/** Guarda el contexto de la app para usarlo desde el servicio/gestos. */
object AppCtx {
    @Volatile var ctx: Context? = null
}