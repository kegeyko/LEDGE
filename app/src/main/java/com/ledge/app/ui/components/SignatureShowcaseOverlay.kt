package com.ledge.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ledge.app.ui.theme.LedgeColors
import kotlinx.coroutines.delay

/**
 * Fullscreen animated signature splash triggered when tapping "by ege" in the header.
 * Draws the calligraphic "ege" signature stroke-by-stroke with a glowing pen-tip spark.
 */
@Composable
fun SignatureShowcaseOverlay(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    val sigProgress = remember { Animatable(0f) }
    val flourishProgress = remember { Animatable(0f) }
    val captionAlpha = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (visible) {
            sigProgress.snapTo(0f)
            flourishProgress.snapTo(0f)
            captionAlpha.snapTo(0f)

            sigProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1250, easing = FastOutSlowInEasing)
            )
            flourishProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = LinearOutSlowInEasing)
            )
            captionAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360)
            )
            delay(1300L)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(260))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xF512182B),
                            Color(0xF807080E)
                        )
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .width(290.dp)
                        .height(130.dp)
                ) {
                    val fullSig = buildEgeSignaturePath(size.width, size.height)
                    val sigMeasure = PathMeasure().apply { setPath(fullSig, false) }
                    val drawnSig = Path()
                    val sigLen = sigMeasure.length * sigProgress.value
                    if (sigLen > 0f) {
                        sigMeasure.getSegment(0f, sigLen, drawnSig, true)
                    }

                    val inkBrush = Brush.linearGradient(
                        colors = listOf(
                            Color.White,
                            LedgeColors.DefaultAccent,
                            Color(0xFF8B5CF6)
                        ),
                        start = Offset(0f, size.height * 0.2f),
                        end = Offset(size.width, size.height * 0.8f)
                    )

                    // Soft neon aura behind stroke
                    if (sigLen > 0f) {
                        drawPath(
                            path = drawnSig,
                            color = LedgeColors.DefaultAccent.copy(alpha = 0.24f),
                            style = Stroke(
                                width = 12.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                        drawPath(
                            path = drawnSig,
                            brush = inkBrush,
                            style = Stroke(
                                width = 4.6.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    // Glowing pen-tip spark while writing
                    if (sigProgress.value in 0.01f..0.99f) {
                        val tip = sigMeasure.getPosition(sigLen)
                        if (tip != Offset.Unspecified) {
                            drawCircle(
                                color = LedgeColors.DefaultAccent.copy(alpha = 0.35f),
                                radius = 14.dp.toPx(),
                                center = tip
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 4.dp.toPx(),
                                center = tip
                            )
                        }
                    }

                    // Animated underline flourish
                    if (flourishProgress.value > 0f) {
                        val fullFl = buildEgeFlourishPath(size.width, size.height)
                        val flMeasure = PathMeasure().apply { setPath(fullFl, false) }
                        val drawnFl = Path()
                        val flLen = flMeasure.length * flourishProgress.value
                        flMeasure.getSegment(0f, flLen, drawnFl, true)

                        drawPath(
                            path = drawnFl,
                            color = LedgeColors.DefaultAccent.copy(alpha = 0.28f),
                            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawPath(
                            path = drawnFl,
                            color = LedgeColors.DefaultAccent,
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    text = "CRAFTED BY EGE  •  LEDGE",
                    color = LedgeColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 3.2.sp,
                    modifier = Modifier.alpha(captionAlpha.value)
                )
            }
        }
    }
}
