package com.jamunoza.kidspanel

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = Session(this)
        val api = HaApi(session)
        setContent {
            MaterialTheme {
                var loggedIn by remember { mutableStateOf(session.loggedIn) }
                if (loggedIn) {
                    EntitiesScreen(api) {
                        session.clear()
                        loggedIn = false
                    }
                } else {
                    LoginScreen(api, session.baseUrl) { loggedIn = true }
                }
            }
        }
    }
}

@Composable
fun LoginScreen(api: HaApi, lastUrl: String, onSuccess: () -> Unit) {
    var url by remember { mutableStateOf(lastUrl.ifEmpty { "http://homeassistant.local:8123" }) }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Panel Casa", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(url, { url = it }, label = { Text("Servidor") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(user, { user = it }, label = { Text("Usuario") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            pass, { pass = it }, label = { Text("Contraseña") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Spacer(Modifier.height(16.dp))
        Button(
            enabled = !busy && url.isNotBlank() && user.isNotBlank() && pass.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                busy = true
                error = null
                scope.launch {
                    try {
                        api.login(url, user, pass)
                        onSuccess()
                    } catch (e: AuthException) {
                        error = e.message
                    } catch (e: Exception) {
                        error = "No se pudo conectar con el servidor"
                    }
                    busy = false
                }
            },
        ) { Text(if (busy) "Entrando…" else "Entrar") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntitiesScreen(api: HaApi, onLogout: () -> Unit) {
    var entities by remember { mutableStateOf<List<Entity>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        while (true) {
            try {
                entities = api.entities()
                error = null
            } catch (e: AuthException) {
                onLogout()
                return@LaunchedEffect
            } catch (e: Exception) {
                error = "Sin conexión con la casa"
            }
            delay(3000)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mi casa") },
                actions = { TextButton(onClick = onLogout) { Text("Salir") } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) }
            if (entities.isEmpty() && error == null) {
                Text("No tienes dispositivos asignados.", modifier = Modifier.padding(16.dp))
            }
            LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(entities, key = { it.id }) { e ->
                    EntityCard(e) { service ->
                        scope.launch {
                            try {
                                api.callService(e.id, service)
                                entities = api.entities()
                            } catch (_: Exception) {
                                error = "No se pudo ejecutar la acción"
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EntityCard(e: Entity, call: (String) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text(e.name, style = MaterialTheme.typography.titleMedium)
                Text(e.state, style = MaterialTheme.typography.bodySmall)
            }
            when {
                "turn_on" in e.services && "turn_off" in e.services && e.state in setOf("on", "off") ->
                    Switch(e.state == "on", { call(if (it) "turn_on" else "turn_off") })
                e.domain == "cover" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ call("open_cover") }) { Text("Abrir") }
                    OutlinedButton({ call("close_cover") }) { Text("Cerrar") }
                }
                e.domain == "button" -> Button({ call("press") }) { Text("Pulsar") }
                "turn_on" in e.services -> Button({ call("turn_on") }) { Text("Activar") }
            }
        }
    }
}
