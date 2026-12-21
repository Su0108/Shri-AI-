package com.shri.assistant.tts

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.shri.assistant.ai.describeAiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Speaks with Gemini TTS: fetch the whole clip, then play it. Callbacks run on the main thread. */
class GeminiSpeaker {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    fun speak(
        text: String,
        apiKey: String,
        model: String,
        voice: String,
        speed: Float,
        onStart: () -> Unit,
        onDone: () -> Unit,
        onFailure: (String) -> Unit,
    ) {
        stop()
        job = scope.launch {
            try {
                val style = buildString {
                    append("Speak like a close, cheerful girl friend: warm, natural and expressive, with real feeling, calm and caring. Never robotic.")
                    if (speed < 0.85f) append(" Speak slowly.")
                    if (speed > 1.15f) append(" Speak a little faster.")
                }
                val audio = GeminiTts.synthesize(apiKey, model, voice, text.take(1500), style)
                onStart()
                play(audio)
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onFailure(describeAiError(e))
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    fun shutdown() {
        scope.cancel()
    }

    private suspend fun play(a: GeminiTts.PcmAudio) {
        val mask = if (a.channels == 2) AudioFormat.CHANNEL_OUT_STEREO else AudioFormat.CHANNEL_OUT_MONO
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(a.sampleRate)
                    .setChannelMask(mask)
                    .build(),
            )
            .setBufferSizeInBytes(a.bytes.size)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(a.bytes, 0, a.bytes.size)
            track.play()
            val frames = a.bytes.size / (2 * a.channels)
            val limit = frames * 1000L / a.sampleRate + 3000
            var waited = 0L
            while (track.playbackHeadPosition < frames && waited < limit) {
                delay(50)
                waited += 50
            }
        } finally {
            track.release()
        }
    }
}
