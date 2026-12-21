package com.jamunoza.kidspanel

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = Session(this)
        val api = HaApi(session)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Palette.primary)) {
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

@Composable
fun EntitiesScreen(api: HaApi, onLogout: () -> Unit) {
    var data by remember { mutableStateOf<Dashboard?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        while (true) {
            try {
                data = api.dashboard()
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

    val call: (String, String, JSONObject?) -> Unit = { id, service, payload ->
        scope.launch {
            try {
                api.callService(id, service, payload)
                data = api.dashboard()
            } catch (_: Exception) {
                error = "No se pudo ejecutar la acción"
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Palette.background)) {
        Header(data?.userName ?: "", onLogout)
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 20.dp))
        }
        val list = data?.entities ?: emptyList()
        if (data != null && list.isEmpty()) {
            Text("No tienes dispositivos asignados.", modifier = Modifier.padding(20.dp))
        }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(list, key = { it.id }) { e ->
                when (e.domain) {
                    "light" -> LightCard(e, call)
                    "cover" -> CoverCard(e, call)
                    else -> GenericCard(e, call)
                }
            }
        }
    }
}

@Composable
fun Header(userName: String, onLogout: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Palette.primary, Palette.primaryDark)))
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                userName.firstOrNull()?.uppercase() ?: "?",
                color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
            )
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text("Hola,", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
            Text(userName, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = onLogout) { Text("Salir", color = Color.White) }
    }
}
