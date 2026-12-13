package com.dref.nhb

import android.content.Context
import android.content.SharedPreferences

/**
 * Preferencias: que accion esta asignada a cada (boton, gesto).
 *
 * Se autoinicializa con el contexto de la aplicacion en cuanto hace falta. Asi
 * el servicio de accesibilidad (que puede arrancar sin que el usuario abra la
 * pantalla de NHB) nunca provoca un fallo por "lateinit no inicializado".
 */
object Prefs {
    private const val NAME = "nhb"
    @Volatile private var sp: SharedPreferences? = null

    fun init(ctx: Context) {
        if (sp == null) sp = ctx.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)
    }

    private fun prefs(): SharedPreferences? {
        var p = sp
        if (p == null) {
            val c = AppCtx.ctx ?: return null
            init(c)
            p = sp
        }
        return p
    }

    private fun k(key: Key, g: Gesture) = "${key.name}_${g.name}"

    fun getAction(key: Key, g: Gesture): Action {
        val p = prefs() ?: return Action.NONE
        return try {
            Action.valueOf(p.getString(k(key, g), "NONE") ?: "NONE")
        } catch (e: Exception) {
            Action.NONE
        }
    }

    fun setAction(key: Key, g: Gesture, a: Action) {
        prefs()?.edit()?.putString(k(key, g), a.name)?.apply()
    }

    fun getPayload(key: Key, g: Gesture): String =
        prefs()?.getString(k(key, g) + "_p", "") ?: ""

    fun setPayload(key: Key, g: Gesture, v: String) {
        prefs()?.edit()?.putString(k(key, g) + "_p", v)?.apply()
    }
}