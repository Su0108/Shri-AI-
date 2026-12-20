package com.shri.assistant.tts

import android.content.Context
import com.shri.assistant.ai.AiProviders
import com.shri.assistant.data.SecretStore
import com.shri.assistant.data.ShriPrefs
import java.util.Locale

/**
 * SHRI's output voice. Uses the human-like Gemini voice when the owner turned it on and a Gemini
 * key is saved; otherwise, or if Gemini fails, the phone's own text-to-speech.
 */
class VoiceOut(private val context: Context, onReady: (() -> Unit)? = null) {
    private val phone = TtsSpeaker(context, onReady)
    private val gemini = GeminiSpeaker()

    fun voiceNames(locale: Locale): List<String> = phone.voiceNames(locale)

    fun speak(
        text: String,
        language: String,
        settings: TtsSettings,
        onStart: () -> Unit,
        onDone: () -> Unit,
        onUnavailable: (String) -> Unit,
        onNote: (String) -> Unit,
    ) {
        val locale = speechLocale(language)
        val key = if (ShriPrefs.naturalVoiceEnabled(context)) SecretStore.load(context, AiProviders.GEMINI) else null
        if (key == null) {
            phone.speak(text, locale, settings, onStart, onDone, onUnavailable)
            return
        }
        gemini.speak(
            text = text,
            apiKey = key,
            model = ShriPrefs.naturalVoiceModel(context),
            voice = ShriPrefs.naturalVoiceName(context),
            speed = settings.speed,
            onStart = onStart,
            onDone = onDone,
            onFailure = { reason ->
                onNote("Natural voice unavailable: $reason Using the phone's voice instead.")
                phone.speak(text, locale, settings, onStart, onDone, onUnavailable)
            },
        )
    }

    fun stop() {
        gemini.stop()
        phone.stop()
    }

    fun shutdown() {
        gemini.shutdown()
        phone.shutdown()
    }
}
