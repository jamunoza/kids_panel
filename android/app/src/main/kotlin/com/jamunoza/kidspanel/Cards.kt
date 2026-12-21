package com.jamunoza.kidspanel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

typealias Call = (String, String, JSONObject?) -> Unit

private val cardShape = RoundedCornerShape(22.dp)

@Composable
private fun KidsCard(content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = Palette.card),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Column(Modifier.padding(18.dp)) { content() }
    }
}

private val swatches = listOf(
    Color(0xFFFF4D4D) to listOf(255, 77, 77),
    Color(0xFFFF9F1C) to listOf(255, 159, 28),
    Color(0xFFFFD93D) to listOf(255, 217, 61),
    Color(0xFF4CD964) to listOf(76, 217, 100),
    Color(0xFF3FA9F5) to listOf(63, 169, 245),
    Color(0xFFA259FF) to listOf(162, 89, 255),
    Color(0xFFFF6FB5) to listOf(255, 111, 181),
)

private val temps = listOf("Cálida" to 2700, "Neutra" to 4000, "Fría" to 6500)

@Composable
fun LightCard(e: Entity, call: Call) {
    val on = e.state == "on"
    val tint = e.rgb?.let { Color(it.first, it.second, it.third) } ?: Palette.warm
    KidsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BulbIcon(on, tint)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(e.name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (!on) "Apagada" else e.brightnessPct?.let { "Encendida · $it%" } ?: "Encendida",
                    fontSize = 13.sp, color = Color.Gray,
                )
            }
            Switch(on, { call(e.id, if (it) "turn_on" else "turn_off", null) })
        }
        if (on && e.canDim) {
            var level by remember(e.brightnessPct) { mutableFloatStateOf((e.brightnessPct ?: 100).toFloat()) }
            Spacer(Modifier.height(10.dp))
            Text("Intensidad", fontSize = 13.sp, color = Color.Gray)
            Slider(
                value = level,
                onValueChange = { level = it },
                valueRange = 1f..100f,
                onValueChangeFinished = {
                    call(e.id, "turn_on", JSONObject().put("brightness_pct", level.toInt()))
                },
            )
        }
        if (on && e.canColor) {
            Spacer(Modifier.height(6.dp))
            Text("Color", fontSize = 13.sp, color = Color.Gray)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                swatches.forEach { (c, rgb) ->
                    Spacer(
                        Modifier.size(34.dp).clip(CircleShape).background(c)
                            .clickable {
                                call(e.id, "turn_on", JSONObject().put("rgb_color", JSONArray(rgb)))
                            },
                    )
                }
            }
        }
        if (on && e.canTemp) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                temps.forEach { (label, k) ->
                    OutlinedButton(
                        onClick = { call(e.id, "turn_on", JSONObject().put("color_temp_kelvin", k)) },
                        border = BorderStroke(1.dp, Palette.primary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) { Text(label, fontSize = 12.sp, maxLines = 1, softWrap = false) }
                }
            }
        }
    }
}

@Composable
private fun CoverButton(label: String, modifier: Modifier, outlined: Boolean = false, onClick: () -> Unit) {
    val padding = PaddingValues(horizontal = 4.dp, vertical = 10.dp)
    val text: @Composable () -> Unit = {
        Text(label, fontSize = 14.sp, maxLines = 1, softWrap = false)
    }
    if (outlined) {
        OutlinedButton(onClick, modifier, contentPadding = padding, border = BorderStroke(1.dp, Palette.primary)) { text() }
    } else {
        Button(onClick, modifier, contentPadding = padding) { text() }
    }
}

@Composable
fun CoverCard(e: Entity, call: Call) {
    val pos = e.position ?: if (e.state == "open") 100 else 0
    KidsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BlindIcon(pos)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(e.name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    when {
                        e.state == "opening" -> "Abriendo…"
                        e.state == "closing" -> "Cerrando…"
                        e.position != null -> "Abierta al ${e.position}%"
                        e.state == "open" -> "Abierta"
                        else -> "Cerrada"
                    },
                    fontSize = 13.sp, color = Color.Gray,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CoverButton("Abrir", Modifier.weight(1f)) { call(e.id, "open_cover", null) }
            if (e.canStop) {
                CoverButton("Parar", Modifier.weight(1f), outlined = true) { call(e.id, "stop_cover", null) }
            }
            CoverButton("Cerrar", Modifier.weight(1f)) { call(e.id, "close_cover", null) }
        }
        if (e.canPosition) {
            var level by remember(e.position) { mutableFloatStateOf(pos.toFloat()) }
            Spacer(Modifier.height(8.dp))
            Text("Apertura: ${level.toInt()}%", fontSize = 13.sp, color = Color.Gray)
            Slider(
                value = level,
                onValueChange = { level = it },
                valueRange = 0f..100f,
                onValueChangeFinished = {
                    call(e.id, "set_cover_position", JSONObject().put("position", level.toInt()))
                },
            )
        }
    }
}

@Composable
fun GenericCard(e: Entity, call: Call) {
    KidsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(e.state, fontSize = 13.sp, color = Color.Gray)
            }
            when {
                "turn_on" in e.services && "turn_off" in e.services && e.state in setOf("on", "off") ->
                    Switch(e.state == "on", { call(e.id, if (it) "turn_on" else "turn_off", null) })
                e.domain == "button" -> Button({ call(e.id, "press", null) }) { Text("Pulsar") }
                "turn_on" in e.services -> Button({ call(e.id, "turn_on", null) }) { Text("Activar") }
            }
        }
    }
}
