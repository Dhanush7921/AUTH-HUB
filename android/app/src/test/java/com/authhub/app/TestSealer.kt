package com.authhub.app

import com.authhub.app.security.Sealer
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

/** JVM AES-GCM sealer for tests (Robolectric has no AndroidKeyStore). Same format as KeystoreSealer. */
class TestSealer : Sealer {
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    override fun seal(plain: ByteArray, aad: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, key); c.updateAAD(aad)
        return byteArrayOf(1) + c.iv + c.doFinal(plain)
    }
    override fun open(sealed: ByteArray, aad: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, sealed, 1, 12)); c.updateAAD(aad)
        return c.doFinal(sealed, 13, sealed.size - 13)
    }
}

class TestApp : AuthHubApp() {
    override fun createSealer(): Sealer = TestSealer()
}
