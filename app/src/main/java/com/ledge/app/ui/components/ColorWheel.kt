package com.ledge.app.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun ColorWheel(
    selectedColor: Color,
    enabled: Boolean,
    onColorSelected: (r: Int, g: Int, b: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var size by remember { mutableStateOf(IntSize.Zero) }

    val currentHsv = remember(selectedColor) {
        val hsv = FloatArray(3)
        AndroidColor.rgb(
            (selectedColor.red * 255).toInt(),
            (selectedColor.green * 255).toInt(),
            (selectedColor.blue * 255).toInt()
        ).let { AndroidColor.colorToHSV(it, hsv) }
        hsv
    }

    fun pickAt(offset: Offset) {
        if (!enabled || size.width == 0 || size.height == 0) return
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = (minOf(size.width, size.height) / 2f) - 12f
        val dx = offset.x - cx
        val dy = offset.y - cy
        val dist = hypot(dx, dy).coerceAtMost(radius)
        val angleDeg = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 360.0) % 360.0).toFloat()
        val sat = (dist / radius).coerceIn(0f, 1f)
        val rgb = AndroidColor.HSVToColor(floatArrayOf(angleDeg, sat, 1f))
        onColorSelected(
            AndroidColor.red(rgb),
            AndroidColor.green(rgb),
            AndroidColor.blue(rgb)
        )
    }

    val hueSweepColors = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000)
        )
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .onSizeChanged { size = it }
            .pointerInput(enabled) {
                detectTapGestures { offset -> pickAt(offset) }
            }
            .pointerInput(enabled) {
                detectDragGestures { change, _ ->
                    change.consume()
                    pickAt(change.position)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = (this.size.minDimension / 2f) - 12f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            // Outer ambient glow ring
            drawCircle(
                color = selectedColor.copy(alpha = if (enabled) 0.25f else 0.08f),
                radius = radius + 8f,
                center = center,
                style = Stroke(width = 6f)
            )

            // Hue sweep gradient
            drawCircle(
                brush = Brush.sweepGradient(hueSweepColors, center = center),
                radius = radius,
                center = center,
                alpha = if (enabled) 1f else 0.35f
            )

            // Radial white saturation blend toward center
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, Color.White.copy(alpha = 0f)),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center,
                alpha = if (enabled) 1f else 0.35f
            )

            // Subtle dark rim
            drawCircle(
                color = Color(0xFF282C42),
                radius = radius,
                center = center,
                style = Stroke(width = 3f)
            )

            // Thumb indicator
            val angleRad = currentHsv[0] * PI / 180.0
            val thumbDist = currentHsv[1] * radius
            val thumbCenter = Offset(
                x = center.x + (cos(angleRad) * thumbDist).toFloat(),
                y = center.y + (sin(angleRad) * thumbDist).toFloat()
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.45f),
                radius = 18f,
                center = thumbCenter
            )
            drawCircle(
                color = selectedColor,
                radius = 14f,
                center = thumbCenter
            )
            drawCircle(
                color = Color.White,
                radius = 15f,
                center = thumbCenter,
                style = Stroke(width = 4f)
            )
        }
    }
}
