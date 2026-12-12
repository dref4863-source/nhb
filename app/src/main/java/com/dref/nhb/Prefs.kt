package com.dref.nhb

import android.content.SharedPreferences
import android.content.Context

/** Preferencias: que accion esta asignada a cada (boton, gesto). */
object Prefs {
    private const val NAME = "nhb"
    private lateinit var sp: SharedPreferences

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)
    }

    private fun k(btn: String, g: Gesture) = "${btn}_${g.name}"

    fun getAction(btn: String, g: Gesture): Action =
        try { Action.valueOf(sp.getString(k(btn, g), "NONE") ?: "NONE") } catch (e: Exception) { Action.NONE }

    fun setAction(btn: String, g: Gesture, a: Action) {
        sp.edit().putString(k(btn, g), a.name).apply()
    }

    fun getPayload(btn: String, g: Gesture): String = sp.getString(k(btn, g) + "_p", "") ?: ""

    fun setPayload(btn: String, g: Gesture, v: String) {
        sp.edit().putString(k(btn, g) + "_p", v).apply()
    }

    fun enabled(btn: String): Boolean = sp.getBoolean("en_$btn", true)

    fun setEnabled(btn: String, v: Boolean) {
        sp.edit().putBoolean("en_$btn", v).apply()
    }
}