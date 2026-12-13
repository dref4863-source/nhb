package com.dref.nhb

import java.util.Locale

/**
 * Mecanismo de deteccion de botones = el MISMO que usa Button Mapper.
 *
 * Button Mapper no usa accesibilidad para las teclas: lanza un proceso
 * `logcat -s InputReader:D WindowManager:D`, que lee los logs del sistema
 * (por eso tiene el permiso READ_LOGS concedido via Shizuku), y parsea:
 *
 *   D InputReader: Btn_bixby(0): value=1 when=...
 *   D InputReader: Btn_vol_up(0): value=1 when=...
 *   D WindowManager: interceptKeyTq keycode=3
 *
 * Aqui se replica igual: el proceso logcat se lanza con privilegios de
 * Shizuku (uid 2000) y cada pulsacion se detecta igual en Android 10.
 */
enum class Key(val logName: String, val keyCode: Int, val label: String) {
    BIXBY("Btn_bixby", 219, "Bixby / Asistente"),
    VOL_UP("Btn_vol_up", 24, "Volumen +"),
    VOL_DOWN("Btn_vol_down", 25, "Volumen -"),
    HOME("Btn_home", 3, "Inicio"),
    BACK("Btn_back", 4, "Atras"),
    RECENTS("Btn_app_switch", 187, "Recientes"),
    POWER("Btn_power", 26, "Encendido"),
    CAMERA("Btn_camera", 27, "Camara"),
    HEADSET("Btn_headsethook", 79, "Auricular");

    companion object {
        fun byName(n: String): Key? = entries.firstOrNull { it.logName.equals(n, true) }
        fun byKeyCode(c: Int): Key? = entries.firstOrNull { it.keyCode == c }
    }
}

fun logcatArg(k: Key): String = k.logName.lowercase(Locale.US)
