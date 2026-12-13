package com.authhub.app.core

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

enum class OtpAlgorithm(val jca: String, val uriName: String) {
    SHA1("HmacSHA1", "SHA1"), SHA256("HmacSHA256", "SHA256"), SHA512("HmacSHA512", "SHA512");

    companion object {
        fun fromUri(name: String?): OtpAlgorithm =
            entries.firstOrNull { it.uriName.equals(name ?: "SHA1", ignoreCase = true) }
                ?: throw IllegalArgumentException("Unsupported algorithm: $name")
    }
}

/** HOTP (RFC 4226) and TOTP (RFC 6238) using the platform HMAC implementation. Works fully offline. */
object Totp {
    private val POW10 = intArrayOf(1, 10, 100, 1_000, 10_000, 100_000, 1_000_000, 10_000_000, 100_000_000)

    fun hotp(key: ByteArray, counter: Long, digits: Int = 6, algorithm: OtpAlgorithm = OtpAlgorithm.SHA1): String {
        require(digits in 6..8) { "digits must be 6..8" }
        val mac = Mac.getInstance(algorithm.jca)
        mac.init(SecretKeySpec(key, algorithm.jca))
        val msg = ByteArray(8) { i -> (counter ushr (8 * (7 - i))).toByte() }
        val h = mac.doFinal(msg)
        val o = h[h.size - 1].toInt() and 0x0F
        val bin = ((h[o].toInt() and 0x7F) shl 24) or ((h[o + 1].toInt() and 0xFF) shl 16) or
            ((h[o + 2].toInt() and 0xFF) shl 8) or (h[o + 3].toInt() and 0xFF)
        return (bin % POW10[digits]).toString().padStart(digits, '0')
    }

    fun counterAt(epochMillis: Long, period: Int): Long = Math.floorDiv(epochMillis / 1000L, period.toLong())

    fun totp(key: ByteArray, epochMillis: Long, period: Int = 30, digits: Int = 6, algorithm: OtpAlgorithm = OtpAlgorithm.SHA1): String {
        require(period in 10..300) { "period must be 10..300 seconds" }
        return hotp(key, counterAt(epochMillis, period), digits, algorithm)
    }

    /** Seconds remaining in the current period (1..period). */
    fun secondsRemaining(epochMillis: Long, period: Int): Int = period - ((epochMillis / 1000L) % period).toInt()

    /** Fraction of the current period still remaining, for countdown rings (1.0 → 0.0). */
    fun progressRemaining(epochMillis: Long, period: Int): Float {
        val periodMs = period * 1000L
        return 1f - (Math.floorMod(epochMillis, periodMs).toFloat() / periodMs)
    }
}
