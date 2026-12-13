package com.dref.nhb

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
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

        Shizuku.addRequestPermissionResultListener { _, grant ->
            shizukuGranted = grant == PackageManager.PERMISSION_GRANTED
            if (grant == PackageManager.PERMISSION_GRANTED) iniciarEscucha()
        }

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF101418)) {
                    PantallaPrincipal(
                        onPedirShizuku = { pedirShizuku() },
                        onToggleEscucha = { activa -> if (activa) iniciarEscucha() else pararEscucha() },
                        onTorchOn = { TorchController.encender(applicationContext) },
                        onTorchOff = { TorchController.apagar(applicationContext) }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        shizukuDisponible = Shell.disponible()
        shizukuGranted = permisoShizukuConcedido()
        escuchando = KeyLogReader.activo()
    }

    private fun iniciarEscucha() {
        if (!permisoShizukuConcedido()) return
        val i = Intent(this, LogcatService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
        escuchando = true
    }

    private fun pararEscucha() {
        stopService(Intent(this, LogcatService::class.java))
        KeyLogReader.detener()
        escuchando = false
    }

    private fun pedirShizuku() {
        try {
            if (!Shizuku.pingBinder()) return
            if (Shizuku.isPreV11()) return
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                shizukuGranted = true
                iniciarEscucha()
                return
            }
            Shizuku.requestPermission(permCode)
        } catch (t: Throwable) {
        }
    }

    private fun permisoShizukuConcedido(): Boolean = try {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (t: Throwable) {
        false
    }
}

// ---- estado compartido (fuera de Compose para refrescar en onResume) ----
private var escuchando by mutableStateOf(false)
private var shizukuDisponible by mutableStateOf(false)
private var shizukuGranted by mutableStateOf(false)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaPrincipal(
    onPedirShizuku: () -> Unit,
    onToggleEscucha: (Boolean) -> Unit,
    onTorchOn: () -> Unit,
    onTorchOff: () -> Unit
) {
    var expandido by remember { mutableStateOf<Key?>(null) }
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
        Column(Modifier.padding(pad).fillMaxSize().padding(12.dp)) {
            EstadoCard(escuchando, shizukuGranted, onPedirShizuku, onToggleEscucha, onTorchOn, onTorchOff)
            Spacer(Modifier.height(10.dp))
            Text(
                "Botones", color = Color.White, fontWeight = FontWeight.Bold,
                fontSize = 18.sp, modifier = Modifier.padding(vertical = 4.dp)
            )
            LazyColumn(Modifier.fillMaxSize()) {
                items(Buttons.ALL) { btn ->
                    BotonCard(
                        btn = btn,
                        abierto = expandido == btn.key,
                        onToggle = { expandido = if (expandido == btn.key) null else btn.key },
                        onElegir = { g -> editando = btn to g }
                    )
                }
            }
        }
    }

    editando?.let { (btn, g) ->
        SelectorAccion(
            titulo = "${btn.label} · ${g.label}",
            actual = Prefs.getAction(btn.key, g),
            onCerrar = { editando = null },
            onElegir = { a ->
                Prefs.setAction(btn.key, g, a)
                editando = null
                if (a.needsPayload) conPayload = btn to g
            }
        )
    }

    conPayload?.let { (btn, g) ->
        DialogoPayload(
            titulo = "${btn.label} · ${g.label}",
            inicial = Prefs.getPayload(btn.key, g),
            onGuardar = { v ->
                Prefs.setPayload(btn.key, g, v)
                conPayload = null
            },
            onCerrar = { conPayload = null }
        )
    }
}

@Composable
fun EstadoCard(
    escuchando: Boolean,
    shizuku: Boolean,
    onShizuku: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onTorchOn: () -> Unit,
    onTorchOff: () -> Unit
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Fila("Escuchando botones", escuchando, null, {})
            Spacer(Modifier.height(8.dp))
            Fila("Shizuku", shizuku, if (shizuku) null else "Pedir permiso", onShizuku)
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { onToggle(!escuchando) },
                enabled = shizuku,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (escuchando) "Detener escucha" else "Iniciar escucha")
            }
            Spacer(Modifier.height(8.dp))
            Text("Probar linterna", color = Color(0xFF9FB3C8), fontSize = 12.sp)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onTorchOn, modifier = Modifier.weight(1f)) { Text("Encender") }
                Spacer(Modifier.width(6.dp))
                OutlinedButton(onClick = onTorchOff, modifier = Modifier.weight(1f)) { Text("Apagar") }
            }
            if (!shizuku) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "NHB necesita Shizuku (ya lo tienes) para leer los logs del sistema " +
                            "donde aparecen las pulsaciones, igual que hace Button Mapper.",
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
        if (boton != null) TextButton(onClick = onClick) { Text(boton) }
        else Text(if (ok) "OK" else "—", color = Color(0xFF4CAF50), fontSize = 12.sp)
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
                Text(btn.label, color = Color.White, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f))
                Text(if (abierto) "▲" else "▼", color = Color.Gray)
            }
            if (abierto) {
                Spacer(Modifier.height(8.dp))
                Gesture.entries.forEach { g ->
                    val a = Prefs.getAction(btn.key, g)
                    Row(
                        Modifier.fillMaxWidth().clickable { onElegir(g) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(g.label, color = Color(0xFF9FB3C8), modifier = Modifier.weight(1f))
                        Text(a.label, color = if (a == Action.NONE) Color.Gray else Color(0xFF64B5F6))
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
                            nombreGrupo(a.group), color = Color(0xFF64B5F6),
                            fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                        )
                    }
                    Row(Modifier.fillMaxWidth().clickable { onElegir(a) }.padding(vertical = 9.dp)) {
                        Text(a.label, modifier = Modifier.weight(1f))
                        if (a == actual) Text("●", color = Color(0xFF4CAF50))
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
                Text("Paquete de app, URL o comando shell.", fontSize = 12.sp, color = Color.Gray)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = texto, onValueChange = { texto = it })
            }
        },
        confirmButton = { TextButton(onClick = { onGuardar(texto) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } }
    )
}