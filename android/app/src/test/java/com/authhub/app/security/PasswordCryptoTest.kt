package com.authhub.app.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PasswordCryptoTest {
    private val fast = 100_000

    @Test fun backupRoundTrip() {
        val data = "secret payload".toByteArray()
        val text = PasswordCrypto.encryptBackup(data, "correct horse battery".toCharArray(), fast)
        assertArrayEquals(data, PasswordCrypto.decryptBackup(text, "correct horse battery".toCharArray()))
        assertFalse(text.contains("secret payload"))
    }

    @Test fun freshSaltAndIvEachTime() {
        val a = PasswordCrypto.encryptBackup(byteArrayOf(1), "pw-pw-pw-pw-pw".toCharArray(), fast)
        val b = PasswordCrypto.encryptBackup(byteArrayOf(1), "pw-pw-pw-pw-pw".toCharArray(), fast)
        assertNotEquals(a, b)
    }

    @Test fun wrongPasswordAndTamperingRejected() {
        val text = PasswordCrypto.encryptBackup("x".toByteArray(), "right-password".toCharArray(), fast)
        expect("Wrong password") { PasswordCrypto.decryptBackup(text, "wrong-password".toCharArray()) }
        val tampered = text.replace("\"iter\":100000", "\"iter\":100001")
        expect("Wrong password") { PasswordCrypto.decryptBackup(tampered, "right-password".toCharArray()) }
        expect("not an AUTH HUB backup") { PasswordCrypto.decryptBackup("{}", "x".toCharArray()) }
        expect("out of range") { PasswordCrypto.decryptBackup(text.replace("\"iter\":100000", "\"iter\":1"), "right-password".toCharArray()) }
    }

    @Test fun pinHashing() {
        val rec = PasswordCrypto.hashPin("482916".toCharArray(), 1000)
        assertTrue(PasswordCrypto.verifyPin("482916".toCharArray(), rec))
        assertFalse(PasswordCrypto.verifyPin("482917".toCharArray(), rec))
        assertEquals(16, PasswordCrypto.unb64(rec.salt).size)
    }

    @Test fun lockoutBackoff() {
        assertEquals(0, LockoutPolicy.lockoutMillis(4))
        assertEquals(30_000, LockoutPolicy.lockoutMillis(5))
        assertEquals(60_000, LockoutPolicy.lockoutMillis(6))
        assertEquals(3_600_000, LockoutPolicy.lockoutMillis(40))
    }

    private fun expect(msg: String, block: () -> Unit) {
        try { block(); fail("expected BackupException") } catch (e: BackupException) { assertTrue(e.message!!, e.message!!.contains(msg, true)) }
    }
}
