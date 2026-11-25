package com.example.core

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object SecurityManager {
    private const val KEY_ALIAS = "pumpaktab_master_aes_v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    private fun getOrCreateSecretKey(): SecretKey? {
        return runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        }.getOrNull()
    }

    fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        val key = getOrCreateSecretKey() ?: return "PLAIN:${encodeBase64(plainText.toByteArray(Charsets.UTF_8))}"
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val ivB64 = encodeBase64(iv)
            val dataB64 = encodeBase64(cipherBytes)
            "GCM1:$ivB64:$dataB64"
        }.getOrElse {
            "PLAIN:${encodeBase64(plainText.toByteArray(Charsets.UTF_8))}"
        }
    }

    fun decrypt(payload: String): String {
        if (payload.isEmpty()) return ""
        if (payload.startsWith("PLAIN:")) {
            return runCatching {
                String(decodeBase64(payload.removePrefix("PLAIN:")), Charsets.UTF_8)
            }.getOrDefault("")
        }
        if (!payload.startsWith("GCM1:")) return payload
        val parts = payload.split(":")
        if (parts.size != 3) return ""
        val key = getOrCreateSecretKey() ?: return ""
        return runCatching {
            val iv = decodeBase64(parts[1])
            val cipherBytes = decodeBase64(parts[2])
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrDefault("")
    }

    fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun isKeystoreBacked(): Boolean = getOrCreateSecretKey() != null

    private fun encodeBase64(bytes: ByteArray): String {
        return runCatching {
            android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        }.getOrElse {
            java.util.Base64.getEncoder().encodeToString(bytes)
        }
    }

    private fun decodeBase64(encoded: String): ByteArray {
        return runCatching {
            android.util.Base64.decode(encoded, android.util.Base64.NO_WRAP)
        }.getOrElse {
            java.util.Base64.getDecoder().decode(encoded)
        }
    }
}
