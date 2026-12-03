package com.lumas.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.lumas.app.ui.theme.LocalLumasPalette

@Composable
fun LumasMark(
    modifier: Modifier = Modifier,
    color: Color = LocalLumasPalette.current.textSoft,
    accentColor: Color = LocalLumasPalette.current.accent
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 100f
        val sy = size.height / 100f
        val scale = minOf(sx, sy)

        // Open circular arc: M50 10 A40 40 0 1 0 88.5 60.5
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = -255f,
            useCenter = false,
            topLeft = Offset(10f * scale, 10f * scale),
            size = Size(80f * scale, 80f * scale),
            style = Stroke(width = 12f * scale, cap = StrokeCap.Round)
        )

        // 4-point star sparkle centered around (55, 44)
        val star = Path().apply {
            moveTo(55f * scale, 21f * scale)
            cubicTo(56f * scale, 37f * scale, 62f * scale, 43f * scale, 78f * scale, 44f * scale)
            cubicTo(62f * scale, 45f * scale, 56f * scale, 51f * scale, 55f * scale, 67f * scale)
            cubicTo(54f * scale, 51f * scale, 48f * scale, 45f * scale, 32f * scale, 44f * scale)
            cubicTo(48f * scale, 43f * scale, 54f * scale, 37f * scale, 55f * scale, 21f * scale)
            close()
        }
        drawPath(path = star, color = color)

        // Lavender accent dot at (81, 21) r=6.5
        drawCircle(
            color = accentColor,
            radius = 6.5f * scale,
            center = Offset(81f * scale, 21f * scale)
        )
    }
}
