package com.authhub.app.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class OtpAccountTest {
    @Test fun base32RoundTripAndRfc4648Vectors() {
        assertEquals("MZXW6YTBOI", Base32.encode("foobar".toByteArray()))
        assertArrayEquals("foobar".toByteArray(), Base32.decode("mzxw 6ytb-oi======"))
        val raw = ByteArray(37) { it.toByte() }
        assertArrayEquals(raw, Base32.decode(Base32.encode(raw)))
    }

    @Test fun parsesStandardUri() {
        val a = OtpAccount.parseUri("otpauth://totp/ACME%20Co:john.doe@email.com?secret=HXDMVJECJJWSRB3HWIZR4IFUGFTMXBOZ&issuer=ACME%20Co&algorithm=SHA1&digits=6&period=30")
        assertEquals("ACME Co", a.issuer); assertEquals("john.doe@email.com", a.label)
        assertEquals(OtpAlgorithm.SHA1, a.algorithm); assertEquals(6, a.digits); assertEquals(30, a.period)
    }

    @Test fun issuerFromLabelAndDefaults() {
        val a = OtpAccount.parseUri("otpauth://totp/GitHub:octo?secret=JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP")
        assertEquals("GitHub", a.issuer); assertEquals("octo", a.label); assertEquals(30, a.period)
    }

    @Test fun parsesSha256EightDigits() {
        val a = OtpAccount.parseUri("otpauth://totp/x?secret=JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP&algorithm=SHA256&digits=8&period=60")
        assertEquals(OtpAlgorithm.SHA256, a.algorithm); assertEquals(8, a.digits); assertEquals(60, a.period)
    }

    @Test fun uriRoundTrip() {
        val a = OtpAccount.create("My Bank", "me@x.io", "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP", OtpAlgorithm.SHA512, 8, 45)
        val b = OtpAccount.parseUri(a.toUri())
        assertEquals(a.copy(id = b.id, createdAt = b.createdAt), b)
    }

    @Test fun matchesKeycloakStyleCode() {
        // Same algorithm as the backend integration test helper; code must be stable for a fixed time.
        val a = OtpAccount.create("AUTH HUB", "u", "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")
        assertEquals("287082", a.code(59_000))
    }

    private fun bad(uri: String, msgPart: String) {
        try { OtpAccount.parseUri(uri); fail("expected failure for $uri") } catch (e: IllegalArgumentException) {
            assertTrue("${e.message} should contain $msgPart", e.message!!.contains(msgPart, true))
        }
    }

    @Test fun rejectsInvalidInput() {
        bad("https://example.com", "otpauth")
        bad("otpauth://hotp/x?secret=JBSWY3DPEHPK3PXP&counter=1", "HOTP")
        bad("otpauth://totp/x?issuer=a", "secret")
        bad("otpauth://totp/x?secret=JBSW", "short")
        bad("otpauth://totp/x?secret=!!!!!!!!!!!!!!!!", "Base32")
        bad("otpauth://totp/x?secret=JBSWY3DPEHPK3PXP&digits=9", "Digits")
        bad("otpauth://totp/x?secret=JBSWY3DPEHPK3PXP&period=5", "Period")
        bad("otpauth://totp/x?secret=JBSWY3DPEHPK3PXP&algorithm=MD5", "algorithm")
        try { OtpAccount.create("", "", "JBSWY3DPEHPK3PXP"); fail() } catch (_: IllegalArgumentException) {}
        try { OtpAccount.create("a\u0000b", "x", "JBSWY3DPEHPK3PXP"); fail() } catch (_: IllegalArgumentException) {}
    }
}
