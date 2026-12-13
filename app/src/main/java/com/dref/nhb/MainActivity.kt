package com.dref.nhb

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Interfaz de NHB.
 *
 * Cambios de la v0.4.0 (para que se entienda de un vistazo):
 *  - La ACCESIBILIDAD es la via principal (es la unica que captura el volumen
 *    y Bixby en este equipo). Se avisa bien claro si esta apagada.
 *  - El menu de acciones es a PANTALLA COMPLETA y desplazable, con la LINTERNA
 *    ARRIBA del todo, para que nunca vuelva a "faltar" esa opcion.
 *  - Hay un boton de "Probar" por accion para comprobarla sin tocar botones.
 */
class MainActivity : ComponentActivity() {

    private var tieneLogs by mutableStateOf(false)
    private var escuchando by mutableStateOf(false)
    private var accesibilidad by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCtx.ctx = applicationContext
        Prefs.init(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF101418)) {
                    Pantalla(
                        tieneLogs = tieneLogs,
                        escuchando = escuchando,
                        accesibilidad = accesibilidad,
                        onAccesibilidad = { abrirAccesibilidad() },
                        onLogcat = { if (!tieneLogs) pedirLogs() else alternarLogcat() },
                        onTorch = { on -> if (on) TorchController.encender(applicationContext) else TorchController.apagar(applicationContext) },
                        onProbar = { k -> KeyGestures.directo(applicationContext, k) },
                        onRefrescar = { refrescar() }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refrescar()
    }

    private fun refrescar() {
        tieneLogs = checkSelfPermission(Manifest.permission.READ_LOGS) ==
                PackageManager.PERMISSION_GRANTED
        escuchando = KeyLogReader.activo()
        accesibilidad = accesibilidadActiva()
        PanelDebug.actualizar()
    }

    private fun accesibilidadActiva(): Boolean {
        val esperado = "$packageName/${KeysAccessibilityService::class.java.name}"
        val activos = try {
            Settings.Secure.getString(
                contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
        } catch (t: Throwable) {
            null
        } ?: return false
        return activos.split(':').any { it.equals(esperado, true) }
    }

    private fun abrirAccesibilidad() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (t: Throwable) {
        }
    }

    private fun pedirLogs() {
        try {
            Shell.runViaShizuku("pm grant com.dref.nhb android.permission.READ_LOGS")
        } catch (t: Throwable) {
        }
        refrescar()
    }

    private fun alternarLogcat() {
        if (escuchando) {
            stopService(Intent(this, LogcatService::class.java))
            KeyLogReader.detener()
        } else {
            val i = Intent(this, LogcatService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i)
            else startService(i)
        }
        escuchando = !escuchando
    }
}

/** Registro visible para diagnosticar sin cables. */
object PanelDebug {
    var texto by mutableStateOf("(sin eventos todavia)")
    var mostrar by mutableStateOf(false)

    fun actualizar() {
        try {
            val p = Runtime.getRuntime().exec(
                arrayOf("logcat", "-d", "-t", "60", "-s", "NHB-RAW:V", "NHB:V", "NHB-KEY:V")
            )
            val out = p.inputStream.bufferedReader().readText()
            p.waitFor()
            val limpio = out.lineSequence()
                .filter { it.contains("NHB") && !it.contains("beginning") }
                .toList().takeLast(14).joinToString("\n")
            texto = limpio.ifBlank { "(sin eventos todavia)" }
        } catch (t: Throwable) {
            texto = "error: ${t.message}"
        }
    }
}

