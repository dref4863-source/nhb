package com.dref.nhb

/** Un boton de hardware que se puede remapear. */
data class ButtonDef(
    val id: String,
    val label: String,
    val keyCode: Int,
    val requiresShizuku: Boolean = false
)

/** Un gesto sobre un boton. */
enum class Gesture(val label: String) {
    TAP("1 toque"),
    DOUBLE("2 toques"),
    LONG("pulsacion larga")
}

/** Grupo de acciones, solo para ordenar el menu. */
enum class ActionGroup(val label: String) {
    NAV, MEDIA, SYSTEM, APPS, SHIZUKU, ADVANCED
}

/**
 * Todas las acciones que NHB puede ejecutar.
 * needsShell = true -> requiere Shizuku activo (uid 2000).
 */
enum class Action(
    val label: String,
    val group: ActionGroup,
    val needsShell: Boolean = false
) {
    NONE("Ninguna", ActionGroup.ADVANCED),

    BACK("Atras", ActionGroup.NAV),
    HOME("Inicio", ActionGroup.NAV),
    RECENTS("Recientes", ActionGroup.NAV),
    LAST_APP("Ultima app", ActionGroup.NAV, needsShell = true),
    SPLIT_SCREEN("Pantalla dividida", ActionGroup.NAV, needsShell = true),

    PLAY_PAUSE("Reproducir / Pausar", ActionGroup.MEDIA),
    NEXT_TRACK("Siguiente pista", ActionGroup.MEDIA),
    PREV_TRACK("Pista anterior", ActionGroup.MEDIA),
    VOLUME_UP("Subir volumen", ActionGroup.MEDIA),
    VOLUME_DOWN("Bajar volumen", ActionGroup.MEDIA),
    VOLUME_PANEL("Mostrar panel de volumen", ActionGroup.MEDIA),

    FLASHLIGHT("Linterna", ActionGroup.SYSTEM),
    SCREENSHOT("Captura de pantalla", ActionGroup.SYSTEM, needsShell = true),
    ROTATE("Rotar pantalla", ActionGroup.SYSTEM, needsShell = true),
    SCREEN_OFF("Apagar pantalla", ActionGroup.SYSTEM, needsShell = true),
    POWER_MENU("Menu de apagado", ActionGroup.SYSTEM, needsShell = true),
    SILENT_MODE("Silenciar", ActionGroup.SYSTEM),
    VIBRATE_MODE("Vibrar", ActionGroup.SYSTEM),
    NORMAL_MODE("Con sonido", ActionGroup.SYSTEM),
    DND_ON("No molestar: ON", ActionGroup.SYSTEM),
    DND_OFF("No molestar: OFF", ActionGroup.SYSTEM),
    TOGGLE_ROTATION("Bloquear / desbloquear rotacion", ActionGroup.SYSTEM, needsShell = true),
    TOGGLE_BLUETOOTH("Alternar Bluetooth", ActionGroup.SYSTEM, needsShell = true),
    TOGGLE_WIFI("Alternar WiFi", ActionGroup.SYSTEM, needsShell = true),
    BRIGHTNESS_UP("Subir brillo", ActionGroup.SYSTEM, needsShell = true),
    BRIGHTNESS_DOWN("Bajar brillo", ActionGroup.SYSTEM, needsShell = true),

    LAUNCH_APP("Abrir una app", ActionGroup.APPS),
    OPEN_URL("Abrir una URL", ActionGroup.APPS),

    OPEN_ASSISTANT("Asistente de voz", ActionGroup.ADVANCED, needsShell = true),
    KILL_APP("Cerrar app en primer plano", ActionGroup.ADVANCED, needsShell = true),
    SHELL_COMMAND("Comando shell personalizado", ActionGroup.ADVANCED, needsShell = true),
    BROADCAST_ACTION("Enviar accion (broadcast)", ActionGroup.ADVANCED, needsShell = true),
    OPEN_SETTINGS("Ajustes del sistema", ActionGroup.ADVANCED),
    OPEN_CAMERA("Abrir camara", ActionGroup.ADVANCED)
}

object Buttons {
    val ALL = listOf(
        ButtonDef("home", "Inicio", 3),
        ButtonDef("back", "Atras", 4),
        ButtonDef("recents", "Recientes", 187),
        ButtonDef("volume_up", "Volumen +", 24),
        ButtonDef("volume_down", "Volumen -", 25),
        ButtonDef("assistant", "Bixby / Asistente", 219, requiresShizuku = true),
        ButtonDef("camera", "Camara", 27, requiresShizuku = true),
        ButtonDef("media_play", "Multimedia (auricular)", 85)
    )
}
