package com.shri.assistant.features.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shri.assistant.designsystem.AssistantState
import com.shri.assistant.designsystem.AssistantStatus
import com.shri.assistant.designsystem.AudioWaveform
import com.shri.assistant.designsystem.PermissionCard
import com.shri.assistant.designsystem.SHRIVoiceOrb
import com.shri.assistant.designsystem.SectionTitle
import com.shri.assistant.designsystem.ShriCard
import com.shri.assistant.designsystem.ShriColors
import com.shri.assistant.designsystem.TranscriptBubble
import com.shri.assistant.features.voice.hasMicPermission
import com.shri.assistant.features.voice.openAppSettings

@Composable
fun DashboardScreen(onOpenVoiceSetup: () -> Unit) {
    val ctx = LocalContext.current
    var state by remember { mutableStateOf(AssistantState.Idle) }

    Column(
        Modifier.fillMaxSize().background(ShriColors.Background)
            .statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("SHRI", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            AssistantStatus(state)
        }

        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            SHRIVoiceOrb(state)
        }
        if (state == AssistantState.Listening || state == AssistantState.Speaking) {
            AudioWaveform(Modifier.fillMaxWidth(), animated = true)
        }

        OutlinedButton(
            onClick = {
                val all = AssistantState.values()
                state = all[(state.ordinal + 1) % all.size]
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Preview next state") }
        Text(
            "This only previews how SHRI will look. Voice commands arrive in Phase 2.",
            style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
        )

        TranscriptBubble(text = null)

        SectionTitle("Quick actions")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Open app", "Set timer", "Media").forEach {
                FilledTonalButton(onClick = {}, enabled = false) { Text(it) }
            }
        }
        Text("Quick actions unlock in Phase 4.", style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary)

        val micGranted = hasMicPermission(ctx)
        PermissionCard(
            title = "Microphone",
            description = if (micGranted) "SHRI can hear you once voice commands are added."
            else "Allow the microphone to prepare SHRI for voice commands.",
            granted = micGranted,
            actionLabel = if (micGranted) "Manage in Android settings" else "Open voice setup",
            onAction = { if (micGranted) openAppSettings(ctx) else onOpenVoiceSetup() },
        )

        SectionTitle("Recent commands")
        ShriCard {
            Text(
                "No commands yet. Finished tasks and their results will be listed here.",
                style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
            )
        }
    }
}
