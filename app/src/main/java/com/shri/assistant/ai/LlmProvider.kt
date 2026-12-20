package com.shri.assistant.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Provider-independent interface: SHRI's planner only ever sees this. */
interface LlmProvider {
    suspend fun complete(system: String, user: String): String
}

class LlmException(val code: Int, message: String) : Exception(message)

/** Anthropic Messages API over plain HTTPS. The key is passed in, never stored here. */
class AnthropicProvider(private val apiKey: String, private val model: String) : LlmProvider {
    override suspend fun complete(system: String, user: String): String = withContext(Dispatchers.IO) {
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

/** A short, key-free explanation suitable for showing to the owner. */
fun describeAiError(e: Exception): String = when {
    e is LlmException && (e.code == 401 || e.code == 403) -> "the AI key was rejected. Check it in AI settings."
    e is LlmException && e.code == 429 -> "the AI service is rate limited. Try again shortly."
    e is LlmException && (e.code == 400 || e.code == 404) ->
        "the AI service didn't accept the request (${e.message}). Check the model name in AI settings."
    e is LlmException -> "the AI service had a problem (code ${e.code})."
    e is IOException -> "no internet connection to the AI service."
    else -> "something went wrong talking to the AI service."
}
