package com.ledge.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ledge.app.ui.theme.LedgeColors

@Composable
fun SpectrumVisualizer(
    bars: List<Float>,
    accentColor: Color,
    isActive: Boolean,
    isBeatFlash: Boolean,
    modifier: Modifier = Modifier
) {
    val beatGlow by animateFloatAsState(
        targetValue = if (isBeatFlash && isActive) 0.35f else 0.05f,
        animationSpec = tween(durationMillis = 120),
        label = "beatGlow"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        accentColor.copy(alpha = beatGlow),
                        LedgeColors.Surface
                    )
                )
            )
            .border(
                width = 1.dp,
                color = if (isBeatFlash && isActive) accentColor.copy(alpha = 0.7f) else LedgeColors.Border,
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val count = bars.size.coerceAtLeast(1)
            val padX = 20.dp.toPx()
            val padY = 18.dp.toPx()
            val usableW = size.width - padX * 2
            val usableH = size.height - padY * 2
            val gap = 6.dp.toPx()
            val barW = ((usableW - gap * (count - 1)) / count).coerceAtLeast(4f)

            for (i in 0 until count) {
                val raw = if (isActive) bars[i].coerceIn(0.06f, 1f) else 0.07f
                val h = usableH * raw
                val x = padX + i * (barW + gap)
                val y = padY + (usableH - h)

                val barBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isActive) 0.9f else 0.25f),
                        accentColor.copy(alpha = if (isActive) 0.95f else 0.22f),
                        Color(0xFF8B5CF6).copy(alpha = if (isActive) 0.75f else 0.15f)
                    ),
                    startY = y,
                    endY = padY + usableH
                )

                drawRoundRect(
                    brush = barBrush,
                    topLeft = Offset(x, y),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }
    }
}
