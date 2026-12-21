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
import com.shri.assistant.ai.AiPlanner
import com.shri.assistant.ai.AiProviders
import com.shri.assistant.ai.describeAiError
import com.shri.assistant.automation.Action
import com.shri.assistant.automation.ActionExecutor
import com.shri.assistant.automation.CommandParser
import com.shri.assistant.automation.ExecutionResult
import com.shri.assistant.automation.TaskRecord
import com.shri.assistant.automation.TaskStatus
import com.shri.assistant.data.SecretStore
import com.shri.assistant.data.ShriPrefs
import com.shri.assistant.data.TaskStore
import com.shri.assistant.designsystem.AssistantState
import com.shri.assistant.tts.VoiceOut
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Listens (SpeechRecognizer), understands the command (CommandParser), runs it through the
 * allowlisted ActionExecutor and speaks the real result. It does not verify who is speaking
 * yet (Phase 3B), so only low-risk actions exist.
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
    val history = mutableStateListOf<TaskRecord>()

    private val recent = ArrayDeque<Pair<String, String>>()
    private var recognizer: SpeechRecognizer? = null
    private val speaker = VoiceOut(context)
    private val executor = ActionExecutor(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var language = "Bengali"
    private var tagOverride: String? = null
    private var retriedTag = false

    /** English or Bengali text for messages, following the chosen language. */
    private fun tr(en: String, bn: String) = if (language == "English") en else bn
    private var cancelled = false

    init {
        history.addAll(TaskStore.load(context))
    }

    fun clearHistory() {
        history.clear()
        TaskStore.clear(context)
    }

    /** Bengali and Banglish both listen for Bengali; only "English" listens for English. */
    private fun recognitionTag(language: String) = if (language == "English") "en-US" else "bn-BD"

    fun startListening(language: String) {
        if (state == AssistantState.Listening || state == AssistantState.Thinking ||
            state == AssistantState.Executing
        ) return
        this.language = language
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            fail(
                tr(
                    "Speech recognition isn't available on this phone. Install or enable the Google app.",
                    "এই ফোনে কথা-থেকে-লেখা সেবা নেই। Google অ্যাপ ইনস্টল বা চালু করুন।",
                ),
            )
            return
        }
        speaker.stop()
        cancelled = false
        this.language = language
        partialText = null
        transcript = null
        reply = null
        message = null

        tagOverride = null
        retriedTag = false
        beginRecognition()
    }

    private fun beginRecognition() {
        val rec = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also {
            it.setRecognitionListener(listener)
            recognizer = it
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, tagOverride ?: recognitionTag(language))
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        message = tr("Starting the microphone...", "মাইক্রোফোন চালু হচ্ছে...")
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
        message = tr("Cancelled.", "বাতিল করা হয়েছে।")
        state = AssistantState.Idle
    }

    fun stopSpeaking() {
        speaker.stop()
        state = AssistantState.Completed
    }

    /** The app left the screen: never keep the microphone open in the background. */
    fun onAppBackground() {
        if (state == AssistantState.Listening) cancel()
    }

    fun release() {
        recognizer?.destroy()
        recognizer = null
        speaker.shutdown()
        scope.cancel()
    }

    private fun fail(text: String) {
        message = text
        level = 0.3f
        state = AssistantState.Failed
    }

    private fun now(): String = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date())

    private fun aiReady(): Boolean =
        ShriPrefs.aiEnabled(context) && SecretStore.load(context, ShriPrefs.aiProvider(context)) != null

    private fun handleResult(text: String?) {
        if (text.isNullOrBlank()) {
            fail(tr("I didn't catch that. Tap the button and try again.", "বুঝতে পারিনি। বাটন চেপে আবার বলুন।"))
            return
        }
        transcript = text
        partialText = null
        level = 0.3f
        message = null
        reply = null

        scope.launch {
            val bengali = language != "English"

            // 1. Clear commands are understood on the phone, with no cloud call.
            var plan = CommandParser.parse(text)
            var aiNote: String? = null

            // 2. Only what the rules can't place goes to the optional cloud AI (as text, never audio).
            val clearRule = plan.action.executable && text.trim().split(Regex("\\s+")).size <= (if (plan.action is com.shri.assistant.automation.Action.OpenApp && ShriPrefs.phoneControlEnabled(context)) 3 else 8)
            if (!clearRule && aiReady()) {
                try {
                    val provider = ShriPrefs.aiProvider(context)
                    val key = SecretStore.load(context, provider)
                    if (key != null) {
                        val model = ShriPrefs.aiModel(context, provider)
                        val planner = AiPlanner(AiProviders.build(provider, key, model), ShriPrefs.phoneControlEnabled(context))
                        val aiPlan = planner.plan(text, language, ShriPrefs.aiStyle(context), recent.toList())
                        if (aiPlan != null) plan = aiPlan
                        else aiNote = "The AI's answer wasn't usable, so SHRI used basic understanding."
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    aiNote = "AI unavailable: ${describeAiError(e)} SHRI used basic understanding."
                }
            }

            history.add(0, TaskRecord(plan.id, text, plan.label, plan.risk, TaskStatus.Running, "", now()))
            TaskStore.save(context, history)
            state = AssistantState.Executing

            val result: ExecutionResult =
                if (plan.action.executable && !ShriPrefs.actionsEnabled(context)) {
                    ExecutionResult(
                        TaskStatus.Cancelled,
                        if (bengali) "কাজ করা বন্ধ রাখা আছে। Permission center থেকে চালু করুন।"
                        else "Tasks are paused. Turn them on in the Permission center.",
                    )
                } else {
                    executor.execute(plan, bengali)
                }
            val idx = history.indexOfFirst { it.id == plan.id }
            if (idx >= 0) history[idx] = history[idx].copy(status = result.status, result = result.message)
            TaskStore.save(context, history)
            val spoken = if (plan.lead.isNotBlank() && result.status == TaskStatus.Completed) {
                "${plan.lead} ${result.message}"
            } else {
                result.message
            }
            reply = spoken
            message = aiNote

            recent.addLast(text to spoken)
            while (recent.size > 8) recent.removeFirst()

            val finalState =
                if (result.status == TaskStatus.Completed) AssistantState.Completed else AssistantState.Failed
            speaker.speak(
                text = spoken,
                language = language,
                settings = ShriPrefs.ttsSettings(context),
                onStart = { state = AssistantState.Speaking },
                onDone = { state = finalState },
                onUnavailable = {
                    message = it
                    state = finalState
                },
                onNote = { message = it },
            )
        }
    }

    private fun handleError(code: Int) {
        if (cancelled) {
            cancelled = false
            return
        }
        // The first Bengali recognizer variant isn't available: try the Indian-Bengali one once.
        if ((code == 12 || code == 13) && language != "English" && !retriedTag) {
            retriedTag = true
            tagOverride = "bn-IN"
            beginRecognition()
            return
        }
        val text = when (code) {
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                tr("I didn't hear anything clear. Tap the button and try again.", "স্পষ্ট কিছু শুনতে পাইনি। বাটন চেপে আবার বলুন।")
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                tr("Speech recognition needs an internet connection right now. Check your connection.", "এখন কথা বোঝার জন্য ইন্টারনেট লাগবে। সংযোগ দেখুন।")
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                tr("Microphone access is off. Turn it on in Android settings.", "মাইক্রোফোনের অনুমতি বন্ধ। Android সেটিংস থেকে চালু করুন।")
            SpeechRecognizer.ERROR_AUDIO ->
                tr("The microphone could not be used. Another app may be using it.", "মাইক্রোফোন ব্যবহার করা যায়নি। অন্য কোনো অ্যাপ হয়তো ব্যবহার করছে।")
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                tr("The speech service is busy. Wait a moment and try again.", "কথা বোঝার সেবা ব্যস্ত। একটু পরে আবার চেষ্টা করুন।")
            12, 13 ->
                tr(
                    "This phone's speech service doesn't support the selected language yet. Try English.",
                    "এই ফোনের Google অ্যাপে বাংলা কথা বোঝার ভাষা নেই। Google অ্যাপ আপডেট করুন, আর ফোনের Settings, Google, Voice এ বাংলা যোগ করুন।",
                )
            else -> tr("Speech recognition stopped unexpectedly (code $code). Try again.", "কথা বোঝা হঠাৎ থেমে গেছে (কোড $code)। আবার চেষ্টা করুন।")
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
