package com.dref.nhb

import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {

    private val permCode = 77

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        AppCtx.ctx = applicationContext
        KeyRouter.handler = KeyGestureHandler

        Shizuku.addRequestPermissionResultListener { _, grant ->
            shizukuGranted = grant == PackageManager.PERMISSION_GRANTED
        }

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF101418)) {
                    PantallaPrincipal(
                        onPedirShizuku = { pedirShizuku() },
                        onAbrirAccesibilidad = {
                            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        accesibilidadActiva = estaAccesibilidadActiva()
        shizukuDisponible = Shell.disponible()
        shizukuGranted = permisoShizukuConcedido()
    }

    private fun pedirShizuku() {
        try {
            if (!Shizuku.pingBinder()) return
            if (Shizuku.isPreV11()) return
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                shizukuGranted = true
                return
            }
            Shizuku.requestPermission(permCode)
        } catch (t: Throwable) {
            // Shizuku no instalado / no corriendo
        }
    }

    private fun permisoShizukuConcedido(): Boolean = try {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (t: Throwable) {
        false
    }

    private fun estaAccesibilidadActiva(): Boolean {
        val esperado = "$packageName/${KeysAccessibilityService::class.java.name}"
        val activos = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return activos.split(':').any { it.equals(esperado, true) } ||
                KeysAccessibilityService.instance != null
    }
}

// ---- estado compartido (fuera de Compose para refrescar en onResume) ----
private var accesibilidadActiva by mutableStateOf(false)
private var shizukuDisponible by mutableStateOf(false)
private var shizukuGranted by mutableStateOf(false)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaPrincipal(
    onPedirShizuku: () -> Unit,
    onAbrirAccesibilidad: () -> Unit
) {
    var expandido by remember { mutableStateOf<String?>(null) }
    var editando by remember { mutableStateOf<Pair<ButtonDef, Gesture>?>(null) }
    var conPayload by remember { mutableStateOf<Pair<ButtonDef, Gesture>?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("NHB · remapeo de botones") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF1B2430),
                    titleContentColor = Color.White
                )
            )
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().padding(12.dp)
        ) {
            EstadoCard(accesibilidadActiva, shizukuGranted, onAbrirAccesibilidad, onPedirShizuku)
            Spacer(Modifier.height(10.dp))
            Text(
                "Botones",
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                modifier = Modifier.padding(vertical = 4.dp)
            )
            LazyColumn(Modifier.fillMaxSize()) {
                items(Buttons.ALL) { btn ->
                    BotonCard(
                        btn = btn,
                        abierto = expandido == btn.id,
                        onToggle = { expandido = if (expandido == btn.id) null else btn.id },
                        onElegir = { g -> editando = btn to g }
                    )
                }
            }
        }
    }

    editando?.let { (btn, g) ->
        SelectorAccion(
            titulo = "${btn.label} · ${g.label}",
            actual = Prefs.getAction(btn.id, g),
            onCerrar = { editando = null },
            onElegir = { a ->
                Prefs.setAction(btn.id, g, a)
                editando = null
                if (a.necesitaPayload()) conPayload = btn to g
            }
        )
    }

    conPayload?.let { (btn, g) ->
        DialogoPayload(
            titulo = "${btn.label} · ${g.label}",
            inicial = Prefs.getPayload(btn.id, g),
            onGuardar = { v ->
                Prefs.setPayload(btn.id, g, v)
                conPayload = null
            },
            onCerrar = { conPayload = null }
        )
    }
}

/** ¿Esta accion necesita un dato extra (paquete, URL, comando)? */
fun Action.necesitaPayload(): Boolean = when (this) {
    Action.LAUNCH_APP, Action.OPEN_URL, Action.SHELL_COMMAND, Action.BROADCAST_ACTION -> true
    else -> false
}

@Composable
fun EstadoCard(acc: Boolean, shizuku: Boolean, onAcc: () -> Unit, onShizuku: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Fila("Servicio de accesibilidad", acc,
                if (acc) null else "Activar", onAcc)
            Spacer(Modifier.height(8.dp))
            Fila("Shizuku (acciones avanzadas)", shizuku,
                if (shizuku) null else "Pedir permiso", onShizuku)
            if (!acc) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Sin la accesibilidad activada, NHB no puede recibir las pulsaciones " +
                            "de los botones en Android 10.",
                    color = Color(0xFFFFB74D), fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun Fila(titulo: String, ok: Boolean, boton: String?, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(10.dp)
                .background(if (ok) Color(0xFF4CAF50) else Color(0xFFF44336))
        )
        Spacer(Modifier.width(10.dp))
        Text(titulo, color = Color.White, modifier = Modifier.weight(1f))
        if (boton != null) {
            TextButton(onClick = onClick) { Text(boton) }
        } else {
            Text("OK", color = Color(0xFF4CAF50), fontSize = 12.sp)
        }
    }
}

@Composable
fun BotonCard(
    btn: ButtonDef,
    abierto: Boolean,
    onToggle: () -> Unit,
    onElegir: (Gesture) -> Unit
) {
    Card(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Column(Modifier.padding(12.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable { onToggle() },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    btn.label + if (btn.requiresShizuku) "  (Shizuku)" else "",
                    color = Color.White, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(if (abierto) "▲" else "▼", color = Color.Gray)
            }
            if (abierto) {
                Spacer(Modifier.height(8.dp))
                Gesture.entries.forEach { g ->
                    val a = Prefs.getAction(btn.id, g)
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { onElegir(g) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(g.label, color = Color(0xFF9FB3C8), modifier = Modifier.weight(1f))
                        Text(
                            a.label,
                            color = if (a == Action.NONE) Color.Gray else Color(0xFF64B5F6)
                        )
                    }
                    Divider(color = Color(0xFF22303C))
                }
            }
        }
    }
}

@Composable
fun SelectorAccion(
    titulo: String,
    actual: Action,
    onElegir: (Action) -> Unit,
    onCerrar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(titulo) },
        confirmButton = { TextButton(onClick = onCerrar) { Text("Cerrar") } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).heightIn(max = 420.dp)) {
                var grupoActual: ActionGroup? = null
                Action.entries.forEach { a ->
                    if (grupoActual != a.group) {
                        grupoActual = a.group
                        Text(
                            nombreGrupo(a.group),
                            color = Color(0xFF64B5F6), fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable { onElegir(a) }.padding(vertical = 9.dp)
                    ) {
                        Text(a.label, modifier = Modifier.weight(1f))
                        if (a == actual) Text("●", color = Color(0xFF4CAF50))
                        if (a.needsShell) Text("shell", color = Color.Gray, fontSize = 11.sp)
                    }
                }
            }
        }
    )
}

fun nombreGrupo(g: ActionGroup): String = when (g) {
    ActionGroup.NAV -> "Navegacion"
    ActionGroup.MEDIA -> "Multimedia"
    ActionGroup.SYSTEM -> "Sistema"
    ActionGroup.APPS -> "Abrir"
    ActionGroup.SHIZUKU -> "Shizuku"
    ActionGroup.ADVANCED -> "Avanzado"
}

@Composable
fun DialogoPayload(
    titulo: String,
    inicial: String,
    onGuardar: (String) -> Unit,
    onCerrar: () -> Unit
) {
    var texto by remember { mutableStateOf(inicial) }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(titulo) },
        text = {
            Column {
                Text(
                    "Paquete de app (com.ejemplo.app), URL o comando shell.",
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
