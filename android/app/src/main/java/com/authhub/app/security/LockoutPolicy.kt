package com.authhub.app.security

/** Exponential back-off for failed PIN attempts: 5 free tries, then 30 s doubling up to 1 h. */
object LockoutPolicy {
    const val FREE_ATTEMPTS = 5
    private const val BASE_MS = 30_000L
    private const val MAX_MS = 3_600_000L

    fun lockoutMillis(failures: Int): Long {
        if (failures < FREE_ATTEMPTS) return 0
        val exp = (failures - FREE_ATTEMPTS).coerceAtMost(20)
        return (BASE_MS shl exp).coerceAtMost(MAX_MS)
    }
}
