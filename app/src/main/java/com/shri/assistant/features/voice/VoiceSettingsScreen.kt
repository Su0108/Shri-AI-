package com.shri.assistant.features.voice

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shri.assistant.ai.AiProviders
import com.shri.assistant.data.SecretStore
import com.shri.assistant.data.ShriPrefs
import com.shri.assistant.designsystem.SectionTitle
import com.shri.assistant.designsystem.ShriCard
import com.shri.assistant.designsystem.ShriColors
import com.shri.assistant.tts.TtsSettings
import com.shri.assistant.tts.VoiceOut
import com.shri.assistant.tts.speechLocale

@Composable
fun VoiceSettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var language by remember { mutableStateOf(ShriPrefs.language(ctx)) }
    var speed by remember { mutableFloatStateOf(ShriPrefs.ttsSpeed(ctx)) }
    var pitch by remember { mutableFloatStateOf(ShriPrefs.ttsPitch(ctx)) }
    var voice by remember { mutableStateOf(ShriPrefs.ttsVoice(ctx)) }
    var engineReady by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var natural by remember { mutableStateOf(ShriPrefs.naturalVoiceEnabled(ctx)) }
    var naturalName by remember { mutableStateOf(ShriPrefs.naturalVoiceName(ctx)) }
    var naturalModel by remember { mutableStateOf(ShriPrefs.naturalVoiceModel(ctx)) }
    val hasGeminiKey = remember(natural) { SecretStore.load(ctx, AiProviders.GEMINI) != null }

    val speaker = remember { VoiceOut(ctx.applicationContext) { engineReady = true } }
    DisposableEffect(Unit) { onDispose { speaker.shutdown() } }

    val locale = speechLocale(language)
    val voices = remember(engineReady, language) {
        if (engineReady) speaker.voiceNames(locale) else emptyList()
    }

    Column(
        Modifier.fillMaxSize().background(ShriColors.Background)
            .statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text("Back", color = ShriColors.TextSecondary) }
        Text("Voice settings", style = MaterialTheme.typography.headlineMedium)

        SectionTitle("Language")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Bengali", "English", "Banglish").forEach { option ->
                FilterChip(
                    selected = language == option,
                    onClick = {
                        language = option
                        ShriPrefs.setLanguage(ctx, option)
                        voice = null
                        ShriPrefs.setTtsVoice(ctx, null)
                    },
                    label = { Text(option) },
                )
            }
        }

        SectionTitle("Human-like voice (Gemini)")
        ShriCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Use natural voice", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "SHRI's spoken replies are made by Gemini, which sounds far more natural than the phone's built-in voice. The text of SHRI's reply (not your audio) is sent to Google. It uses the Gemini key from AI settings. If it fails, SHRI uses the phone's voice. Off by default.",
                        style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Switch(
                    checked = natural,
                    onCheckedChange = {
                        natural = it
                        ShriPrefs.setNaturalVoice(ctx, it)
                    },
                )
            }
            if (natural && !hasGeminiKey) {
                Text(
                    "Save a Gemini key in AI settings first, or SHRI will use the phone's voice.",
                    style = MaterialTheme.typography.bodyMedium, color = ShriColors.Coral,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Text("Voice", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
            NATURAL_VOICES.forEach { (name, mood) ->
                VoiceOption("$name, $mood", naturalName == name) {
                    naturalName = name
                    ShriPrefs.setNaturalVoiceName(ctx, name)
                }
            }
            OutlinedTextField(
                value = naturalModel,
                onValueChange = {
                    naturalModel = it
                    ShriPrefs.setNaturalVoiceModel(ctx, it.trim())
                },
                label = { Text("Voice model") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
            Text(
                "These voices are from Gemini's list, described by the mood Google gives them. Listen with Test voice and pick the one you like. Speed changes the natural voice only slightly and pitch doesn't apply to it. Free-tier use may send text to Google for product improvement.",
                style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        SectionTitle("SHRI's voice")
        ShriCard {
            Text("Speed ${"%.1f".format(speed)}x", style = MaterialTheme.typography.bodyLarge)
            Slider(
                value = speed,
                onValueChange = { speed = it },
                onValueChangeFinished = { ShriPrefs.setTtsSpeed(ctx, speed) },
                valueRange = 0.5f..1.5f,
            )
            Text("Pitch ${"%.1f".format(pitch)}", style = MaterialTheme.typography.bodyLarge)
            Slider(
                value = pitch,
                onValueChange = { pitch = it },
                onValueChangeFinished = { ShriPrefs.setTtsPitch(ctx, pitch) },
                valueRange = 0.7f..1.4f,
            )
        }

        ShriCard {
            Text("Voice", style = MaterialTheme.typography.titleMedium)
            VoiceOption("Phone default", voice == null) {
                voice = null
                ShriPrefs.setTtsVoice(ctx, null)
            }
            voices.take(12).forEach { name ->
                VoiceOption(name, voice == name) {
                    voice = name
                    ShriPrefs.setTtsVoice(ctx, name)
                }
            }
            if (engineReady && voices.isEmpty()) {
                Text(
                    "No ${locale.displayLanguage} voice was found on this phone. Add one in Android's text-to-speech settings.",
                    style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
                    modifier = Modifier.padding(top = 8.dp),
                )
                OutlinedButton(
                    onClick = {
                        val tts = Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        try {
                            ctx.startActivity(tts)
                        } catch (e: Exception) {
                            ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    },
                    modifier = Modifier.padding(top = 8.dp),
                ) { Text("Open Android settings") }
            }
            Text(
                "Voices are listed by the phone's engine, so names may be technical. Tap one and press Test voice to hear it.",
                style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = ShriColors.Coral) }

        Button(
            onClick = {
                note = null
                val sample = if (language == "Bengali") "আমি শ্রী, আপনার ব্যক্তিগত সহকারী।"
                else "I'm SHRI, your personal assistant."
                speaker.speak(
                    text = sample,
                    language = language,
                    settings = TtsSettings(speed, pitch, voice),
                    onStart = {},
                    onDone = {},
                    onUnavailable = { note = it },
                    onNote = { note = it },
                )
            },
            enabled = engineReady,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = ShriColors.Pink),
        ) { Text(if (engineReady) "Test voice" else "Preparing voice engine...") }

        OutlinedButton(
            onClick = {
                speed = 1.0f
                pitch = 1.0f
                voice = null
                ShriPrefs.setTtsSpeed(ctx, 1.0f)
                ShriPrefs.setTtsPitch(ctx, 1.0f)
                ShriPrefs.setTtsVoice(ctx, null)
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Reset to defaults") }

        SectionTitle("Owner voice")
        ShriCard {
            Text(
                "Recognizing your voice comes next. Until then SHRI doesn't check who is speaking.",
                style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun VoiceOption(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onSelect).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
    }
}

private val NATURAL_VOICES = listOf(
    "Sulafat" to "warm",
    "Zephyr" to "bright",
    "Vindemiatrix" to "gentle",
    "Leda" to "youthful",
    "Despina" to "smooth",
    "Kore" to "firm",
    "Erinome" to "clear",
    "Callirrhoe" to "easy-going",
)
