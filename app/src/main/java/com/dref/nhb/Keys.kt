package com.dref.nhb

/**
 * Botones de hardware soportados.
 *
 * Se identifican de DOS formas, porque Android y este equipo no coinciden:
 *   - keyCode: el codigo estandar de la tecla. Es la fuente FIABLE: el nombre
 *     ("KEYCODE_VOLUME_UP") viene en el propio evento de accesibilidad y se
 *     resuelve con KeyEvent.keyCodeFromString(). Ademas el codigo crudo (24, 4...)
 *     tambien se admite.
 *   - logName: como lo escribe el kernel/logcat (Btn_bixby, Btn_touch...).
 *     Sirve para las lineas de logcat cuando el equipo si las emite.
 *
 * Dato del equipo: el volumen NO aparece como Btn_vol_up (sale como "Btn_touch"
 * del touchscreen), asi que la unica forma de capturarlo es por keycode.
 */
enum class Key(
    val keyCode: Int,
    val logName: String,
    val altLogName: String?,
    val label: String
) {
    HOME(3, "Btn_home", null, "Inicio"),
    BACK(4, "Btn_back", null, "Atras"),
    RECENTS(187, "Btn_app_switch", "Btn_recent", "Recientes"),
    VOL_UP(24, "Btn_vol_up", "Btn_volume_up", "Volumen +"),
    VOL_DOWN(25, "Btn_vol_down", "Btn_volume_down", "Volumen -"),
    BIXBY(219, "Btn_bixby", null, "Bixby"),
    CAMERA(27, "Btn_camera", null, "Camara"),
    POWER(26, "Btn_power", null, "Encendido");

    companion object {
        /** Por nombre de boton del kernel: "Btn_bixby". */
        fun byLogName(n: String): Key? = entries.firstOrNull {
            it.logName.equals(n, true) ||
                    (it.altLogName != null && it.altLogName.equals(n, true))
        }

        /** Por codigo numerico de tecla: 219, 24... */
        fun byKeyCode(c: Int): Key? = entries.firstOrNull { it.keyCode == c }

        /**
         * Por nombre de tecla de Android: "KEYCODE_VOLUME_UP".
         * Es la via mas fiable, porque el evento de accesibilidad nos da el
         * nombre del codigo y asi no dependemos de ninguna tabla nuestra.
         */
        fun byNombreAndroid(nombre: String?): Key? {
            if (nombre.isNullOrBlank()) return null
            val c = android.view.KeyEvent.keyCodeFromString(nombre)
            return if (c != android.view.KeyEvent.KEYCODE_UNKNOWN) byKeyCode(c) else null
        }
    }
}