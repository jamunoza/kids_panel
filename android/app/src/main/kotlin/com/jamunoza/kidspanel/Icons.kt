package com.jamunoza.kidspanel

import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius

object Palette {
    val primary = Color(0xFF3F6FE0)
    val primaryDark = Color(0xFF2B4BB5)
    val background = Color(0xFFF2F4FA)
    val card = Color.White
    val off = Color(0xFFB4BAC8)
    val warm = Color(0xFFFFC83D)
}

/** Bulb drawn on a canvas; glows with [color] when [on]. */
@Composable
fun BulbIcon(on: Boolean, color: Color, size: Dp = 56.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val tint = if (on) color else Palette.off
        if (on) {
            for (i in 0 until 8) {
                rotate(i * 45f + 22.5f, Offset(w / 2, w * 0.4f)) {
                    drawLine(
                        tint.copy(alpha = 0.6f),
                        Offset(w / 2, w * 0.02f), Offset(w / 2, w * 0.1f),
                        strokeWidth = w * 0.04f,
                    )
                }
            }
        }
        drawCircle(tint, radius = w * 0.26f, center = Offset(w / 2, w * 0.4f))
        drawRoundRect(
            tint, Offset(w * 0.38f, w * 0.62f), Size(w * 0.24f, w * 0.12f),
            CornerRadius(w * 0.03f),
        )
        drawRoundRect(
            Color(0xFF8A90A0), Offset(w * 0.4f, w * 0.76f), Size(w * 0.2f, w * 0.08f),
            CornerRadius(w * 0.03f),
        )
        if (on) drawCircle(Color.White.copy(alpha = 0.45f), w * 0.07f, Offset(w * 0.43f, w * 0.33f))
    }
}

/** Window whose blind is lowered according to [position] (HA convention: 100 = fully open, 0 = closed). */
@Composable
fun BlindIcon(position: Int, size: Dp = 56.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val frame = Color(0xFF6B7285)
        val sky = Color(0xFFBFE3FF)
        drawRoundRect(sky, Offset(w * 0.12f, w * 0.12f), Size(w * 0.76f, w * 0.76f), CornerRadius(w * 0.04f))
        // HA position: 100 = fully open, 0 = fully closed.
        val closedFraction = (100 - position.coerceIn(0, 100)) / 100f
        val coverH = w * 0.76f * closedFraction
        if (coverH > 0f) {
            drawRoundRect(Color(0xFFE9ECF3), Offset(w * 0.12f, w * 0.12f), Size(w * 0.76f, coverH), CornerRadius(w * 0.02f))
            var y = w * 0.12f + w * 0.07f
            while (y < w * 0.12f + coverH) {
                drawLine(Color(0xFFC5CAD8), Offset(w * 0.12f, y), Offset(w * 0.88f, y), strokeWidth = w * 0.015f)
                y += w * 0.07f
            }
            drawRoundRect(frame, Offset(w * 0.12f, w * 0.12f + coverH - w * 0.03f), Size(w * 0.76f, w * 0.03f), CornerRadius(w * 0.01f))
        }
        drawRoundRect(
            frame, Offset(w * 0.12f, w * 0.12f), Size(w * 0.76f, w * 0.76f),
            CornerRadius(w * 0.04f), style = Stroke(w * 0.04f),
        )
        val path = Path().apply {
            moveTo(w * 0.1f, w * 0.1f); lineTo(w * 0.9f, w * 0.1f)
        }
        drawPath(path, frame, style = Stroke(w * 0.05f))
    }
}
