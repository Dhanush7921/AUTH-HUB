package com.authhub.app.security

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Password-based primitives built only from standard JCA algorithms (PBKDF2-HMAC-SHA256, AES-256-GCM). */
object PasswordCrypto {
    private val random = SecureRandom()
    const val BACKUP_ITERATIONS = 600_000   // OWASP 2023+ recommendation for PBKDF2-HMAC-SHA256
    const val PIN_ITERATIONS = 210_000
    private const val FORMAT = "authhub-backup"

    fun randomBytes(n: Int) = ByteArray(n).also { random.nextBytes(it) }

    fun pbkdf2(secret: CharArray, salt: ByteArray, iterations: Int, bits: Int = 256): ByteArray {
        val spec = PBEKeySpec(secret, salt, iterations, bits)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    @Serializable
    data class PinRecord(val salt: String, val hash: String, val iterations: Int)

    fun hashPin(pin: CharArray, iterations: Int = PIN_ITERATIONS): PinRecord {
        val salt = randomBytes(16)
        val h = pbkdf2(pin, salt, iterations)
        return PinRecord(b64(salt), b64(h), iterations)
    }

    fun verifyPin(pin: CharArray, rec: PinRecord): Boolean =
        MessageDigest.isEqual(pbkdf2(pin, unb64(rec.salt), rec.iterations), unb64(rec.hash))

    @Serializable
    data class Envelope(val format: String, val v: Int, val kdf: String, val iter: Int, val salt: String, val iv: String, val ct: String)

    private val json = Json { ignoreUnknownKeys = false }

    fun encryptBackup(plain: ByteArray, password: CharArray, iterations: Int = BACKUP_ITERATIONS): String {
        val salt = randomBytes(16)
        val iv = randomBytes(12)
        val key = SecretKeySpec(pbkdf2(password, salt, iterations), "AES")
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        c.updateAAD(aad(1, iterations))
        val ct = c.doFinal(plain)
        return json.encodeToString(Envelope.serializer(), Envelope(FORMAT, 1, "PBKDF2WithHmacSHA256", iterations, b64(salt), b64(iv), b64(ct)))
    }

    /** Throws [BackupException] on wrong password, tampering or unsupported format. */
    fun decryptBackup(text: String, password: CharArray): ByteArray {
        val env = runCatching { json.decodeFromString(Envelope.serializer(), text) }
            .getOrElse { throw BackupException("This file is not an AUTH HUB backup") }
        if (env.format != FORMAT || env.v != 1 || env.kdf != "PBKDF2WithHmacSHA256") throw BackupException("Unsupported backup version")
        if (env.iter < 100_000 || env.iter > 10_000_000) throw BackupException("Backup parameters are out of range")
        val key = SecretKeySpec(pbkdf2(password, unb64(env.salt), env.iter), "AES")
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, unb64(env.iv)))
        c.updateAAD(aad(env.v, env.iter))
        return runCatching { c.doFinal(unb64(env.ct)) }
            .getOrElse { throw BackupException("Wrong password or the file was modified") }
    }

    private fun aad(v: Int, iter: Int) = "$FORMAT|$v|PBKDF2WithHmacSHA256|$iter".toByteArray()
    fun b64(b: ByteArray): String = Base64.getEncoder().encodeToString(b)
    fun unb64(s: String): ByteArray = Base64.getDecoder().decode(s)
}

class BackupException(message: String) : Exception(message)
