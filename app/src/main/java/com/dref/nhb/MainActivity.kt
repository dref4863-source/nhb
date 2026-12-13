package com.dref.nhb

import android.content.Intent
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
 * Interfaz de NHB (version ligera).
 *
 * Se ha quitado todo lo que gastaba sin aportar: permiso de logs, lector de
 * logcat, servicio en primer plano y las acciones que no se usan. Quedan solo:
 *   - 3 botones: Bixby, Volumen +, Volumen -
 *   - 2 fuentes: accesibilidad (volumen) y hardware (Bixby)
 *   - acciones de linterna, navegacion y abrir apps
 */
class MainActivity : ComponentActivity() {

    private var accesibilidad by mutableStateOf(false)
    private var hardware by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCtx.ctx = applicationContext
        Prefs.init(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF101418)) {
                    Pantalla(
                        accesibilidad = accesibilidad,
                        hardware = hardware,
                        onAccesibilidad = { abrirAccesibilidad() },
                        onReintentarHardware = { reintentarHardware() },
                        onTorch = { on -> if (on) TorchController.encender(applicationContext) else TorchController.apagar(applicationContext) },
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
        accesibilidad = accesibilidadActiva()
        hardware = RawKeyReader.estaActivo()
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

    /** Relanza la captura de hardware (util si Shizuku se reinicio). */
    private fun reintentarHardware() {
        RawKeyReader.detener()
        RawKeyReader.iniciar(applicationContext)
        refrescar()
    }
}

@Composable
fun Pantalla(
    accesibilidad: Boolean,
    hardware: Boolean,
    onAccesibilidad: () -> Unit,
    onReintentarHardware: () -> Unit,
    onTorch: (Boolean) -> Unit,
    onRefrescar: () -> Unit
) {
    var elegido by remember { mutableStateOf<Pair<Key, Gesture>?>(null) }
    var conPayload by remember { mutableStateOf<Pair<Key, Gesture>?>(null) }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().background(Color(0xFF1B2430)).padding(14.dp)) {
            Text(
                "NHB · remapeo de botones",
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp
            )
        }

        LazyColumn(Modifier.fillMaxSize().padding(12.dp)) {

            // ---- 0) Última tecla detectada (verificacion inmediata) ----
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
                            color = Color(0xFFFFC107), fontWeight = FontWeight.Bold, fontSize = 12.sp
                        )
                        Text(
                            KeyGestures.ultimaTecla, color = Color(0xFF64B5F6), fontSize = 16.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        val ms = KeyGestures.ultimaTeclaMs
                        if (ms > 0 && tick >= 0) {
                            val seg = (android.os.SystemClock.elapsedRealtime() - ms) / 1000
                            Text("hace ${seg} s", color = Color(0xFF9FB3C8), fontSize = 11.sp)
                        }
                    }
                }
            }

            // ---- 1) ESTADO (solo 2 elementos: lo minimo imprescindible) ----
            item { Titulo("ESTADO") }
            item {
                Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Estado(
                            "Accesibilidad (volumen, navegacion)",
                            accesibilidad, if (accesibilidad) null else "Activar", onAccesibilidad
                        )
                        Sep()
                        Estado(
                            "Captura de hardware · Bixby (Shizuku)",
                            hardware, if (hardware) null else "Reintentar", onReintentarHardware
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = onRefrescar, modifier = Modifier.fillMaxWidth()) {
                            Text("Refrescar estado")
                        }
                    }
                }
            }

            // ---- 2) LINTERNA (acceso rapido) ----
            item { Titulo("LINTERNA") }
            item {
                Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(Modifier.padding(12.dp)) {
                        Button(
                            onClick = { onTorch(true) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFFB300), contentColor = Color.Black
                            )
                        ) { Text("ENCENDER") }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { onTorch(false) }, modifier = Modifier.weight(1f)) {
                            Text("Apagar")
                        }
                    }
                }
            }

            // ---- 3) BOTONES Y GESTOS ----
            item { Titulo("BOTONES Y GESTOS") }
            items(Buttons.ALL) { btn ->
                BotonCard(btn) { g -> elegido = btn.key to g }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    // ---- Selector de accion a pantalla completa (linterna arriba) ----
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
                        MenuAcciones(Prefs.getAction(key, gesto)) { a ->
                            Prefs.setAction(key, gesto, a)
                            elegido = null
                            if (a.needsPayload) conPayload = key to gesto
                        }
                    }
                    Box(Modifier.fillMaxWidth().background(Color(0xFF1B2430)).padding(10.dp)) {
                        TextButton(onClick = { elegido = null }, modifier = Modifier.fillMaxWidth()) {
                            Text("Cerrar")
                        }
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

/** Lista de acciones agrupada; la LINTERNA siempre va primero. */
@Composable
fun MenuAcciones(actual: Action, onElegir: (Action) -> Unit) {
    val linterna = Action.entries.filter { it.group == ActionGroup.FLASHLIGHT }
    val resto = Action.entries.filter { it.group != ActionGroup.FLASHLIGHT }

    Text("LINTERNA", color = Color(0xFFFFC107), fontWeight = FontWeight.Bold, fontSize = 13.sp)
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
    ActionGroup.APPS -> "ABRIR"
}

@Composable
fun FilaAccion(a: Action, actual: Action, onElegir: (Action) -> Unit) {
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
fun Estado(titulo: String, ok: Boolean, boton: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(10.dp).background(if (ok) Color(0xFF4CAF50) else Color(0xFFF44336)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, color = Color.White, fontSize = 14.sp)
            Text(
                if (ok) "ACTIVO" else "DESACTIVADO",
                color = if (ok) Color(0xFF4CAF50) else Color(0xFFF44336), fontSize = 11.sp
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
                Text("Paquete de app o URL.", fontSize = 12.sp, color = Color.Gray)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = texto, onValueChange = { texto = it })
            }
        },
        confirmButton = { TextButton(onClick = { onGuardar(texto) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } }
    )
}