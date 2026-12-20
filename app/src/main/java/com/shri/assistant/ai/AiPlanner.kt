package com.shri.assistant.ai

import com.shri.assistant.automation.Action
import com.shri.assistant.automation.MediaCommand
import com.shri.assistant.automation.Risk
import com.shri.assistant.automation.TaskPlan
import org.json.JSONObject
import java.util.UUID

/**
 * Asks the LLM to choose ONE allowlisted intent, then validates every parameter in code.
 * Anything outside the allowlist or out of range is rejected (returns null). The model never
 * sets risk, and never produces commands or code: only an [Action] from the sealed allowlist.
 */
class AiPlanner(private val provider: LlmProvider) {

    suspend fun plan(
        text: String,
        language: String,
        style: String,
        recent: List<Pair<String, String>>,
    ): TaskPlan? {
        val user = buildString {
            if (recent.isNotEmpty()) {
                append("Recent conversation:\n")
                recent.forEach { (u, s) -> append("User: $u\nSHRI: $s\n") }
                append("\n")
            }
            append("User language setting: $language\n")
            append("User said: $text")
        }
        val raw = provider.complete(systemPrompt(style), user)
        return parse(raw)
    }

    private fun systemPrompt(style: String): String {
        val length = if (style == "Brief") "at most 8 words" else "warm, at most 2 short sentences"
        return """
You are the planner inside SHRI, a personal voice assistant on an Android phone. Turn the user's request into ONE JSON object and output nothing else.

Intents and their parameters:
- open_app: {"name": "<app name in English, e.g. YouTube>"}
- set_timer: {"seconds": <1 to 86400>}
- set_alarm: {"hour": <0 to 23>, "minute": <0 to 59>}
- open_settings: {"topic": "wifi" | "bluetooth" | "display" | "sound" | "battery" | "location" | "general"}
- media: {"command": "play" | "pause" | "next" | "previous"}
- chat: {} for questions and conversation. Put the answer in "reply".
- unsupported: {} for anything else, including sending messages, calls, payments, deleting, installing, or switching settings on or off directly. Put a short explanation in "reply".

Output format: {"intent": "...", "parameters": {...}, "reply": "..."}

Rules:
- "reply" is spoken aloud. Use the user's language: Bengali script for Bengali, English for English, and English for Banglish.
- For phone actions, "reply" is ignored: do not claim anything has happened.
- Style: $length. No markdown, no lists.
- If unsure which intent fits, choose chat and ask a short clarifying question.
""".trim()
    }

    internal fun parse(raw: String): TaskPlan? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return try {
            val obj = JSONObject(raw.substring(start, end + 1))
            val params = obj.optJSONObject("parameters") ?: JSONObject()
            val reply = obj.optString("reply", "").trim().take(400)
            val alarmPerm = listOf("com.android.alarm.permission.SET_ALARM")
            when (obj.optString("intent")) {
                "open_app" -> {
                    val name = params.optString("name").trim().take(60)
                    if (name.isBlank()) null else plan(Action.OpenApp(name), "AI: Open $name")
                }
                "set_timer" -> {
                    val s = params.optInt("seconds", -1)
                    if (s in 1..86400) plan(Action.SetTimer(s), "AI: Set timer", alarmPerm) else null
                }
                "set_alarm" -> {
                    val h = params.optInt("hour", -1)
                    val m = params.optInt("minute", 0)
                    if (h in 0..23 && m in 0..59) {
                        plan(Action.SetAlarm(h, m), "AI: Set alarm %02d:%02d".format(h, m), alarmPerm)
                    } else null
                }
                "open_settings" -> {
                    val topic = params.optString("topic").lowercase()
                    if (topic in TOPICS) plan(Action.OpenSettings(topic), "AI: Open $topic settings") else null
                }
                "media" -> {
                    val cmd = when (params.optString("command").lowercase()) {
                        "play" -> MediaCommand.Play
                        "pause" -> MediaCommand.Pause
                        "next" -> MediaCommand.Next
                        "previous" -> MediaCommand.Previous
                        else -> null
                    }
                    cmd?.let { plan(Action.Media(it), "AI: Music ${it.label}") }
                }
                "chat" -> if (reply.isBlank()) null else plan(Action.Chat(reply), "AI: Chat")
                "unsupported" -> plan(Action.Declined(reply), "AI: Not supported")
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun plan(action: Action, label: String, perms: List<String> = emptyList()) =
        TaskPlan(UUID.randomUUID().toString(), action, label, Risk.Low, false, perms)

    private companion object {
        val TOPICS = setOf("wifi", "bluetooth", "display", "sound", "battery", "location", "general")
    }
}
