package com.dref.nhb

import android.content.Context
import android.content.SharedPreferences

/**
 * Preferencias: que accion esta asignada a cada (boton, gesto) y PERFILES POR APP.
 *
 * Perfil por app: si el paquete de la app en primer plano tiene acciones
 * configuradas, se usan esas; si no, se usan las acciones generales.
 *
 * Se autoinicializa con el contexto de la aplicacion, para que el servicio de
 * accesibilidad (que puede arrancar sin abrir la pantalla) nunca falle.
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

    // --- clave para acciones generales ---
    private fun k(key: Key, g: Gesture) = "${key.name}_${g.name}"

    // --- clave para acciones de un paquete concreto ---
    private fun pkgK(pkg: String, key: Key, g: Gesture) =
        "P_${pkg}_${key.name}_${g.name}"

    fun getAction(key: Key, g: Gesture): Action {
        val p = prefs() ?: return Action.NONE
        return leer(p, k(key, g))
    }

    fun setAction(key: Key, g: Gesture, a: Action) {
        prefs()?.edit()?.putString(k(key, g), a.name)?.apply()
    }

    fun getPayload(key: Key, g: Gesture): String =
        prefs()?.getString(k(key, g) + "_p", "") ?: ""

    fun setPayload(key: Key, g: Gesture, v: String) {
        prefs()?.edit()?.putString(k(key, g) + "_p", v)?.apply()
    }

    // --------------------------------------------------------- perfiles por app

    /** Lista de paquetes con perfil propio (ordenada). */
    fun perfiles(): List<String> {
        val p = prefs() ?: return emptyList()
        return p.getStringSet("PERFILES", emptySet())!!.sorted()
    }

    fun tienePerfil(pkg: String): Boolean {
        val p = prefs() ?: return false
        return p.getStringSet("PERFILES", emptySet())!!.contains(pkg)
    }

    fun agregarPerfil(pkg: String) {
        val p = prefs() ?: return
        val s = HashSet(p.getStringSet("PERFILES", emptySet())!!)
        s.add(pkg)
        p.edit().putStringSet("PERFILES", s).apply()
    }

    fun quitarPerfil(pkg: String) {
        val p = prefs() ?: return
        val s = HashSet(p.getStringSet("PERFILES", emptySet())!!)
        s.remove(pkg)
        p.edit().putStringSet("PERFILES", s).apply()
        // borra tambien sus claves P_pkg_*
        val ed = p.edit()
        for (e in p.getAll()) {
            if (e.key.startsWith("P_${pkg}_")) ed.remove(e.key)
        }
        ed.apply()
    }

    fun getActionPerfil(pkg: String, key: Key, g: Gesture): Action? {
        val p = prefs() ?: return null
        if (!p.contains(pkgK(pkg, key, g))) return null
        return leer(p, pkgK(pkg, key, g))
    }

    fun setActionPerfil(pkg: String, key: Key, g: Gesture, a: Action) {
        agregarPerfil(pkg)
        prefs()?.edit()?.putString(pkgK(pkg, key, g), a.name)?.apply()
    }

    fun getPayloadPerfil(pkg: String, key: Key, g: Gesture): String =
        prefs()?.getString(pkgK(pkg, key, g) + "_p", "") ?: ""

    fun setPayloadPerfil(pkg: String, key: Key, g: Gesture, v: String) {
        prefs()?.edit()?.putString(pkgK(pkg, key, g) + "_p", v)?.apply()
    }

    // ------------------------------------------------------------------ utils

    private fun leer(p: SharedPreferences, clave: String): Action = try {
        Action.valueOf(p.getString(clave, "NONE") ?: "NONE")
    } catch (t: Throwable) {
        Action.NONE
    }
}