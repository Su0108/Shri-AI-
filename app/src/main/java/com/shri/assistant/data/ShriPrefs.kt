package com.shri.assistant.data

import android.content.Context
import android.content.SharedPreferences
import com.shri.assistant.ai.AiProviders
import com.shri.assistant.tts.TtsSettings

/** Small non-sensitive local preferences. No voice data is stored yet. */
object ShriPrefs {
    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences("shri_prefs", Context.MODE_PRIVATE)

    fun isOnboarded(ctx: Context) = prefs(ctx).getBoolean("onboarded", false)
    fun setOnboarded(ctx: Context) = prefs(ctx).edit().putBoolean("onboarded", true).apply()

    fun language(ctx: Context): String = prefs(ctx).getString("language", "Bengali") ?: "Bengali"
    fun setLanguage(ctx: Context, value: String) = prefs(ctx).edit().putString("language", value).apply()

    fun enrollmentConsent(ctx: Context) = prefs(ctx).getBoolean("enrollment_consent", false)
    fun setEnrollmentConsent(ctx: Context, value: Boolean) =
        prefs(ctx).edit().putBoolean("enrollment_consent", value).apply()

    fun ttsSpeed(ctx: Context) = prefs(ctx).getFloat("tts_speed", 1.0f)
    fun ttsPitch(ctx: Context) = prefs(ctx).getFloat("tts_pitch", 1.0f)
    fun ttsVoice(ctx: Context): String? = prefs(ctx).getString("tts_voice", null)
    fun setTtsSpeed(ctx: Context, value: Float) = prefs(ctx).edit().putFloat("tts_speed", value).apply()
    fun setTtsPitch(ctx: Context, value: Float) = prefs(ctx).edit().putFloat("tts_pitch", value).apply()
    fun setTtsVoice(ctx: Context, name: String?) = prefs(ctx).edit().putString("tts_voice", name).apply()

    /** Master switch: when off, SHRI never performs tasks (Permission center). */
    fun actionsEnabled(ctx: Context) = prefs(ctx).getBoolean("actions_enabled", true)
    fun setActionsEnabled(ctx: Context, value: Boolean) =
        prefs(ctx).edit().putBoolean("actions_enabled", value).apply()

    /** Cloud AI is opt-in: off until the owner turns it on and saves a key. */
    fun aiEnabled(ctx: Context) = prefs(ctx).getBoolean("ai_enabled", false)
    fun setAiEnabled(ctx: Context, value: Boolean) = prefs(ctx).edit().putBoolean("ai_enabled", value).apply()
    fun aiProvider(ctx: Context): String = prefs(ctx).getString("ai_provider", AiProviders.GEMINI) ?: AiProviders.GEMINI
    fun setAiProvider(ctx: Context, value: String) = prefs(ctx).edit().putString("ai_provider", value).apply()
    fun aiModel(ctx: Context, provider: String): String =
        prefs(ctx).getString("ai_model_$provider", null) ?: AiProviders.defaultModel(provider)
    fun setAiModel(ctx: Context, provider: String, value: String) =
        prefs(ctx).edit().putString("ai_model_$provider", value).apply()
    fun aiStyle(ctx: Context): String = prefs(ctx).getString("ai_style", "Friendly") ?: "Friendly"
    fun setAiStyle(ctx: Context, value: String) = prefs(ctx).edit().putString("ai_style", value).apply()

    /** Optional human-like voice from Gemini TTS. Opt-in: the reply text is sent to Google. */
    fun naturalVoiceEnabled(ctx: Context) = prefs(ctx).getBoolean("natural_voice", false)
    fun setNaturalVoice(ctx: Context, value: Boolean) = prefs(ctx).edit().putBoolean("natural_voice", value).apply()
    fun naturalVoiceName(ctx: Context): String = prefs(ctx).getString("natural_voice_name", "Sulafat") ?: "Sulafat"
    fun setNaturalVoiceName(ctx: Context, value: String) = prefs(ctx).edit().putString("natural_voice_name", value).apply()
    fun naturalVoiceModel(ctx: Context): String =
        prefs(ctx).getString("natural_voice_model", "gemini-3.8-flash-lite-tts") ?: "gemini-3.8-flash-lite-tts"
    fun setNaturalVoiceModel(ctx: Context, value: String) = prefs(ctx).edit().putString("natural_voice_model", value).apply()

    /** Master switch for screen control through the accessibility service. Off by default. */
    fun phoneControlEnabled(ctx: Context) = prefs(ctx).getBoolean("phone_control", false)
    fun setPhoneControl(ctx: Context, value: Boolean) = prefs(ctx).edit().putBoolean("phone_control", value).apply()

    fun ttsSettings(ctx: Context) = TtsSettings(ttsSpeed(ctx), ttsPitch(ctx), ttsVoice(ctx))
}
