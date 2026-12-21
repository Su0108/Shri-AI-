package com.shri.assistant.tts

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

data class TtsSettings(
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val voiceName: String? = null,
)

/** Banglish is spoken Bengali too, so only "English" uses an English voice. */
fun speechLocale(language: String): Locale = when (language) {
    "English" -> Locale.US
    else -> Locale.forLanguageTag("bn-BD")
}

/** Thin wrapper over Android TextToSpeech. Callbacks always run on the main thread. */
class TtsSpeaker(context: Context, private val onReady: (() -> Unit)? = null) {
    private val main = Handler(Looper.getMainLooper())
    private var ready = false
    private var engine: TextToSpeech? = null

    init {
        engine = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) main.post { onReady?.invoke() }
        }
    }

    /** Names of installed voices for the locale's language. Empty until the engine is ready. */
    fun voiceNames(locale: Locale): List<String> {
        val tts = engine
        if (tts == null || !ready) return emptyList()
        return try {
            tts.voices?.filter { it.locale.language == locale.language }?.map { it.name }?.sorted()
                ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun speak(
        text: String,
        locale: Locale,
        settings: TtsSettings,
        onStart: () -> Unit,
        onDone: () -> Unit,
        onUnavailable: (String) -> Unit,
    ) {
        val tts = engine
        if (tts == null || !ready) {
            onUnavailable("SHRI's voice engine isn't ready on this phone.")
            return
        }
        val candidates = if (locale.language == "bn") {
            listOf(Locale.forLanguageTag("bn-BD"), Locale.forLanguageTag("bn-IN"), Locale.forLanguageTag("bn"))
        } else {
            listOf(locale)
        }
        var chosen: Locale? = null
        for (c in candidates) {
            val r = tts.setLanguage(c)
            if (r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED) {
                chosen = c
                break
            }
        }
        if (chosen == null) {
            onUnavailable(
                if (locale.language == "bn") {
                    "এই ফোনের টেক্সট-টু-স্পিচে বাংলা ভয়েস নেই। Settings, Text-to-speech output, Google, ভয়েস ডেটা ইনস্টল করুন, তারপর বাংলা নির্বাচন করুন। (No Bengali voice installed on this phone.)"
                } else {
                    "This phone has no ${locale.displayLanguage} voice installed. Add one in Android settings under text-to-speech."
                },
            )
            return
        }
        settings.voiceName?.let { name ->
            tts.voices?.firstOrNull { it.name == name && it.locale.language == locale.language }
                ?.let { tts.voice = it }
        }
        tts.setSpeechRate(settings.speed)
        tts.setPitch(settings.pitch)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                main.post { onStart() }
            }

            override fun onDone(utteranceId: String?) {
                main.post { onDone() }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                main.post { onUnavailable("SHRI couldn't speak the reply.") }
            }
        })
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "shri-reply")
    }

    fun stop() {
        engine?.stop()
    }

    fun shutdown() {
        engine?.stop()
        engine?.shutdown()
        engine = null
    }
}
