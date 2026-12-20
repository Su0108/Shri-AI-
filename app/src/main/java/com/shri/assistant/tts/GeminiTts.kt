package com.shri.assistant.tts

import android.util.Base64
import com.shri.assistant.ai.LlmException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Gemini text-to-speech over the generateContent REST endpoint. Only reply text is sent. */
object GeminiTts {
    class PcmAudio(val bytes: ByteArray, val sampleRate: Int, val channels: Int)

    suspend fun synthesize(apiKey: String, model: String, voice: String, text: String, style: String): PcmAudio =
        withContext(Dispatchers.IO) {
            if (!Regex("[A-Za-z0-9._-]{3,80}").matches(model)) throw LlmException(400, "invalid model name")
            if (!Regex("[A-Za-z0-9._-]{2,80}").matches(voice)) throw LlmException(400, "invalid voice name")
            val response = try {
                post(apiKey, model, bodyCurrent(voice, text, style))
            } catch (e: LlmException) {
                // Older TTS models use a different voice field and have no style metadata.
                if (e.code == 400) post(apiKey, model, bodyLegacy(voice, text)) else throw e
            }
            extract(response)
        }

    private fun bodyCurrent(voice: String, text: String, style: String) = JSONObject()
        .put(
            "contents",
            JSONArray().put(
                JSONObject().put("role", "user").put(
                    "parts",
                    JSONArray().put(
                        JSONObject().put("text", text)
                            .put("speechMetadata", JSONObject().put("style", style)),
                    ),
                ),
            ),
        )
        .put(
            "generationConfig",
            JSONObject().put("responseModalities", JSONArray().put("AUDIO"))
                .put("speechConfig", JSONObject().put("voiceConfig", JSONObject().put("voice", voice))),
        )

    private fun bodyLegacy(voice: String, text: String) = JSONObject()
        .put(
            "contents",
            JSONArray().put(
                JSONObject().put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", text))),
            ),
        )
        .put(
            "generationConfig",
            JSONObject().put("responseModalities", JSONArray().put("AUDIO"))
                .put(
                    "speechConfig",
                    JSONObject().put(
                        "voiceConfig",
                        JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", voice)),
                    ),
                ),
        )

    private fun post(apiKey: String, model: String, body: JSONObject): String {
        val conn = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            .openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 10_000
            conn.readTimeout = 40_000
            conn.doOutput = true
            conn.setRequestProperty("content-type", "application/json")
            conn.setRequestProperty("x-goog-api-key", apiKey)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                val detail = try {
                    JSONObject(text).getJSONObject("error").optString("message")
                } catch (e: Exception) {
                    ""
                }
                throw LlmException(code, detail.take(160))
            }
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun extract(response: String): PcmAudio {
        val parts = JSONObject(response).optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts")
            ?: throw LlmException(0, "no audio")
        for (i in 0 until parts.length()) {
            val part = parts.getJSONObject(i)
            val inline = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data") ?: continue
            val data = inline.optString("data")
            if (data.isEmpty()) continue
            val mime = inline.optString("mimeType", inline.optString("mime_type", ""))
            val bytes = Base64.decode(data, Base64.DEFAULT)
            return if (bytes.size > 12 && String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF") {
                parseWav(bytes) ?: throw LlmException(0, "an audio format SHRI can't play")
            } else {
                val rate = Regex("rate=(\\d+)").find(mime)?.groupValues?.get(1)?.toIntOrNull() ?: 24000
                PcmAudio(bytes, rate, 1)
            }
        }
        throw LlmException(0, "no audio")
    }

    private fun le16(b: ByteArray, o: Int) = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)
    private fun le32(b: ByteArray, o: Int) = le16(b, o) or (le16(b, o + 2) shl 16)

    private fun parseWav(b: ByteArray): PcmAudio? {
        var pos = 12
        var rate = 24000
        var channels = 1
        var bits = 16
        while (pos + 8 <= b.size) {
            val id = String(b, pos, 4, Charsets.US_ASCII)
            val size = le32(b, pos + 4)
            val body = pos + 8
            if (id == "fmt " && body + 16 <= b.size) {
                channels = le16(b, body + 2)
                rate = le32(b, body + 4)
                bits = le16(b, body + 14)
            } else if (id == "data") {
                if (bits != 16) return null
                val len = if (size < 0 || body + size > b.size) b.size - body else size
                return PcmAudio(b.copyOfRange(body, body + len), rate, channels)
            }
            if (size < 0) break
            pos = body + size + (size and 1)
        }
        return null
    }
}
