package com.authhub.app.data

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.authhub.app.TestApp
import com.authhub.app.TestSealer
import com.authhub.app.core.OtpAccount
import com.authhub.app.security.BackupException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(application = TestApp::class, sdk = [34])
class DataLayerTest {
    private lateinit var ctx: Context
    private lateinit var dir: File
    private val sealer = TestSealer()

    @Before fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        dir = File(ctx.cacheDir, "t" + System.nanoTime())
    }

    private fun acct(i: String = "GitHub", l: String = "octo", s: String = "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP") = OtpAccount.create(i, l, s)

    @Test fun storeIsEncryptedAndBoundToName() {
        val store = SecureFileStore(dir, sealer)
        store.write("vault", "JBSWY3DPEHPK3PXP".toByteArray())
        val raw = File(dir, "vault.bin").readBytes().decodeToString(throwOnInvalidSequence = false)
        assertFalse(raw.contains("JBSWY3DPEHPK3PXP"))
        File(dir, "vault.bin").copyTo(File(dir, "other.bin"))
        assertTrue(runCatching { store.read("other") }.isFailure) // AAD binds ciphertext to its file name
        assertNull(store.read("missing"))
    }

    @Test fun vaultCrudPersistsAndDedupes() {
        val v = VaultRepository(SecureFileStore(dir, sealer))
        val a = acct(); assertTrue(v.add(a)); assertFalse(v.add(a.copy(id = "other")))
        v.add(acct("Bank", "me", "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"))
        v.move(a.id, 1)
        val reloaded = VaultRepository(SecureFileStore(dir, sealer)).apply { load() }
        assertEquals(listOf("Bank", "GitHub"), reloaded.accounts.value.map { it.issuer })
        reloaded.delete(a.id)
        assertEquals(1, VaultRepository(SecureFileStore(dir, sealer)).apply { load() }.accounts.value.size)
    }

    @Test fun backupExportImportMerges() {
        val src = VaultRepository(SecureFileStore(dir, sealer))
        src.add(acct()); src.add(acct("Bank", "me", "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"))
        val text = src.exportBackup("a long backup password".toCharArray())
        val dst = VaultRepository(SecureFileStore(File(dir, "dst"), sealer))
        dst.add(acct())
        assertEquals(1 to 1, dst.importBackup(text, "a long backup password".toCharArray()))
        assertEquals(2, dst.accounts.value.size)
        assertTrue(runCatching { dst.importBackup(text, "nope".toCharArray()) }.exceptionOrNull() is BackupException)
    }

    @Test fun appLockBackoffAndAutoLock() {
        var now = 1_000_000L
        val settings = Settings(ctx).apply { failedAttempts = 0; lockedUntil = 0; autoLockSeconds = 30 }
        val lock = AppLock(SecureFileStore(dir, sealer), settings) { now }
        assertTrue(runCatching { lock.setPin("111111".toCharArray()) }.isFailure)
        assertTrue(runCatching { lock.setPin("123456".toCharArray()) }.isFailure)
        lock.setPin("482916".toCharArray())
        repeat(4) { assertTrue(lock.verify("000000".toCharArray()) is AppLock.Result.Wrong) }
        val r = lock.verify("000000".toCharArray())
        assertTrue(r is AppLock.Result.LockedOut)
        // Correct PIN is refused while locked out
        assertTrue(lock.verify("482916".toCharArray()) is AppLock.Result.LockedOut)
        now += 31_000
        assertEquals(AppLock.Result.Ok, lock.verify("482916".toCharArray()))
        assertTrue(lock.unlocked.value)
        lock.onBackground(); now += 10_000; lock.onForeground(); assertTrue(lock.unlocked.value)
        lock.onBackground(); now += 31_000; lock.onForeground(); assertFalse(lock.unlocked.value)
    }
}
