package com.dref.nhb

/** Un boton de hardware que se puede remapear. */
data class ButtonDef(
    val key: Key,
    val label: String
)

/** Un gesto sobre un boton. */
enum class Gesture(val label: String) {
    TAP("1 toque"),
    DOUBLE("2 toques"),
    LONG("pulsacion larga")
}

/** Grupo de acciones, solo para ordenar el menu. */
enum class ActionGroup { FLASHLIGHT, NAV, MEDIA, SYSTEM, APPS, ADVANCED }

/**
 * Todas las acciones que NHB puede ejecutar.
 * needsPayload = true -> al elegirla pide un dato extra (paquete, URL, comando).
 */
enum class Action(
    val label: String,
    val group: ActionGroup,
    val needsPayload: Boolean = false
) {
    NONE("Ninguna", ActionGroup.ADVANCED),

    // --- BOTONES DEL DIALOGO: linterna PRIMERO, grupo propio ---
    FLASHLIGHT_ON("Encender linterna", ActionGroup.FLASHLIGHT),
    FLASHLIGHT_OFF("Apagar linterna", ActionGroup.FLASHLIGHT),
    FLASHLIGHT("Linterna (alternar)", ActionGroup.FLASHLIGHT),

    BACK("Atras", ActionGroup.NAV),
    HOME("Inicio", ActionGroup.NAV),
    RECENTS("Recientes", ActionGroup.NAV),
    LAST_APP("Ultima app", ActionGroup.NAV),
    SPLIT_SCREEN("Pantalla dividida", ActionGroup.NAV),

    PLAY_PAUSE("Reproducir / Pausar", ActionGroup.MEDIA),
    NEXT_TRACK("Siguiente pista", ActionGroup.MEDIA),
    PREV_TRACK("Pista anterior", ActionGroup.MEDIA),
    VOLUME_UP("Subir volumen", ActionGroup.MEDIA),
    VOLUME_DOWN("Bajar volumen", ActionGroup.MEDIA),

    SCREENSHOT("Captura de pantalla", ActionGroup.SYSTEM),
    ROTATE("Rotar pantalla", ActionGroup.SYSTEM),
    TOGGLE_ROTATION("Bloquear/desbloquear rotacion", ActionGroup.SYSTEM),
    SCREEN_OFF("Apagar pantalla", ActionGroup.SYSTEM),
    POWER_MENU("Menu de apagado", ActionGroup.SYSTEM),
    SILENT_MODE("Silenciar", ActionGroup.SYSTEM),
    VIBRATE_MODE("Vibrar", ActionGroup.SYSTEM),
    NORMAL_MODE("Con sonido", ActionGroup.SYSTEM),
    DND_ON("No molestar: ON", ActionGroup.SYSTEM),
    DND_OFF("No molestar: OFF", ActionGroup.SYSTEM),
    TOGGLE_BLUETOOTH("Alternar Bluetooth", ActionGroup.SYSTEM),
    TOGGLE_WIFI("Encender WiFi", ActionGroup.SYSTEM),
    BRIGHTNESS_UP("Subir brillo", ActionGroup.SYSTEM),
    BRIGHTNESS_DOWN("Bajar brillo", ActionGroup.SYSTEM),

    LAUNCH_APP("Abrir una app", ActionGroup.APPS, needsPayload = true),
    OPEN_URL("Abrir una URL", ActionGroup.APPS, needsPayload = true),
    OPEN_CAMERA("Abrir camara", ActionGroup.APPS),
    OPEN_SETTINGS("Ajustes del sistema", ActionGroup.APPS),

    OPEN_ASSISTANT("Asistente de voz", ActionGroup.ADVANCED),
    KILL_APP("Cerrar app (paquete)", ActionGroup.ADVANCED, needsPayload = true),
    SHELL_COMMAND("Comando shell", ActionGroup.ADVANCED, needsPayload = true),
    BROADCAST_ACTION("Enviar broadcast", ActionGroup.ADVANCED, needsPayload = true)
}

object Buttons {
    val ALL = listOf(
        ButtonDef(Key.HOME, "Inicio"),
        ButtonDef(Key.BACK, "Atras"),
        ButtonDef(Key.RECENTS, "Recientes"),
        ButtonDef(Key.VOL_UP, "Volumen +"),
        ButtonDef(Key.VOL_DOWN, "Volumen -"),
        ButtonDef(Key.BIXBY, "Bixby"),
        ButtonDef(Key.CAMERA, "Camara"),
        ButtonDef(Key.POWER, "Encendido")
    )
}