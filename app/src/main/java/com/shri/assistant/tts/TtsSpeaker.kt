package com.shri.assistant.tts

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Thin wrapper over Android TextToSpeech. Callbacks always run on the main thread. */
class TtsSpeaker(context: Context) {
    private val main = Handler(Looper.getMainLooper())
    private var ready = false
    private var engine: TextToSpeech? = null

    init {
        engine = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
        }
    }

    fun speak(
        text: String,
        locale: Locale,
        onStart: () -> Unit,
        onDone: () -> Unit,
        onUnavailable: (String) -> Unit,
    ) {
        val tts = engine
        if (tts == null || !ready) {
            onUnavailable("SHRI's voice engine isn't ready on this phone.")
            return
        }
        val result = tts.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            onUnavailable(
                "This phone has no ${locale.displayLanguage} voice installed. " +
                    "Add one in Android settings under text-to-speech.",
            )
            return
        }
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
