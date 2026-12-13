package com.dref.nhb

/**
 * Botones soportados: SOLO los tres utiles (menos superficie, menos gasto).
 *
 *  - BIXBY      : NO llega nunca como tecla de Android (su codigo Linux 0x2bf=703
 *                 no esta mapeado en ningun .kl y el framework lo descarta).
 *                 Se captura leyendo /dev/input (ver RawKeyReader).
 *  - VOL_UP/DOWN: llegan como tecla normal (accesibilidad).
 */
enum class Key(
    val keyCode: Int,
    val label: String
) {
    BIXBY(219, "Bixby"),
    VOL_UP(24, "Volumen +"),
    VOL_DOWN(25, "Volumen -");

    companion object {
        /** Por codigo de tecla estandar de Android (los que da la accesibilidad). */
        fun byKeyCode(c: Int): Key? = entries.firstOrNull { it.keyCode == c }

        /**
         * Por codigo Linux crudo del kernel (el de `getevent` sobre /dev/input).
         *   115 = KEY_VOLUMEUP   114 = KEY_VOLUMEDOWN   703 (0x2bf) = BIXBY
         */
        fun byLinuxCode(c: Int): Key? = when (c) {
            115 -> VOL_UP
            114 -> VOL_DOWN
            703 -> BIXBY
            else -> null
        }
    }
}