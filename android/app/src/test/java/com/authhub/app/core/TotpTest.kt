package com.authhub.app.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** Test vectors from RFC 6238 Appendix B and RFC 4226 Appendix D. */
class TotpTest {
    private val k1 = "12345678901234567890".toByteArray()
    private val k256 = "12345678901234567890123456789012".toByteArray()
    private val k512 = "1234567890123456789012345678901234567890123456789012345678901234".toByteArray()

    @Test fun rfc4226Hotp() {
        val expected = listOf("755224", "287082", "359152", "969429", "338314", "254676", "287922", "162583", "399871", "520489")
        expected.forEachIndexed { i, e -> assertEquals(e, Totp.hotp(k1, i.toLong())) }
    }

    @Test fun rfc6238Vectors() {
        val cases = listOf(
            59L to listOf("94287082", "46119246", "90693936"),
            1111111109L to listOf("07081804", "68084774", "25091201"),
            1111111111L to listOf("14050471", "67062674", "99943326"),
            1234567890L to listOf("89005924", "91819424", "93441116"),
            2000000000L to listOf("69279037", "90698825", "38618901"),
            20000000000L to listOf("65353130", "77737706", "47863826"),
        )
        for ((t, codes) in cases) {
            assertEquals(codes[0], Totp.totp(k1, t * 1000, 30, 8, OtpAlgorithm.SHA1))
            assertEquals(codes[1], Totp.totp(k256, t * 1000, 30, 8, OtpAlgorithm.SHA256))
            assertEquals(codes[2], Totp.totp(k512, t * 1000, 30, 8, OtpAlgorithm.SHA512))
        }
    }

    @Test fun sixDigitsIsSuffixOfEight() = assertEquals("287082", Totp.totp(k1, 59_000, 30, 6))

    @Test fun countdown() {
        assertEquals(30, Totp.secondsRemaining(60_000, 30))
        assertEquals(1, Totp.secondsRemaining(89_999, 30))
        assertEquals(1f, Totp.progressRemaining(60_000, 30), 0.0001f)
        assertEquals(0.5f, Totp.progressRemaining(75_000, 30), 0.0001f)
    }

    @Test(expected = IllegalArgumentException::class) fun rejectsBadDigits() { Totp.hotp(k1, 0, 9) }
}
