package com.shri.assistant.automation

import java.util.UUID

object AppAliases {
    private val ALIASES = linkedMapOf(
        "ইউটিউব" to "youtube", "ক্যামেরা" to "camera", "ফেসবুক" to "facebook",
        "হোয়াটসঅ্যাপ" to "whatsapp", "হোয়াটসএপ" to "whatsapp", "গুগল ক্রোম" to "chrome",
        "ক্রোম" to "chrome", "ম্যাপস" to "maps", "ম্যাপ" to "maps", "জিমেইল" to "gmail",
        "গ্যালারি" to "gallery", "ছবি" to "photos", "ক্যালকুলেটর" to "calculator",
        "ঘড়ি" to "clock", "ক্যালেন্ডার" to "calendar", "মেসেঞ্জার" to "messenger",
        "ইনস্টাগ্রাম" to "instagram", "টেলিগ্রাম" to "telegram", "প্লে স্টোর" to "play store",
        "টিকটক" to "tiktok", "স্পটিফাই" to "spotify", "ফোন" to "phone", "গুগল" to "google",
        "ফাইল" to "files", "নোট" to "notes",
    )

    fun resolve(name: String): String {
        val n = name.trim()
        ALIASES[n]?.let { return it }
        ALIASES.entries.firstOrNull { n.contains(it.key) }?.let { return it.value }
        return n
    }
}

/**
 * Rule-based understanding of Bengali / English / Banglish commands (Phase 4).
 * A full AI planner replaces this in Phase 5 but must still emit the same [Action]s.
 */
object CommandParser {
    private const val SET_ALARM_PERMISSION = "com.android.alarm.permission.SET_ALARM"
    private const val BENGALI_DIGITS = "০১২৩৪৫৬৭৮৯"

    private val OPEN_VERBS = listOf("open", "launch", "start", "খোল", "খুল", "ওপেন", "চালু কর", "দেখাও")
    private val HIGH_RISK = listOf(
        "send", "message", "sms", "call", "pay", "transfer", "delete", "remove", "uninstall", "buy", "order",
        "পাঠাও", "পাঠান", "মেসেজ", "এসএমএস", "কল কর", "কল দাও", "ফোন কর", "ফোন দাও",
        "টাকা", "পেমেন্ট", "ডিলিট", "মুছ", "কিনে",
    )
    private val SCREEN_WORDS = listOf("screen", "স্ক্রিন", "স্ক্রীন")
    private val READ_WORDS = listOf(
        "read", "what", "describe", "summar", "পড়", "কী আছে", "কি আছে", "কী লেখা", "কি লেখা", "বলো", "বলুন",
    )
    private val TIMER_WORDS = listOf("timer", "টাইমার")
    private val ALARM_WORDS = listOf("alarm", "অ্যালার্ম", "এলার্ম", "আলার্ম", "অ্যালারাম")
    private val SETTING_WORDS = listOf("setting", "সেটিং")
    private val SETTINGS_TOPICS = linkedMapOf(
        "wifi" to listOf("wifi", "wi-fi", "ওয়াইফাই", "ওয়াই-ফাই"),
        "bluetooth" to listOf("bluetooth", "ব্লুটুথ"),
        "display" to listOf("display", "brightness", "ডিসপ্লে", "ব্রাইটনেস"),
        "sound" to listOf("sound", "volume", "সাউন্ড", "ভলিউম"),
        "battery" to listOf("battery", "ব্যাটারি"),
        "location" to listOf("location", "লোকেশন"),
    )
    private val NEXT = listOf("next song", "next track", "skip", "পরের গান", "নেক্সট", "স্কিপ", "পরবর্তী গান")
    private val PREVIOUS = listOf("previous song", "previous track", "previous", "আগের গান", "প্রিভিয়াস")
    private val PAUSE = listOf(
        "pause", "stop the music", "stop music", "stop the song", "থামাও", "থামান", "পজ", "গান বন্ধ", "মিউজিক বন্ধ",
    )
    private val PLAY = listOf("play", "resume", "চালাও", "বাজাও", "প্লে", "গান চালু")
    private val MUSIC_WORDS = listOf("music", "song", "media", "গান", "মিউজিক", "মিডিয়া")
    private val PM_WORDS = listOf("pm", "p.m", "evening", "afternoon", "বিকেল", "সন্ধ্যা", "দুপুর")
    private val NIGHT_WORDS = listOf("night", "রাত")
    private val AM_WORDS = listOf("am", "a.m", "morning", "সকাল", "ভোর")
    private val STOP_WORDS = setOf(
        "open", "launch", "start", "the", "app", "application", "please", "for", "me", "my",
        "দাও", "দিন", "করো", "কর", "করুন", "অ্যাপ", "অ্যাপটি", "অ্যাপটা", "এপ", "এপটা",
        "চালু", "চালাও", "আমার", "একটু", "দেখাও", "যাও",
    )

