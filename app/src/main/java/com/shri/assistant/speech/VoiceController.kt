package com.shri.assistant.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.shri.assistant.designsystem.AssistantState
import com.shri.assistant.tts.TtsSpeaker
import java.util.Locale

data class HistoryEntry(val text: String, val outcome: String)

/**
 * Phase 2: listens with Android's SpeechRecognizer, shows the transcript, and repeats it back.
 * It does not understand commands yet and does not verify who is speaking (Phase 3/4).
 */
class VoiceController(private val context: Context) {
    var state by mutableStateOf(AssistantState.Idle)
        private set
    var partialText by mutableStateOf<String?>(null)
        private set
    var transcript by mutableStateOf<String?>(null)
        private set
    var reply by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var level by mutableStateOf(0.3f)
        private set
    val history = mutableStateListOf<HistoryEntry>()

    private var recognizer: SpeechRecognizer? = null
    private val speaker = TtsSpeaker(context)
    private var language = "Banglish"
    private var cancelled = false

    private fun recognitionTag(language: String) = when (language) {
        "Bengali" -> "bn-BD"
        "English" -> "en-US"
        else -> "en-IN" // Banglish: the closest recognizer for Bengali-accented English
    }

    private fun speechLocale(language: String): Locale = when (language) {
        "Bengali" -> Locale.forLanguageTag("bn-BD")
        "English" -> Locale.US
        else -> Locale.forLanguageTag("en-IN")
    }

    fun startListening(language: String) {
        if (state == AssistantState.Listening || state == AssistantState.Thinking) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            fail("Speech recognition isn't available on this phone. Install or enable the Google app.")
            return
        }
        speaker.stop()
        cancelled = false
        this.language = language
        partialText = null
        transcript = null
        reply = null
        message = null

        val rec = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also {
            it.setRecognitionListener(listener)
            recognizer = it
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, recognitionTag(language))
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        message = "Starting the microphone..."
        rec.startListening(intent)
    }

    /** Stop recording and transcribe what was said so far. */
    fun stopListening() {
        if (state == AssistantState.Listening) {
            recognizer?.stopListening()
            state = AssistantState.Thinking
        }
    }

    /** Stop recording and throw the audio away. */
    fun cancel() {
        cancelled = true
        recognizer?.cancel()
        speaker.stop()
        partialText = null
        level = 0.3f
        message = "Cancelled."
        state = AssistantState.Idle
    }

    fun stopSpeaking() {
        speaker.stop()
        state = AssistantState.Completed
    }

    /** The app left the screen: never keep the microphone open in the background. */
    fun onAppBackground() {
        if (state == AssistantState.Listening) cancel() else speaker.stop()
    }

    fun release() {
        recognizer?.destroy()
        recognizer = null
        speaker.shutdown()
    }

    private fun fail(text: String) {
        message = text
        level = 0.3f
        state = AssistantState.Failed
    }

    private fun handleResult(text: String?) {
        if (text.isNullOrBlank()) {
            fail("I didn't catch that. Tap the button and try again.")
            return
        }
        transcript = text
        partialText = null
        level = 0.3f
        val replyText = if (language == "Bengali") "আপনি বলেছেন: $text" else "You said: $text"
        reply = replyText
        history.add(0, HistoryEntry(text, "Heard. Understanding commands arrives in a later phase."))
        message = null
        speaker.speak(
            text = replyText,
            locale = speechLocale(language),
            onStart = { state = AssistantState.Speaking },
            onDone = { state = AssistantState.Completed },
            onUnavailable = {
                message = it
                state = AssistantState.Completed
            },
        )
    }

    private fun handleError(code: Int) {
        if (cancelled) {
            cancelled = false
            return
        }
        val text = when (code) {
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                "I didn't hear anything clear. Tap the button and try again."
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                "Speech recognition needs an internet connection right now. Check your connection."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                "Microphone access is off. Turn it on in Android settings."
            SpeechRecognizer.ERROR_AUDIO -> "The microphone could not be used. Another app may be using it."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "The speech service is busy. Wait a moment and try again."
            12, 13 -> "This phone's speech service doesn't support the selected language yet. Try English."
            else -> "Speech recognition stopped unexpectedly (code $code). Try again."
        }
        fail(text)
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            message = null
            state = AssistantState.Listening
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {
            level = ((rmsdB + 2f) / 12f).coerceIn(0.1f, 1f)
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            if (state == AssistantState.Listening) state = AssistantState.Thinking
        }

        override fun onError(error: Int) {
            handleError(error)
        }

        override fun onResults(results: Bundle?) {
            handleResult(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull())
        }

        override fun onPartialResults(partialResults: Bundle?) {
            partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()?.let { partialText = it }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }
}
