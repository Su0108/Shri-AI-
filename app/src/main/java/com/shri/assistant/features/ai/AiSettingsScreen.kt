package com.shri.assistant.features.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.shri.assistant.ai.AiProviders
import com.shri.assistant.ai.describeAiError
import com.shri.assistant.data.SecretStore
import com.shri.assistant.data.ShriPrefs
import com.shri.assistant.designsystem.SectionTitle
import com.shri.assistant.designsystem.ShriCard
import com.shri.assistant.designsystem.ShriColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun AiSettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(ShriPrefs.aiEnabled(ctx)) }
    var provider by remember { mutableStateOf(ShriPrefs.aiProvider(ctx)) }
    var model by remember(provider) { mutableStateOf(ShriPrefs.aiModel(ctx, provider)) }
    var style by remember { mutableStateOf(ShriPrefs.aiStyle(ctx)) }
    var keyInput by remember(provider) { mutableStateOf("") }
    var keySaved by remember(provider) { mutableStateOf(SecretStore.load(ctx, provider) != null) }
    var status by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(ShriColors.Background)
            .statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text("Back", color = ShriColors.TextSecondary) }
        Text("AI settings", style = MaterialTheme.typography.headlineMedium)

        ShriCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Use cloud AI", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "SHRI understands clear commands on the phone. When it can't, the text of what you said (not your audio) is sent to the AI provider to work out what you mean and to answer questions. Off by default.",
                        style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        ShriPrefs.setAiEnabled(ctx, it)
                    },
                )
            }
        }

        SectionTitle("Provider")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AiProviders.ALL.forEach { option ->
                FilterChip(
                    selected = provider == option,
                    onClick = {
                        provider = option
                        ShriPrefs.setAiProvider(ctx, option)
                        status = null
                    },
                    label = { Text(option) },
                )
            }
        }
        ShriCard {
            Text(
                if (provider == AiProviders.GEMINI) {
                    "Get a key from Google AI Studio. A free tier exists with limits per model. On the free tier Google may use what you send to improve its products, so don't speak private details to the AI. The paid tier doesn't use it that way."
                } else {
                    "Get a key from the Anthropic console. It is paid, so set a spending limit."
                },
                style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
            )
            OutlinedTextField(
                value = model,
                onValueChange = {
                    model = it
                    ShriPrefs.setAiModel(ctx, provider, it.trim())
                },
                label = { Text("Model") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
            Text(
                "Model names change over time. If the test fails with a model error, copy a current name from the provider's website. A model that runs on the phone is not available yet.",
                style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        SectionTitle("Response style")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Brief", "Friendly").forEach { option ->
                FilterChip(
                    selected = style == option,
                    onClick = {
                        style = option
                        ShriPrefs.setAiStyle(ctx, option)
                    },
                    label = { Text(option) },
                )
            }
        }

        SectionTitle("$provider API key")
        ShriCard {
            Text(
                if (keySaved) "A key is saved, encrypted on this phone." else "No key saved yet.",
                style = MaterialTheme.typography.bodyLarge,
            )
            OutlinedTextField(
                value = keyInput,
                onValueChange = { keyInput = it },
                label = { Text("Paste API key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp)) {
                Button(
                    onClick = {
                        val k = keyInput.trim()
                        if (k.length < 20) {
                            status = "That doesn't look like a full API key."
                        } else {
                            SecretStore.save(ctx, k, provider)
                            keyInput = ""
                            keySaved = true
                            status = "Key saved."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ShriColors.Pink),
                ) { Text("Save key") }
                OutlinedButton(
                    onClick = {
                        SecretStore.clear(ctx, provider)
                        keySaved = false
                        status = "Key removed."
                    },
                    enabled = keySaved,
                ) { Text("Remove key") }
            }
            Text(
                "Don't share the key. SHRI never shows it again and never writes it to logs.",
                style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
                modifier = Modifier.padding(top = 12.dp),
            )
        }

        Button(
            onClick = {
                val key = SecretStore.load(ctx, provider)
                if (key == null) {
                    status = "Save an API key first."
                } else {
                    testing = true
                    status = "Testing..."
                    val chosen = provider
                    val chosenModel = model.trim()
                    scope.launch {
                        status = try {
                            val r = AiProviders.build(chosen, key, chosenModel)
                                .complete("Reply with the single word OK.", "ping")
                            "Connected. The AI answered: ${r.trim().take(40)}"
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            "Test failed: ${describeAiError(e)}"
                        }
                        testing = false
                    }
                }
            },
            enabled = !testing,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = ShriColors.Pink),
        ) { Text("Test connection") }

        status?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary)
        }

        SectionTitle("What the AI can and can't do")
        ShriCard {
            Text(
                "The AI can only pick from SHRI's fixed list of tasks (open apps, timers, alarms, settings pages, music) or just answer. " +
                    "SHRI checks everything it returns before acting. It can't send messages, call, pay or delete.",
                style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
            )
        }
    }
}
