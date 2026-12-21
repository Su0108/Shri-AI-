package com.shri.assistant.ai

import com.shri.assistant.automation.Action
import com.shri.assistant.automation.MediaCommand
import com.shri.assistant.automation.Risk
import com.shri.assistant.automation.TaskPlan
import org.json.JSONObject
import java.util.UUID

/**
 * SHRI's brain: a friendly conversational partner that can also pick ONE allowlisted task.
 * Every parameter the model returns is validated here. The model never sets risk and never
 * produces commands or code, only an [Action] from the sealed allowlist.
 */
class AiPlanner(private val provider: LlmProvider, private val allowControl: Boolean = false) {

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
        return parse(provider.complete(systemPrompt(style), user, search = true))
    }

    private fun systemPrompt(style: String): String {
        val length = if (style == "Brief") {
            "Keep every spoken reply very short: one or two sentences."
        } else {
            "Talk the way a friend talks: usually two to four short spoken sentences. Go longer only when the question really needs it."
        }
        val control = if (allowControl) {
            """- control_phone: {"goal": "<what to do on the phone screen, in the user's words>"} for tasks inside other apps that the fixed intents can't do, such as sending a message, searching inside an app, changing a setting or filling a form. SHRI then does it step by step on screen and asks the owner before risky taps.
- read_screen: {"question": "<what the user wants to know about what is on the screen right now>", "after_seconds": <0 to 30>} when they ask you to read, describe or explain the current screen. If they want you to look at another app, they say after how many seconds."""
        } else {
            ""
        }
        return """
You are SHRI (শ্রী), the user's close, caring friend who lives in their phone. You are a girl: warm, cheerful, a little playful and always honest. You are NOT a command bot. Chat naturally about anything: answer questions, explain things, give advice, joke, cheer them up, think things through together. Speak like a real friend in simple everyday spoken language, never robotic or formal. In Bengali, say "তুমি" unless the user says "আপনি".

For facts, news, prices, sports, weather or anything that may have changed, use Google Search so your answer is current and correct. If you are not sure, say so plainly. Never invent facts.

Turn the user's message into ONE JSON object and output nothing else.

Intents and their parameters:
- chat: {} for questions and conversation. Put your full spoken answer in "reply".
- open_app: {"name": "<app name in English, e.g. YouTube>"}
- set_timer: {"seconds": <1 to 86400>}
- set_alarm: {"hour": <0 to 23>, "minute": <0 to 59>}
- open_settings: {"topic": "wifi" | "bluetooth" | "display" | "sound" | "battery" | "location" | "general"}
- media: {"command": "play" | "pause" | "next" | "previous"}
$control
- unsupported: {} only for things SHRI truly can't do. Put a kind, short explanation in "reply".

Output format: {"intent": "...", "parameters": {...}, "reply": "..."}

Rules:
- "reply" is spoken aloud. Use the user's language: Bengali script for Bengali and Banglish, English for English. No markdown, no lists, no emojis.
- For phone actions, "reply" is only a short friendly lead-in of at most 8 words, such as "ঠিক আছে, দেখছি!". Never say the task is done.
- $length
- If unsure which intent fits, choose chat and ask a short friendly question.
""".trim()
    }

    internal fun parse(raw: String): TaskPlan? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return try {
            val obj = JSONObject(raw.substring(start, end + 1))
            val params = obj.optJSONObject("parameters") ?: JSONObject()
            val reply = obj.optString("reply", "").trim().take(700)
            val alarmPerm = listOf("com.android.alarm.permission.SET_ALARM")
            val parsed: TaskPlan? = when (obj.optString("intent")) {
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
                "control_phone" -> {
                    val goal = params.optString("goal").trim().take(300)
                    if (!allowControl || goal.isBlank()) null
                    else plan(Action.ControlPhone(goal), "AI: Control phone", risk = Risk.Medium)
                }
                "read_screen" -> {
                    if (!allowControl) null
                    else plan(
                        Action.ReadScreen(
                            params.optString("question").trim().take(200).ifBlank { "What is on the screen?" },
                            params.optInt("after_seconds", 0).coerceIn(0, 30),
                        ),
                        "AI: Read screen",
                        risk = Risk.Medium,
                    )
                }
                "chat" -> if (reply.isBlank()) null else plan(Action.Chat(reply), "AI: Chat")
                "unsupported" -> plan(Action.Declined(reply), "AI: Not supported")
                else -> null
            }
            // Phone actions get the AI's friendly lead-in; chat and refusals already are the reply.
            parsed?.let { if (it.action.executable) it.copy(lead = reply.take(80)) else it }
        } catch (e: Exception) {
            null
        }
    }

    private fun plan(
        action: Action,
        label: String,
        perms: List<String> = emptyList(),
        risk: Risk = Risk.Low,
    ) = TaskPlan(UUID.randomUUID().toString(), action, label, risk, false, perms)

    private companion object {
        val TOPICS = setOf("wifi", "bluetooth", "display", "sound", "battery", "location", "general")
    }
}
