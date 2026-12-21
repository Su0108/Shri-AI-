package com.shri.assistant.ai

import android.content.Context
import com.shri.assistant.data.SecretStore
import com.shri.assistant.data.ShriPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Provider-independent interface: SHRI's planner only ever sees this. */
interface LlmProvider {
    /** [search] asks providers that support it to use live web search for current facts. */
    suspend fun complete(system: String, user: String, search: Boolean = false): String
}

class LlmException(val code: Int, message: String) : Exception(message)

/** Anthropic Messages API over plain HTTPS. The key is passed in, never stored here. */
class AnthropicProvider(private val apiKey: String, private val model: String) : LlmProvider {
    override suspend fun complete(system: String, user: String, search: Boolean): String = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("model", model)
            .put("max_tokens", 400)
            .put("system", system)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", user)))
        val conn = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 10_000
            conn.readTimeout = 20_000
            conn.doOutput = true
            conn.setRequestProperty("content-type", "application/json")
            conn.setRequestProperty("x-api-key", apiKey)
            conn.setRequestProperty("anthropic-version", "2023-06-01")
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
            val content = JSONObject(text).getJSONArray("content")
            val sb = StringBuilder()
            for (i in 0 until content.length()) {
                val block = content.getJSONObject(i)
                if (block.optString("type") == "text") sb.append(block.optString("text"))
            }
            sb.toString()
        } finally {
            conn.disconnect()
        }
    }
}

/** Google Gemini API (generateContent). The key travels in a header, never in the URL. */
class GeminiProvider(private val apiKey: String, private val model: String) : LlmProvider {
    override suspend fun complete(system: String, user: String, search: Boolean): String = withContext(Dispatchers.IO) {
        if (!Regex("[A-Za-z0-9._-]{3,80}").matches(model)) throw LlmException(400, "invalid model name")
        if (search) {
            try {
                call(system, user, true)
            } catch (e: LlmException) {
                // If the search tool isn't accepted for this model, answer without it.
                if (e.code == 400) call(system, user, false) else throw e
            }
        } else {
            call(system, user, false)
        }
    }

    private fun call(system: String, user: String, search: Boolean): String {
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put(
                "contents",
                JSONArray().put(
                    JSONObject().put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", user))),
                ),
            )
        if (search) body.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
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
            val candidates = JSONObject(text).optJSONArray("candidates")
            val parts = candidates?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
            val sb = StringBuilder()
            if (parts != null) {
                for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
            }
            return sb.toString()
        } finally {
            conn.disconnect()
        }
    }
}

object AiProviders {
    const val GEMINI = "Gemini"
    const val ANTHROPIC = "Anthropic"
    val ALL = listOf(GEMINI, ANTHROPIC)

    fun defaultModel(provider: String) =
        if (provider == GEMINI) "gemini-3.1-flash-lite" else "claude-haiku-5-5"

    fun build(provider: String, key: String, model: String): LlmProvider =
        if (provider == GEMINI) GeminiProvider(key, model) else AnthropicProvider(key, model)

    /** The provider chosen in AI settings, or null when no key is saved. */
    fun fromPrefs(ctx: Context): LlmProvider? {
        val provider = ShriPrefs.aiProvider(ctx)
        val key = SecretStore.load(ctx, provider) ?: return null
        return build(provider, key, ShriPrefs.aiModel(ctx, provider))
    }
}

/** A short, key-free explanation suitable for showing to the owner. */
fun describeAiError(e: Exception): String = when {
    e is LlmException && e.code == 0 -> "the service returned ${e.message}."
    e is LlmException && (e.code == 401 || e.code == 403) -> "the AI key was rejected. Check it in AI settings."
    e is LlmException && e.code == 429 -> "the AI service is rate limited. Try again shortly."
    e is LlmException && (e.code == 400 || e.code == 404) ->
        "the AI service didn't accept the request (${e.message}). Check the API key and model name in AI settings."
    e is LlmException -> "the AI service had a problem (code ${e.code})."
    e is IOException -> "no internet connection to the AI service."
    else -> "something went wrong talking to the AI service."
}
