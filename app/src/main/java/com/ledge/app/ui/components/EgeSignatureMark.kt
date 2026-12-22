package com.ledge.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ledge.app.ui.theme.LedgeColors

/**
 * Minimal handwritten cursive designer signature ("by ege")
 * rendered with smooth cubic Bezier strokes next to the LEDGE wordmark.
 */
@Composable
fun EgeSignatureMark(
    accentColor: Color,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(14.dp)
                .background(LedgeColors.Border.copy(alpha = 0.85f))
        )

        Text(
            text = "by",
            color = LedgeColors.TextSecondary.copy(alpha = 0.78f),
            fontSize = 10.sp,
            fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.Light,
            letterSpacing = 0.6.sp,
            modifier = Modifier.padding(top = 2.dp)
        )

        Canvas(
            modifier = Modifier
                .width(50.dp)
                .height(22.dp)
        ) {
            val sx = size.width / 120f
            val sy = size.height / 52f

            fun x(v: Float) = v * sx
            fun y(v: Float) = v * sy

            val inkBrush = Brush.linearGradient(
                colors = listOf(
                    LedgeColors.TextPrimary.copy(alpha = 0.92f),
                    accentColor.copy(alpha = 0.9f)
                ),
                start = Offset(0f, y(10f)),
                end = Offset(x(112f), y(38f))
            )

            val sigPath = buildEgeSignaturePath(size.width, size.height)
            drawPath(
                path = sigPath,
                brush = inkBrush,
                style = Stroke(
                    width = 1.65.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            val flourishPath = buildEgeFlourishPath(size.width, size.height)
            drawPath(
                path = flourishPath,
                color = accentColor.copy(alpha = 0.65f),
                style = Stroke(
                    width = 1.05.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

internal fun buildEgeSignaturePath(width: Float, height: Float): Path {
    val sx = width / 120f
    val sy = height / 52f
    fun x(v: Float) = v * sx
    fun y(v: Float) = v * sy

    return Path().apply {
        // First "e"
        moveTo(x(6f), y(28f))
        cubicTo(x(17f), y(24f), x(27f), y(16f), x(24f), y(10f))
        cubicTo(x(21f), y(5f), x(11f), y(10f), x(11f), y(21f))
        cubicTo(x(11f), y(30f), x(21f), y(32f), x(31f), y(23f))

        // Connecting into "g" oval bowl
        cubicTo(x(37f), y(17f), x(46f), y(10f), x(52f), y(15f))
        cubicTo(x(46f), y(10f), x(36f), y(14f), x(35f), y(23f))
        cubicTo(x(34f), y(31f), x(45f), y(32f), x(53f), y(16f))

        // Slanted descender loop of "g"
        cubicTo(x(51f), y(27f), x(48f), y(40f), x(42f), y(45f))
        cubicTo(x(36f), y(50f), x(30f), y(44f), x(36f), y(36f))
        cubicTo(x(42f), y(29f), x(54f), y(27f), x(63f), y(23f))

        // Final "e" + confident exit flick
        cubicTo(x(73f), y(19f), x(79f), y(13f), x(75f), y(9f))
        cubicTo(x(70f), y(5f), x(62f), y(11f), x(62f), y(21f))
        cubicTo(x(62f), y(30f), x(74f), y(31f), x(87f), y(25f))
        cubicTo(x(96f), y(21f), x(103f), y(18f), x(110f), y(17f))
    }
}

internal fun buildEgeFlourishPath(width: Float, height: Float): Path {
    val sx = width / 120f
    val sy = height / 52f
    fun x(v: Float) = v * sx
    fun y(v: Float) = v * sy

    return Path().apply {
        moveTo(x(16f), y(40f))
        cubicTo(x(44f), y(36f), x(76f), y(34f), x(105f), y(30f))
    }
}
