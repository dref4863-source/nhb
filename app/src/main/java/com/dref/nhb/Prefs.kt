package com.dref.nhb

import android.content.Context
import android.content.SharedPreferences

/** Preferencias: que accion esta asignada a cada (boton, gesto). */
object Prefs {
    private const val NAME = "nhb"
    private lateinit var sp: SharedPreferences

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)
    }

    private fun k(key: Key, g: Gesture) = "${key.name}_${g.name}"

    fun getAction(key: Key, g: Gesture): Action =
        try {
            Action.valueOf(sp.getString(k(key, g), "NONE") ?: "NONE")
        } catch (e: Exception) {
            Action.NONE
        }

    fun setAction(key: Key, g: Gesture, a: Action) {
        sp.edit().putString(k(key, g), a.name).apply()
    }

    fun getPayload(key: Key, g: Gesture): String = sp.getString(k(key, g) + "_p", "") ?: ""

    fun setPayload(key: Key, g: Gesture, v: String) {
        sp.edit().putString(k(key, g) + "_p", v).apply()
    }
}