package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val TAG = "LocalKeyVault"
private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
private const val KEY_ALIAS = "ai_relay_openrouter_aes_key"
private const val PREFS_NAME = "ai_relay_local_vault"
private const val PREF_CIPHERTEXT = "openrouter_key_ct"
private const val PREF_IV = "openrouter_key_iv"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val GCM_TAG_BITS = 128

/**
 * Encrypts the optional user-entered OpenRouter API key strictly on-device
 * using Android Keystore AES-GCM. Excluded from Android cloud backups and
 * never written to Firestore, logs, or telemetry.
 */
class LocalKeyVault(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _hasOpenRouterKey = MutableStateFlow(hasStoredKey())
    val hasOpenRouterKey: StateFlow<Boolean> = _hasOpenRouterKey.asStateFlow()

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun hasStoredKey(): Boolean {
        return !prefs.getString(PREF_CIPHERTEXT, null).isNullOrEmpty() &&
            !prefs.getString(PREF_IV, null).isNullOrEmpty()
    }

    fun saveOpenRouterKey(rawKey: String): Boolean {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val encrypted = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
            val iv = cipher.iv
            prefs.edit()
                .putString(PREF_CIPHERTEXT, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString(PREF_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                .apply()
            _hasOpenRouterKey.value = true
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to encrypt OpenRouter key locally", e)
            false
        }
    }

    fun getOpenRouterKey(): String? {
        val ctBase64 = prefs.getString(PREF_CIPHERTEXT, null) ?: return null
        val ivBase64 = prefs.getString(PREF_IV, null) ?: return null
        return try {
            val ct = Base64.decode(ctBase64, Base64.NO_WRAP)
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decrypt OpenRouter key locally", e)
            null
        }
    }

    fun maskedPreview(): String {
        val key = getOpenRouterKey() ?: return ""
        return if (key.length <= 10) "••••••" else "${key.take(6)}••••${key.takeLast(4)}"
    }

    fun clearOpenRouterKey() {
        prefs.edit().remove(PREF_CIPHERTEXT).remove(PREF_IV).apply()
        _hasOpenRouterKey.value = false
    }
}
