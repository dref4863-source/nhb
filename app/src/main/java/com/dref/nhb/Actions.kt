package com.dref.nhb

/** Un boton que se puede remapear. */
data class ButtonDef(
    val key: Key,
    val label: String
)

/** Un gesto sobre un boton. */
enum class Gesture(val label: String) {
    TAP("1 toque"),
    DOUBLE("2 toques"),
    TRIPLE("3 toques"),
    LONG("pulsacion larga")
}

/** Grupo de acciones, solo para ordenar el menu. */
enum class ActionGroup(val label: String) {
    FLASHLIGHT("LINTERNA"),
    NAV("NAVEGACION"),
    APPS("ABRIR"),
    OPERIT("OPERIT (avanzado)"),
    SYSTEM("SISTEMA (avanzado)"),
    MACRO("MACRO / SECUENCIA")
}

/**
 * Acciones disponibles (v0.9.0: nivel avanzado).
 * needsPayload -> la accion necesita un dato extra.
 */
enum class Action(
    val label: String,
    val group: ActionGroup,
    val needsPayload: Boolean = false,
    val hint: String = ""
) {
    NONE("Ninguna", ActionGroup.FLASHLIGHT),

    FLASHLIGHT_ON("Encender linterna", ActionGroup.FLASHLIGHT),
    FLASHLIGHT_OFF("Apagar linterna", ActionGroup.FLASHLIGHT),
    FLASHLIGHT("Linterna (alternar)", ActionGroup.FLASHLIGHT),

    BACK("Atras", ActionGroup.NAV),
    HOME("Inicio", ActionGroup.NAV),
    RECENTS("Recientes", ActionGroup.NAV),

    OPEN_CAMERA("Abrir camara", ActionGroup.APPS),
    OPEN_SETTINGS("Ajustes del sistema", ActionGroup.APPS),
    LAUNCH_APP("Abrir una app (elegir de la lista)", ActionGroup.APPS, needsPayload = true,
        hint = "se elige de la lista de apps instaladas"),
    OPEN_URL("Abrir una URL", ActionGroup.APPS, needsPayload = true,
        hint = "google.com o https://..."),

    OPERIT_WORKFLOW("Ejecutar workflow de Operit", ActionGroup.OPERIT, needsPayload = true,
        hint = "id del workflow (ej. 27e0d3af)"),
    OPERIT_ACTION("Enviar accion/Intent a Operit", ActionGroup.OPERIT, needsPayload = true,
        hint = "action (ej. com.ai.assistance.operit.TRIGGER_WORKFLOW)"),
    OPERIT_JS("Ejecutar codigo JS en Operit", ActionGroup.OPERIT, needsPayload = true,
        hint = "codigo JS"),

    SCREENSHOT("Captura de pantalla", ActionGroup.SYSTEM),
    LOCK_SCREEN("Bloquear pantalla", ActionGroup.SYSTEM),
    TOGGLE_WIFI("Alternar WiFi", ActionGroup.SYSTEM),
    TOGGLE_BT("Alternar Bluetooth", ActionGroup.SYSTEM),
    TOGGLE_DND("Alternar No molestar", ActionGroup.SYSTEM),
    TOGGLE_ROTATION("Alternar rotacion automatica", ActionGroup.SYSTEM),
    MEDIA_PLAY_PAUSE("Musica: play/pausa", ActionGroup.SYSTEM),
    MEDIA_NEXT("Musica: siguiente", ActionGroup.SYSTEM),
    MEDIA_PREV("Musica: anterior", ActionGroup.SYSTEM),
    VOL_UP_10("Subir volumen (10%)", ActionGroup.SYSTEM),
    VOL_DOWN_10("Bajar volumen (10%)", ActionGroup.SYSTEM),
    BRIGHT_UP("Subir brillo", ActionGroup.SYSTEM),
    BRIGHT_DOWN("Bajar brillo", ActionGroup.SYSTEM),
    SHELL_COMMAND("Ejecutar comando shell (Shizuku)", ActionGroup.SYSTEM, needsPayload = true,
        hint = "comando de shell"),
    PASTE_TEXT("Escribir texto", ActionGroup.SYSTEM, needsPayload = true,
        hint = "texto a escribir"),

    MACRO_RUN("Ejecutar secuencia de acciones", ActionGroup.MACRO, needsPayload = true,
        hint = "nombre1;nombre2;... (ej. OPEN_SETTINGS;SCREENSHOT)"),
    MACRO_TOGGLE("Secuencia intermitente (corre/para)", ActionGroup.MACRO, needsPayload = true,
        hint = "nombre1;nombre2;... (intervalo 3 s)");

    companion object {
        fun byNameOrNull(n: String): Action? = try {
            valueOf(n.trim().uppercase())
        } catch (t: Throwable) {
            null
        }
    }
}

object Buttons {
    val ALL = listOf(
        ButtonDef(Key.BIXBY, "Bixby"),
        ButtonDef(Key.VOL_UP, "Volumen +"),
        ButtonDef(Key.VOL_DOWN, "Volumen -")
    )
}