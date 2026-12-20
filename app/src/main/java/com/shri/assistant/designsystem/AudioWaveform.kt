package com.shri.assistant.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Waveform bars. [level] (0..1) scales the height, so while listening it follows
 * the microphone loudness reported by the speech recognizer.
 */
@Composable
fun AudioWaveform(
    modifier: Modifier = Modifier,
    bars: Int = 24,
    animated: Boolean = false,
    level: Float = 1f,
) {
    val phase = if (animated) {
        rememberInfiniteTransition(label = "wave").animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing)),
            label = "phase",
        ).value
    } else 0f

    Canvas(modifier.height(48.dp)) {
        drawBars(bars, animated, phase, level.coerceIn(0.1f, 1f))
    }
}

private fun DrawScope.drawBars(bars: Int, animated: Boolean, phase: Float, level: Float) {
    val slot = size.width / bars
    val barWidth = slot * 0.5f
    for (i in 0 until bars) {
        val amp = if (animated) (0.2f + 0.8f * abs(sin(phase + i * 0.55f))) * level
        else 0.2f + 0.1f * ((i % 5) / 4f)
        val h = size.height * amp
        drawRoundRect(
            color = lerp(ShriColors.Pink, ShriColors.Orange, i / (bars - 1).toFloat()),
            topLeft = Offset(i * slot + (slot - barWidth) / 2f, (size.height - h) / 2f),
            size = Size(barWidth, h),
            cornerRadius = CornerRadius(barWidth / 2f),
        )
    }
}
