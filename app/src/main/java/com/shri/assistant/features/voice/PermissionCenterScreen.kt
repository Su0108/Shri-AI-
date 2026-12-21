package com.shri.assistant.features.voice

import android.Manifest
import android.content.Intent
import android.provider.Settings
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.shri.assistant.control.PhoneControlService
import com.shri.assistant.data.ShriPrefs
import com.shri.assistant.designsystem.PermissionCard
import com.shri.assistant.designsystem.SectionTitle
import com.shri.assistant.designsystem.ShriCard
import com.shri.assistant.designsystem.ShriColors

@Composable
fun PermissionCenterScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var micGranted by remember { mutableStateOf(hasMicPermission(ctx)) }
    var actionsEnabled by remember { mutableStateOf(ShriPrefs.actionsEnabled(ctx)) }
    var phoneControl by remember { mutableStateOf(ShriPrefs.phoneControlEnabled(ctx)) }
    var a11yOn by remember { mutableStateOf(PhoneControlService.isEnabled(ctx)) }
    val alarmGranted = ContextCompat.checkSelfPermission(
        ctx, "com.android.alarm.permission.SET_ALARM",
    ) == PackageManager.PERMISSION_GRANTED

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { micGranted = it }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                micGranted = hasMicPermission(ctx)
                a11yOn = PhoneControlService.isEnabled(ctx)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        Modifier.fillMaxSize().background(ShriColors.Background)
            .statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text("Back", color = ShriColors.TextSecondary) }
        Text("Permission center", style = MaterialTheme.typography.headlineMedium)

        ShriCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Let SHRI perform tasks", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (actionsEnabled) "On. SHRI opens apps, sets timers and alarms, opens settings pages and controls music."
                        else "Paused. SHRI still listens when you tap, but won't do anything.",
                        style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Switch(
                    checked = actionsEnabled,
                    onCheckedChange = {
                        actionsEnabled = it
                        ShriPrefs.setActionsEnabled(ctx, it)
                    },
                )
            }
        }

        SectionTitle("Permissions SHRI uses")
        PermissionCard(
            title = "Microphone",
            description = "Needed to hear your commands. SHRI listens only after you tap, and stops when you leave the app.",
            granted = micGranted,
            actionLabel = if (micGranted) "Manage in Android settings" else "Allow microphone",
            onAction = { if (micGranted) openAppSettings(ctx) else launcher.launch(Manifest.permission.RECORD_AUDIO) },
        )
        PermissionCard(
            title = "Timers and alarms",
            description = "Lets SHRI ask your clock app to set timers and alarms. Android grants this when the app is installed.",
            granted = alarmGranted,
            actionLabel = "Manage in Android settings",
            onAction = { openAppSettings(ctx) },
        )

        SectionTitle("Phone control (accessibility)")
        ShriCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Let SHRI control the screen", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "SHRI can tap, type and scroll in other apps to do what you ask. It never works in banking or payment apps, never types passwords or PINs, shows a Stop button the whole time, and asks you to tap Allow before risky steps like send, pay, delete or call. It works only while the phone is unlocked and needs AI turned on with a key. Off by default.",
                        style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Switch(
                    checked = phoneControl,
                    onCheckedChange = {
                        phoneControl = it
                        ShriPrefs.setPhoneControl(ctx, it)
                    },
                )
            }
            Text(
                if (a11yOn) "Android accessibility access: On" else "Android accessibility access: Off",
                style = MaterialTheme.typography.labelLarge,
                color = if (a11yOn) ShriColors.Gold else ShriColors.TextSecondary,
                modifier = Modifier.padding(top = 12.dp),
            )
            OutlinedButton(
                onClick = {
                    ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                },
                modifier = Modifier.padding(top = 8.dp),
            ) { Text("Open accessibility settings") }
            Text(
                "Android 13 and later blocks accessibility for apps installed from a file until you allow it: open SHRI's app info, tap the three dots at the top, choose Allow restricted settings, then enable SHRI in accessibility.",
                style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
                modifier = Modifier.padding(top = 8.dp),
            )
            OutlinedButton(
                onClick = { openAppSettings(ctx) },
                modifier = Modifier.padding(top = 8.dp),
            ) { Text("Open SHRI app info") }
        }

        SectionTitle("Not used")
        ShriCard {
            Text(
                "SHRI does not use notification access, contacts, camera, files or location. " +
                    "If a later version needs one, it will explain why first and ask you.",
                style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
            )
        }
    }
}