    private val DURATION = Regex("(\\d+)\\s*(hours?|hrs?|ঘণ্টা|ঘন্টা|minutes?|mins?|মিনিট|seconds?|secs?|সেকেন্ড)")
    private val CLOCK = Regex("(\\d{1,2})(?:[:.](\\d{2}))?")

    fun normalize(text: String): String {
        val sb = StringBuilder()
        for (ch in text.lowercase()) {
            val i = BENGALI_DIGITS.indexOf(ch)
            sb.append(if (i >= 0) '0' + i else ch)
        }
        return sb.toString().trim()
    }

    private fun has(t: String, words: List<String>) = words.any { t.contains(it) }

    fun parse(raw: String): TaskPlan {
        val t = normalize(raw)
        val id = UUID.randomUUID().toString()
        fun plan(action: Action, label: String, risk: Risk = Risk.Low, perms: List<String> = emptyList()) =
            TaskPlan(id, action, label, risk, risk == Risk.High, perms)

        val openVerb = has(t, OPEN_VERBS)

        if (!openVerb && has(t, HIGH_RISK)) return plan(Action.Blocked, "Blocked request", Risk.High)

        if (has(t, TIMER_WORDS)) {
            val secs = parseDuration(t)
            return if (secs == null) plan(Action.NeedInfo("timer"), "Set timer")
            else plan(Action.SetTimer(secs), "Set timer", perms = listOf(SET_ALARM_PERMISSION))
        }

        if (has(t, ALARM_WORDS)) {
            val time = parseClock(t)
            return if (time == null) plan(Action.NeedInfo("alarm"), "Set alarm")
            else plan(
                Action.SetAlarm(time.first, time.second),
                "Set alarm %02d:%02d".format(time.first, time.second),
                perms = listOf(SET_ALARM_PERMISSION),
            )
        }

        if (!openVerb && has(t, SCREEN_WORDS) && !has(t, listOf("shot", "শট")) && has(t, READ_WORDS)) {
            val wait = (parseDuration(t) ?: 0).coerceAtMost(30)
            return plan(Action.ReadScreen(raw.trim().take(200), wait), "Read screen", Risk.Medium)
        }

        mediaCommand(t, openVerb)?.let { return plan(Action.Media(it), "Music: ${it.label}") }

        val topic = SETTINGS_TOPICS.entries.firstOrNull { has(t, it.value) }?.key
        if (has(t, SETTING_WORDS) || (openVerb && topic != null)) {
            val name = topic ?: "general"
            return plan(Action.OpenSettings(name), "Open $name settings")
        }

        if (openVerb) {
            val name = extractAppName(t)
            return if (name.isBlank()) plan(Action.NeedInfo("app"), "Open app")
            else plan(Action.OpenApp(name), "Open $name")
        }

        return plan(Action.Unknown, "Not understood")
    }

    private fun mediaCommand(t: String, openVerb: Boolean): MediaCommand? = when {
        has(t, NEXT) -> MediaCommand.Next
        has(t, PREVIOUS) -> MediaCommand.Previous
        has(t, PAUSE) -> MediaCommand.Pause
        !openVerb && has(t, PLAY) && !has(t, listOf("store", "স্টোর")) &&
            (t.split(Regex("\\s+")).size <= 3 || has(t, MUSIC_WORDS)) -> MediaCommand.Play
        else -> null
    }

    private fun parseDuration(t: String): Int? {
        var total = 0L
        var found = false
        for (m in DURATION.findAll(t)) {
            val n = m.groupValues[1].toLongOrNull() ?: continue
            val unit = m.groupValues[2]
            total += when {
                unit.startsWith("h") || unit.startsWith("ঘ") -> n * 3600
                unit.startsWith("m") || unit.startsWith("ম") -> n * 60
                else -> n
            }
            found = true
        }
        return if (!found || total <= 0 || total > 86400) null else total.toInt()
    }

    private fun parseClock(t: String): Pair<Int, Int>? {
        val m = CLOCK.find(t) ?: return null
        var hour = m.groupValues[1].toIntOrNull() ?: return null
        var minute = m.groupValues[2].toIntOrNull() ?: 0
        if (t.contains("সাড়ে")) minute = 30
        when {
            has(t, PM_WORDS) && hour in 1..11 -> hour += 12
            has(t, NIGHT_WORDS) && hour in 6..11 -> hour += 12
            has(t, NIGHT_WORDS) && hour == 12 -> hour = 0
            has(t, AM_WORDS) && hour == 12 -> hour = 0
        }
        return if (hour in 0..23 && minute in 0..59) hour to minute else null
    }

    private fun extractAppName(t: String): String {
        val tokens = t.replace(Regex("[.,!?।]"), " ").split(Regex("\\s+")).filter { it.isNotBlank() }
        return tokens.filter { tok ->
            tok !in STOP_WORDS && !tok.startsWith("খোল") && !tok.startsWith("খুল") &&
                !tok.startsWith("ওপেন") && !tok.startsWith("চালু")
        }.joinToString(" ")
    }
}
