package com.shri.assistant.data

import android.content.Context
import android.content.SharedPreferences

/** Small non-sensitive local preferences. No voice data is stored in Phase 1. */
object ShriPrefs {
    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences("shri_prefs", Context.MODE_PRIVATE)

    fun isOnboarded(ctx: Context) = prefs(ctx).getBoolean("onboarded", false)
    fun setOnboarded(ctx: Context) = prefs(ctx).edit().putBoolean("onboarded", true).apply()

    fun language(ctx: Context): String = prefs(ctx).getString("language", "Banglish") ?: "Banglish"
    fun setLanguage(ctx: Context, value: String) = prefs(ctx).edit().putString("language", value).apply()

    fun enrollmentConsent(ctx: Context) = prefs(ctx).getBoolean("enrollment_consent", false)
    fun setEnrollmentConsent(ctx: Context, value: Boolean) =
        prefs(ctx).edit().putBoolean("enrollment_consent", value).apply()
}
