package com.authhub.app.data

import com.authhub.app.security.LockoutPolicy
import com.authhub.app.security.PasswordCrypto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json

/** PIN + biometric app lock with persistent brute-force back-off. */
class AppLock(private val store: SecureFileStore, private val settings: Settings, private val clock: () -> Long = System::currentTimeMillis) {
    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked
    private var backgroundedAt = 0L

    fun hasPin(): Boolean = store.read(PIN) != null

    fun setPin(pin: CharArray) {
        require(pin.size in 6..12 && pin.all { it.isDigit() }) { "PIN must be 6 to 12 digits" }
        require(!isTrivial(pin)) { "Choose a less predictable PIN" }
        store.write(PIN, Json.encodeToString(PasswordCrypto.PinRecord.serializer(), PasswordCrypto.hashPin(pin)).encodeToByteArray())
    }

    sealed interface Result {
        data object Ok : Result
        data class Wrong(val remainingFree: Int) : Result
        data class LockedOut(val untilMillis: Long) : Result
    }

    fun lockedUntil(): Long = settings.lockedUntil.takeIf { it > clock() } ?: 0L

    fun verify(pin: CharArray): Result {
        lockedUntil().takeIf { it > 0 }?.let { return Result.LockedOut(it) }
        val rec = store.read(PIN)?.let { Json.decodeFromString(PasswordCrypto.PinRecord.serializer(), it.decodeToString()) }
            ?: return Result.Wrong(0)
        return if (PasswordCrypto.verifyPin(pin, rec)) {
            settings.failedAttempts = 0; settings.lockedUntil = 0
            _unlocked.value = true
            Result.Ok
        } else {
            val f = settings.failedAttempts + 1
            settings.failedAttempts = f
            val wait = LockoutPolicy.lockoutMillis(f)
            if (wait > 0) { settings.lockedUntil = clock() + wait; Result.LockedOut(settings.lockedUntil) }
            else Result.Wrong(LockoutPolicy.FREE_ATTEMPTS - f)
        }
    }

    fun unlockWithBiometric() { settings.failedAttempts = 0; settings.lockedUntil = 0; _unlocked.value = true }
    fun unlockAfterSetup() { _unlocked.value = true }
    fun lock() { _unlocked.value = false }

    fun onBackground() { backgroundedAt = clock() }
    fun onForeground() {
        if (backgroundedAt == 0L) return
        val timeout = settings.autoLockSeconds * 1000L
        if (clock() - backgroundedAt >= timeout) lock()
        backgroundedAt = 0L
    }

    companion object {
        private const val PIN = "pin"
        fun isTrivial(pin: CharArray): Boolean {
            val s = String(pin)
            if (s.toSet().size == 1) return true
            val asc = "01234567890123456789"; val desc = "98765432109876543210"
            return asc.contains(s) || desc.contains(s)
        }
    }
}
