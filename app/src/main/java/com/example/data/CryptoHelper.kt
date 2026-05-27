package com.example.data

import android.util.Base64
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

object CryptoHelper {
    private const val ALGORITHM = "AES/CBC/PKCS5Padding"
    private const val TRANSFORMATION = "AES/CBC/PKCS5Padding"
    private const val DEFAULT_SECRET = "CalcVaultSecretKey2026!#" // Fallback default key

    private fun generateKeySpec(password: String): SecretKeySpec {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = password.toByteArray(Charsets.UTF_8)
        val keyBytes = digest.digest(bytes)
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun generateIvSpec(password: String): IvParameterSpec {
        val digest = MessageDigest.getInstance("MD5")
        val bytes = password.toByteArray(Charsets.UTF_8)
        val ivBytes = digest.digest(bytes) // md5 returns 16 bytes, perfect for AES IV
        return IvParameterSpec(ivBytes)
    }

    fun encrypt(plainText: String, keyText: String = DEFAULT_SECRET): String {
        return try {
            val keySpec = generateKeySpec(keyText)
            val ivSpec = generateIvSpec(keyText)
            val cipher = Cipher.getInstance(ALGORITHM)
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, ivSpec)
            val encryptedBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            Base64.encodeToString(encryptedBytes, Base64.DEFAULT).trim()
        } catch (e: Exception) {
            e.printStackTrace()
            plainText // Fallback
        }
    }

    fun decrypt(encryptedText: String, keyText: String = DEFAULT_SECRET): String {
        return try {
            val keySpec = generateKeySpec(keyText)
            val ivSpec = generateIvSpec(keyText)
            val cipher = Cipher.getInstance(ALGORITHM)
            cipher.init(Cipher.DECRYPT_MODE, keySpec, ivSpec)
            val decodedBytes = Base64.decode(encryptedText, Base64.DEFAULT)
            val decryptedBytes = cipher.doFinal(decodedBytes)
            String(decryptedBytes, Charsets.UTF_8)
        } catch (e: Exception) {
            e.printStackTrace()
            // If decryption fails, it might be unencrypted plain text
            encryptedText
        }
    }

    // Encrypt file bytes for sharing
    fun encryptBytes(data: ByteArray, keyText: String = DEFAULT_SECRET): ByteArray {
        return try {
            val keySpec = generateKeySpec(keyText)
            val ivSpec = generateIvSpec(keyText)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, ivSpec)
            cipher.doFinal(data)
        } catch (e: Exception) {
            e.printStackTrace()
            data
        }
    }

    // Decrypt file bytes
    fun decryptBytes(data: ByteArray, keyText: String = DEFAULT_SECRET): ByteArray {
        return try {
            val keySpec = generateKeySpec(keyText)
            val ivSpec = generateIvSpec(keyText)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, keySpec, ivSpec)
            cipher.doFinal(data)
        } catch (e: Exception) {
            e.printStackTrace()
            data
        }
    }
}