@Composable
fun Pantalla(
    tieneLogs: Boolean,
    escuchando: Boolean,
    accesibilidad: Boolean,
    onAccesibilidad: () -> Unit,
    onLogcat: () -> Unit,
    onTorch: (Boolean) -> Unit,
    onProbar: (Key) -> Unit,
    onRefrescar: () -> Unit
) {
    var elegido by remember { mutableStateOf<Pair<Key, Gesture>?>(null) }
    var conPayload by remember { mutableStateOf<Pair<Key, Gesture>?>(null) }
    var prueba by remember { mutableStateOf<Action?>(null) }

    Column(Modifier.fillMaxSize()) {
        // ---- Cabecera ----
        Box(
            Modifier.fillMaxWidth().background(Color(0xFF1B2430)).padding(14.dp)
        ) {
            Text(
                "NHB · remapeo de botones",
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp
            )
        }

        Column(Modifier.fillMaxSize().padding(12.dp)) {
            LazyColumn(Modifier.fillMaxSize()) {

                // ---- 0) ULTIMA TECLA DETECTADA (verificacion inmediata) ----
                item {
                    var tick by remember { mutableStateOf(0) }
                    LaunchedEffect(Unit) {
                        while (true) {
                            kotlinx.coroutines.delay(1000)
                            tick++
                        }
                    }
                    Card(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF17242E))
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                "ÚLTIMA TECLA DETECTADA",
                                color = Color(0xFFFFC107), fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                KeyGestures.ultimaTecla,
                                color = Color(0xFF64B5F6), fontSize = 16.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            val ms = KeyGestures.ultimaTeclaMs
                            if (ms > 0 && tick >= 0) {
                                val seg = (android.os.SystemClock.elapsedRealtime() - ms) / 1000
                                Text(
                                    "hace ${seg} s",
                                    color = Color(0xFF9FB3C8), fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                // ---- 1) LINTERNA: lo primero de todo, siempre visible ----
                item { Titulo("LINTERNA") }
                item {
                    Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Row(Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { onTorch(true) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFFFB300),
                                        contentColor = Color.Black
                                    )
                                ) { Text("ENCENDER") }
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { onTorch(false) },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Apagar") }
                            }
                            Text(
                                "Para asignarla a un boton abajo: elige el boton y el gesto.",
                                color = Color(0xFF9FB3C8), fontSize = 11.sp,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                }

                // ---- 2) ESTADO ----
                item { Titulo("ESTADO") }
                item {
                    Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Estado(
                                "Accesibilidad (necesaria para los botones)",
                                accesibilidad,
                                if (accesibilidad) null else "Activar", onAccesibilidad,
                                obligatorio = true
                            )
                            Sep()
                            Estado(
                                "Permiso de logs (diagnostico)",
                                tieneLogs,
                                if (tieneLogs) if (escuchando) "Detener" else "Escuchar" else "Dar permiso",
                                onLogcat, obligatorio = false
                            )
                            Sep()
                            Estado("Motor de acciones (accesibilidad)",
                                ActionExecutor.servicio != null, null, {}, obligatorio = false)
                            Sep()
                            Estado("Captura del hardware · Bixby (Shizuku)",
                                RawKeyReader.estaActivo(), null, {}, obligatorio = false)
                            Spacer(Modifier.height(8.dp))
                            Row {
                                OutlinedButton(onClick = onRefrescar, modifier = Modifier.weight(1f)) {
                                    Text("Refrescar estado")
                                }
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { PanelDebug.mostrar = !PanelDebug.mostrar },
                                    modifier = Modifier.weight(1f)
                                ) { Text(if (PanelDebug.mostrar) "Ocultar log" else "Ver log") }
                            }
                            if (PanelDebug.mostrar) {
                                Text(
                                    PanelDebug.texto, color = Color(0xFF8FA8BF), fontSize = 10.sp,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                        }
                    }
                }

                // ---- 3) PROBAR ACCIONES SIN TOCAR BOTONES ----
                item { Titulo("PROBAR UNA ACCION (sin tocar ningun boton)") }
                item {
                    Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            MenuAcciones(
                                titulo = "Elige una accion y se ejecuta al momento:",
                                actual = prueba,
                                onElegir = { a -> prueba = a; ActionExecutor.run(
                                    AppCtx.ctx ?: return@MenuAcciones, a, "") }
                            )
                        }
                    }
                }

                // ---- 4) BOTONES Y GESTOS ----
                item { Titulo("BOTONES Y GESTOS") }
                item {
                    Text(
                        "Toca cualquier gesto para elegir su accion.",
                        color = Color(0xFF9FB3C8), fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                items(Buttons.ALL) { btn ->
                    BotonCard(btn) { g -> elegido = btn.key to g }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }

    // ---- Selector de accion: PANTALLA COMPLETA y desplazable, linterna arriba ----
    elegido?.let { (key, gesto) ->
        val botonLabel = Buttons.ALL.firstOrNull { it.key == key }?.label ?: key.label
        Dialog(
            onDismissRequest = { elegido = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(Modifier.fillMaxSize(), color = Color(0xFF101418)) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxWidth().background(Color(0xFF1B2430)).padding(14.dp)) {
                        Column {
                            Text(
                                "Asignar accion a $botonLabel · ${gesto.label}",
                                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp
                            )
                            Text(
                                "Desplaza para ver todas las opciones",
                                color = Color(0xFF9FB3C8), fontSize = 11.sp
                            )
                        }
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp)) {
                        MenuAcciones(
                            titulo = null,
                            actual = Prefs.getAction(key, gesto),
                            onElegir = { a ->
                                Prefs.setAction(key, gesto, a)
                                elegido = null
                                if (a.needsPayload) conPayload = key to gesto
                            }
                        )
                    }
                    Box(Modifier.fillMaxWidth().background(Color(0xFF1B2430)).padding(10.dp)) {
                        TextButton(
                            onClick = { elegido = null },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Cerrar") }
                    }
                }
            }
        }
    }

    conPayload?.let { (key, gesto) ->
        val botonLabel = Buttons.ALL.firstOrNull { it.key == key }?.label ?: key.label
        DialogoPayload(
            "$botonLabel · ${gesto.label}",
            Prefs.getPayload(key, gesto),
            onGuardar = { v -> Prefs.setPayload(key, gesto, v); conPayload = null },
            onCerrar = { conPayload = null }
        )
    }
}

/** Lista de acciones agrupada. La LINTERNA va siempre en primer lugar. */
@Composable
fun MenuAcciones(
    titulo: String?,
    actual: Action?,
    onElegir: (Action) -> Unit
) {
    if (titulo != null) {
        Text(titulo, color = Color.White, fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 6.dp))
    }
    val linterna = Action.entries.filter { it.group == ActionGroup.FLASHLIGHT }
    val resto = Action.entries.filter { it.group != ActionGroup.FLASHLIGHT }

    Text("LINTERNA", color = Color(0xFFFFC107), fontWeight = FontWeight.Bold, fontSize = 13.sp,
        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp))
    linterna.forEach { a -> FilaAccion(a, actual, onElegir) }

    for (grupo in ActionGroup.entries.filter { it != ActionGroup.FLASHLIGHT }) {
        val lista = resto.filter { it.group == grupo }
        if (lista.isEmpty()) continue
        Text(
            etiqueta(grupo), color = Color(0xFF64B5F6), fontWeight = FontWeight.Bold, fontSize = 13.sp,
            modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
        )
        lista.forEach { a -> FilaAccion(a, actual, onElegir) }
    }
}

