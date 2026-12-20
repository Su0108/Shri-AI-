package com.shri.assistant.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the AI API key encrypted with a non-exportable AES key in the Android Keystore.
 * The key is never logged and never leaves this phone except in the request to the AI provider.
 */
object SecretStore {
    private const val ALIAS = "shri_ai_key"
    private const val PREF = "shri_secrets"

    private fun entry(provider: String) =
        if (provider == "Anthropic") "ai_api_key" else "ai_api_key_${provider.lowercase()}"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    fun save(ctx: Context, value: String, provider: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val data = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString(entry(provider), Base64.encodeToString(data, Base64.NO_WRAP)).apply()
    }

    fun load(ctx: Context, provider: String): String? {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(entry(provider), null) ?: return null
        return try {
            val bytes = Base64.decode(raw, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12))
            String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }

    fun clear(ctx: Context, provider: String) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().remove(entry(provider)).apply()
    }
}
