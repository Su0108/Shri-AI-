package com.shri.assistant.features.dashboard

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.shri.assistant.automation.TaskStatus
import com.shri.assistant.data.ShriPrefs
import com.shri.assistant.designsystem.AssistantState
import com.shri.assistant.designsystem.AssistantStatus
import com.shri.assistant.designsystem.AudioWaveform
import com.shri.assistant.designsystem.SHRIVoiceOrb
import com.shri.assistant.designsystem.SectionTitle
import com.shri.assistant.designsystem.ShriCard
import com.shri.assistant.designsystem.ShriColors
import com.shri.assistant.designsystem.TaskCard
import com.shri.assistant.designsystem.TranscriptBubble
import com.shri.assistant.features.voice.hasMicPermission
import com.shri.assistant.speech.VoiceController

@Composable
fun DashboardScreen(
    onOpenVoiceSettings: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenAiSettings: () -> Unit,
) {
    val ctx = LocalContext.current
    val controller = remember { VoiceController(ctx.applicationContext) }
    val language = remember { ShriPrefs.language(ctx) }
    var micGranted by remember { mutableStateOf(hasMicPermission(ctx)) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micGranted = granted
        if (granted) controller.startListening(language)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) micGranted = hasMicPermission(ctx)
            if (event == Lifecycle.Event.ON_STOP) controller.onAppBackground()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.release()
        }
    }

    val state = controller.state
    val listening = state == AssistantState.Listening
    val busy = state == AssistantState.Thinking || state == AssistantState.Executing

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

        Text(
            if (language == "English") "Language: English (change it in Voice settings)"
            else "ভাষা: বাংলা (Voice settings থেকে বদলানো যায়)",
            style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
        )

        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            SHRIVoiceOrb(state)
        }

        if (listening || state == AssistantState.Speaking) {
            AudioWaveform(
                Modifier.fillMaxWidth(),
                animated = true,
                level = if (listening) controller.level else 0.6f,
            )
        }

        controller.message?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = if (state == AssistantState.Failed) ShriColors.Coral else ShriColors.TextSecondary,
            )
        }

        when {
            listening -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { controller.stopListening() },
                    modifier = Modifier.weight(1f).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ShriColors.Pink),
                ) { Text("Stop") }
                OutlinedButton(
                    onClick = { controller.cancel() },
                    modifier = Modifier.weight(1f).height(52.dp),
                ) { Text("Cancel") }
            }
            state == AssistantState.Speaking -> OutlinedButton(
                onClick = { controller.stopSpeaking() },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Stop speaking") }
            else -> Button(
                onClick = {
                    if (micGranted) controller.startListening(language)
                    else launcher.launch(Manifest.permission.RECORD_AUDIO)
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ShriColors.Pink),
            ) {
                Text(
                    when (state) {
                        AssistantState.Thinking -> "Thinking..."
                        AssistantState.Executing -> "Working..."
                        else -> "Tap to talk"
                    },
                )
            }
        }

        TranscriptBubble(text = controller.partialText ?: controller.transcript)

        controller.reply?.let {
            ShriCard {
                Text("SHRI", style = MaterialTheme.typography.labelLarge, color = ShriColors.TextSecondary)
                Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 6.dp))
            }
        }

        ShriCard {
            Text("What you can say", style = MaterialTheme.typography.titleMedium)
            Text(
                "Chat with SHRI like a friend and ask her anything (turn on AI in AI settings). Commands work too: Open YouTube. Set a 5 minute timer. Set an alarm for 7:30 am. Open wifi settings. Pause the music. " +
                    "Bengali works too, for example: ইউটিউব খোলো, ৫ মিনিটের টাইমার দাও। To make SHRI read another app's screen (needs Phone control), say: ৫ সেকেন্ড পরে স্ক্রিনে কী আছে বলো, then open that app. The screen text is sent to the AI to explain it.",
                style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                "If cloud AI is on (AI settings), what you say is sent as text to the AI only when SHRI can't place the command itself. It is off by default.",
                style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                "SHRI doesn't check who is speaking yet. Risky steps always need your tap on Allow, and banking and payment apps are off limits.",
                style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                "Your phone's speech service may send your voice to Google to turn it into text.",
                style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onOpenPermissions, modifier = Modifier.weight(1f)) { Text("Permissions") }
            OutlinedButton(onClick = onOpenVoiceSettings, modifier = Modifier.weight(1f)) { Text("Voice settings") }
        }
        OutlinedButton(onClick = onOpenAiSettings, modifier = Modifier.fillMaxWidth()) { Text("AI settings") }

        SectionTitle("Task history")
        if (controller.history.isNotEmpty()) {
            Text(
                "Saved only on this phone (last 50).",
                style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
            )
            OutlinedButton(onClick = { controller.clearHistory() }) { Text("Clear history") }
        }
        if (controller.history.isEmpty()) {
            ShriCard {
                Text(
                    "No tasks yet. Each command and its real result is listed here.",
                    style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                controller.history.forEach { r ->
                    TaskCard(
                        title = r.label,
                        risk = r.risk.label,
                        status = r.status.label,
                        time = r.time,
                        heard = r.text,
                        result = r.result,
                        isError = r.status == TaskStatus.Failed || r.status == TaskStatus.Cancelled,
                    )
                }
            }
        }
    }
}