fun etiqueta(g: ActionGroup): String = when (g) {
    ActionGroup.FLASHLIGHT -> "LINTERNA"
    ActionGroup.NAV -> "NAVEGACION"
    ActionGroup.MEDIA -> "MULTIMEDIA"
    ActionGroup.SYSTEM -> "SISTEMA"
    ActionGroup.APPS -> "ABRIR"
    ActionGroup.ADVANCED -> "AVANZADO"
}

@Composable
fun FilaAccion(a: Action, actual: Action?, onElegir: (Action) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onElegir(a) }.padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(a.label, color = Color.White, modifier = Modifier.weight(1f), fontSize = 16.sp)
        if (a == actual) Text("● elegida", color = Color(0xFF4CAF50), fontSize = 12.sp)
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF22303C)))
}

@Composable
fun Titulo(t: String) {
    Text(
        t, color = Color(0xFF9FB3C8), fontWeight = FontWeight.Bold, fontSize = 12.sp,
        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)
    )
}

@Composable
fun Sep() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF22303C)))
}

@Composable
fun Estado(
    titulo: String, ok: Boolean, boton: String?, onClick: () -> Unit, obligatorio: Boolean
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(10.dp).background(if (ok) Color(0xFF4CAF50) else Color(0xFFF44336)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, color = Color.White, fontSize = 14.sp)
            Text(
                if (ok) "ACTIVO" else if (obligatorio) "DESACTIVADO · pulsar para activar"
                else "inactivo",
                color = if (ok) Color(0xFF4CAF50) else Color(0xFFF44336),
                fontSize = 11.sp
            )
        }
        if (boton != null) Button(onClick = onClick, shape = RoundedCornerShape(6.dp)) { Text(boton) }
    }
}

@Composable
fun BotonCard(btn: ButtonDef, onElegir: (Gesture) -> Unit) {
    Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(btn.label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(4.dp))
            Gesture.entries.forEach { g ->
                val a = Prefs.getAction(btn.key, g)
                Row(
                    Modifier.fillMaxWidth().clickable { onElegir(g) }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(g.label, color = Color(0xFF9FB3C8), modifier = Modifier.weight(1f))
                    Text(
                        a.label,
                        color = if (a == Action.NONE) Color(0xFF7A8A99) else Color(0xFF64B5F6)
                    )
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF22303C)))
            }
        }
    }
}

@Composable
fun DialogoPayload(
    titulo: String, inicial: String, onGuardar: (String) -> Unit, onCerrar: () -> Unit
) {
    var texto by remember { mutableStateOf(inicial) }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(titulo) },
        text = {
            Column {
                Text(
                    "Paquete de app, URL, comando shell o accion de broadcast.",
                    fontSize = 12.sp, color = Color.Gray
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = texto, onValueChange = { texto = it })
            }
        },
        confirmButton = { TextButton(onClick = { onGuardar(texto) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } }
    )
}