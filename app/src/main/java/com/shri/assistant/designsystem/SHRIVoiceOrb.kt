package com.shri.assistant.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Circular assistant state indicator. Only pulses while the assistant is active. */
@Composable
fun SHRIVoiceOrb(
    state: AssistantState,
    modifier: Modifier = Modifier,
    size: Dp = 200.dp,
) {
    val pulse = if (state.active) {
        rememberInfiniteTransition(label = "orb").animateFloat(
            initialValue = 1f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "pulse",
        ).value
    } else 1f

    val inner = if (state == AssistantState.Failed) ShriColors.Coral else ShriColors.Pink
    val outer = if (state == AssistantState.Failed) ShriColors.Coral else ShriColors.Orange

    Box(
        modifier
            .size(size)
            .scale(pulse)
            .semantics { contentDescription = "SHRI is ${state.label.lowercase()}" },
    ) {
        Canvas(Modifier.size(size)) {
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val r = this.size.minDimension / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(outer.copy(alpha = 0.35f), Color.Transparent),
                    center = c,
                    radius = r,
                ),
                radius = r,
                center = c,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(ShriColors.Gold.copy(alpha = 0.9f), inner, outer.copy(alpha = 0.85f)),
                    center = Offset(c.x - r * 0.15f, c.y - r * 0.2f),
                    radius = r * 0.7f,
                ),
                radius = r * 0.55f,
                center = c,
            )
        }
    }
}
