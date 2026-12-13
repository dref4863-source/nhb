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
    LONG("pulsacion larga")
}

/** Grupo de acciones, solo para ordenar el menu. */
enum class ActionGroup { FLASHLIGHT, NAV, APPS }

/**
 * Acciones disponibles. Se ha recortado a lo util para que el gasto y la
 * superficie de permisos sean minimos: linterna, navegacion y abrir apps.
 */
enum class Action(
    val label: String,
    val group: ActionGroup,
    val needsPayload: Boolean = false
) {
    NONE("Ninguna", ActionGroup.FLASHLIGHT),

    // --- LINTERNA (va la primera en el menu) ---
    FLASHLIGHT_ON("Encender linterna", ActionGroup.FLASHLIGHT),
    FLASHLIGHT_OFF("Apagar linterna", ActionGroup.FLASHLIGHT),
    FLASHLIGHT("Linterna (alternar)", ActionGroup.FLASHLIGHT),

    // --- NAVEGACION (por accesibilidad, sin Shizuku) ---
    BACK("Atras", ActionGroup.NAV),
    HOME("Inicio", ActionGroup.NAV),
    RECENTS("Recientes", ActionGroup.NAV),

    // --- ABRIR ---
    OPEN_CAMERA("Abrir camara", ActionGroup.APPS),
    OPEN_SETTINGS("Ajustes del sistema", ActionGroup.APPS),
    LAUNCH_APP("Abrir una app (paquete)", ActionGroup.APPS, needsPayload = true),
    OPEN_URL("Abrir una URL", ActionGroup.APPS, needsPayload = true)
}

object Buttons {
    val ALL = listOf(
        ButtonDef(Key.BIXBY, "Bixby"),
        ButtonDef(Key.VOL_UP, "Volumen +"),
        ButtonDef(Key.VOL_DOWN, "Volumen -")
    )
}