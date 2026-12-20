package com.shri.assistant.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Dark translucent card with a subtle border. */
@Composable
fun ShriCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ShriColors.Surface.copy(alpha = 0.85f),
        contentColor = ShriColors.TextPrimary,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, ShriColors.Border),
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun AssistantStatus(state: AssistantState, modifier: Modifier = Modifier) {
    val dot = when (state) {
        AssistantState.Failed -> ShriColors.Coral
        AssistantState.Completed -> ShriColors.Gold
        AssistantState.Idle -> ShriColors.TextSecondary
        else -> ShriColors.Pink
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.size(8.dp).background(dot, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(state.label, style = MaterialTheme.typography.labelLarge, color = ShriColors.TextSecondary)
    }
}

@Composable
fun PermissionCard(
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ShriCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                if (granted) "Allowed" else "Not allowed",
                style = MaterialTheme.typography.labelLarge,
                color = if (granted) ShriColors.Gold else ShriColors.TextSecondary,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(description, style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onAction, border = BorderStroke(1.dp, ShriColors.Pink)) {
            Text(actionLabel, color = ShriColors.Pink)
        }
    }
}

/** Placeholder for recognized speech; Phase 2 fills it with real transcripts. */
@Composable
fun TranscriptBubble(text: String?, modifier: Modifier = Modifier) {
    ShriCard(modifier) {
        Text("Transcript", style = MaterialTheme.typography.labelLarge, color = ShriColors.TextSecondary)
        Spacer(Modifier.height(6.dp))
        Text(
            text ?: "What you say will appear here.",
            style = MaterialTheme.typography.bodyLarge,
            color = if (text == null) ShriColors.TextSecondary else Color.White,
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = modifier.padding(top = 8.dp, bottom = 4.dp))
}

val ScreenPadding = Arrangement.spacedBy(16.dp)

@Composable
fun CommandHistoryItem(text: String, outcome: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
        Text(outcome, style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary)
    }
}

@Composable
fun TaskCard(
    title: String,
    risk: String,
    status: String,
    time: String,
    heard: String,
    result: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    ShriCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                status,
                style = MaterialTheme.typography.labelLarge,
                color = if (isError) ShriColors.Coral else ShriColors.Gold,
            )
        }
        Text("$risk, $time", style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary)
        Text("You said: $heard", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
        if (result.isNotBlank()) {
            Text(result, style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
