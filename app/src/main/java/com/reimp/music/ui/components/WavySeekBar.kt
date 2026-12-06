package com.reimp.music.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * PixelPlayer-inspired thick expressive wavy seekbar:
 * bold animated sine wave on elapsed progress, clean circular thumb, flat translucent remainder.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WavySeekBar(
    progress: Float,
    isPlaying: Boolean,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f),
) {
    val clamped = progress.coerceIn(0f, 1f)

    val waveAmplitude by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "waveAmp",
    )

    val phase by rememberInfiniteTransition(label = "wavePhase").animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
        ),
        label = "phase",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width).coerceIn(0f, 1f)
                    onSeekFraction(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width).coerceIn(0f, 1f)
                    onSeekFraction(frac)
                }
            },
    ) {
        val midY = size.height / 2f
        val thumbRadius = 7.dp.toPx()
        val usableWidth = (size.width - thumbRadius * 2f).coerceAtLeast(1f)
        val activeEndX = thumbRadius + usableWidth * clamped
        val strokePx = 4.5.dp.toPx()

        // Remaining flat track
        if (activeEndX < size.width - thumbRadius) {
            drawLine(
                color = trackColor,
                start = Offset(activeEndX, midY),
                end = Offset(size.width - thumbRadius, midY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }

        // Elapsed wavy path
        if (activeEndX > thumbRadius) {
            val path = Path()
            val amp = 4.6.dp.toPx() * waveAmplitude
            val wavelength = 30.dp.toPx()
            val step = 2.5f
            var x = thumbRadius
            path.moveTo(x, midY + amp * sin(((x - thumbRadius) / wavelength) * (2f * PI.toFloat()) + phase))
            while (x <= activeEndX) {
                val y = midY + amp * sin(((x - thumbRadius) / wavelength) * (2f * PI.toFloat()) + phase)
                path.lineTo(x, y)
                x += step
            }
            drawPath(
                path = path,
                color = activeColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }

        // Crisp circular thumb
        drawCircle(
            color = activeColor,
            radius = thumbRadius,
            center = Offset(activeEndX, midY),
        )
    }
}
