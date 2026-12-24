package com.jobmatch.app.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

interface SecretCipher {
    fun encrypt(plainText: String): String
    fun decrypt(cipherText: String): String
}

@Singleton
class KeystoreCrypto @Inject constructor() : SecretCipher {

    override fun encrypt(plainText: String): String {
        if (plainText.isBlank()) return ""
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val ivB64 = Base64.getEncoder().encodeToString(iv)
            val dataB64 = Base64.getEncoder().encodeToString(encrypted)
            "$PREFIX$ivB64:$dataB64"
        }.getOrElse {
            "$FALLBACK_PREFIX${Base64.getEncoder().encodeToString(plainText.toByteArray(Charsets.UTF_8))}"
        }
    }

    override fun decrypt(cipherText: String): String {
        if (cipherText.isBlank()) return ""
        if (cipherText.startsWith(FALLBACK_PREFIX)) {
            val raw = cipherText.removePrefix(FALLBACK_PREFIX)
            return String(Base64.getDecoder().decode(raw), Charsets.UTF_8)
        }
        if (!cipherText.startsWith(PREFIX)) return cipherText
        return runCatching {
            val payload = cipherText.removePrefix(PREFIX)
            val parts = payload.split(":")
            if (parts.size != 2) return ""
            val iv = Base64.getDecoder().decode(parts[0])
            val encrypted = Base64.getDecoder().decode(parts[1])
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrDefault("")
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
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

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "jobmatch_api_key_master"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFIX = "ks_v1:"
        private const val FALLBACK_PREFIX = "fb_v1:"
    }
}
