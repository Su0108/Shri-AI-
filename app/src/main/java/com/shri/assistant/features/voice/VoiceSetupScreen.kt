package com.shri.assistant.features.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.shri.assistant.data.ShriPrefs
import com.shri.assistant.designsystem.PermissionCard
import com.shri.assistant.designsystem.SectionTitle
import com.shri.assistant.designsystem.ShriCard
import com.shri.assistant.designsystem.ShriColors

fun hasMicPermission(ctx: Context) =
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

fun openAppSettings(ctx: Context) {
    ctx.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

@Composable
fun VoiceSetupScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    var consent by remember { mutableStateOf(ShriPrefs.enrollmentConsent(ctx)) }
    var language by remember { mutableStateOf(ShriPrefs.language(ctx)) }
    var micGranted by remember { mutableStateOf(hasMicPermission(ctx)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { micGranted = it }

    Column(
        Modifier.fillMaxSize().background(ShriColors.Background)
            .statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Set up your voice", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Choose how you talk to SHRI, allow the microphone, and agree to voice enrollment. You can change all of this later.",
            style = MaterialTheme.typography.bodyLarge, color = ShriColors.TextSecondary,
        )

        SectionTitle("Language")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Bengali", "English", "Banglish").forEach { option ->
                FilterChip(
                    selected = language == option,
                    onClick = { language = option; ShriPrefs.setLanguage(ctx, option) },
                    label = { Text(option) },
                )
            }
        }

        SectionTitle("Microphone")
        PermissionCard(
            title = "Microphone access",
            description = "SHRI needs the microphone to hear your commands. It only listens while a visible indicator is on.",
            granted = micGranted,
            actionLabel = if (micGranted) "Manage in Android settings" else "Allow microphone",
            onAction = { if (micGranted) openAppSettings(ctx) else launcher.launch(Manifest.permission.RECORD_AUDIO) },
        )

        SectionTitle("Owner voice")
        ShriCard {
            Row(verticalAlignment = Alignment.Top) {
                Checkbox(
                    checked = consent,
                    onCheckedChange = { consent = it; ShriPrefs.setEnrollmentConsent(ctx, it) },
                    colors = CheckboxDefaults.colors(checkedColor = ShriColors.Pink),
                )
                Text(
                    "I agree that SHRI may record a few samples of my voice to recognize me. I can delete my voice profile at any time.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            listOf("Sample 1", "Sample 2", "Sample 3").forEach {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    Text(it, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text("Not recorded", color = ShriColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text(
                "Recording and voice recognition arrive in Phase 3. Your consent is saved on this phone for then.",
                style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
                modifier = Modifier.padding(top = 12.dp),
            )
        }

        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ShriColors.Pink),
        ) { Text("Continue to dashboard") }
        TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
            Text("Skip for now", color = ShriColors.TextSecondary)
        }
    }
}
