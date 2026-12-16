package com.koms.app.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class StoredAuthTokens(
    val accessToken: String,
    val refreshToken: String? = null,
    val expiresAtEpochMs: Long,
    val rememberSession: Boolean = true,
)

interface TokenStorage {
    fun getTokens(): StoredAuthTokens?
    fun saveTokens(tokens: StoredAuthTokens)
    fun clearTokens()
}

/**
 * Hardware/OS-backed Android Keystore (AES-256-GCM) token persistence.
 * When [StoredAuthTokens.rememberSession] is false, tokens remain in volatile memory only
 * and any persisted encrypted entry is cleared.
 */
@Singleton
class KeystoreTokenStorage @Inject constructor(
    @ApplicationContext context: Context,
    private val json: Json,
) : TokenStorage {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    @Volatile
    private var inMemoryTokens: StoredAuthTokens? = null

    override fun getTokens(): StoredAuthTokens? = synchronized(lock) {
        inMemoryTokens?.let { return it }

        val encoded = prefs.getString(KEY_ENCRYPTED_PAYLOAD, null) ?: return null
        val decrypted = decrypt(encoded) ?: run {
            prefs.edit().remove(KEY_ENCRYPTED_PAYLOAD).apply()
            return null
        }

        return runCatching {
            json.decodeFromString(StoredAuthTokens.serializer(), decrypted)
        }.onSuccess { parsed ->
            inMemoryTokens = parsed
        }.onFailure {
            prefs.edit().remove(KEY_ENCRYPTED_PAYLOAD).apply()
        }.getOrNull()
    }

    override fun saveTokens(tokens: StoredAuthTokens) {
        synchronized(lock) {
            inMemoryTokens = tokens
            if (!tokens.rememberSession) {
                prefs.edit().remove(KEY_ENCRYPTED_PAYLOAD).apply()
                return
            }

            val serialized = json.encodeToString(StoredAuthTokens.serializer(), tokens)
            val encrypted = encrypt(serialized)
            prefs.edit().putString(KEY_ENCRYPTED_PAYLOAD, encrypted).apply()
        }
    }

    override fun clearTokens() = synchronized(lock) {
        inMemoryTokens = null
        prefs.edit().remove(KEY_ENCRYPTED_PAYLOAD).apply()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) {
            return existing
        }

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE,
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String? = runCatching {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivLength = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLength)
        val ciphertext = combined.copyOfRange(1 + ivLength, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }.getOrNull()

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "koms_auth_session_aes_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val PREFS_NAME = "koms_secure_tokens"
        const val KEY_ENCRYPTED_PAYLOAD = "encrypted_session"
    }
}
