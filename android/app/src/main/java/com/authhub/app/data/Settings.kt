package com.authhub.app.data

import android.content.Context
import androidx.core.content.edit

/** Non-secret preferences. Secrets (PIN hash, tokens, OTP seeds) live in [SecureFileStore]. */
class Settings(context: Context) {
    private val p = context.getSharedPreferences("authhub_settings", Context.MODE_PRIVATE)

    var onboarded: Boolean get() = p.getBoolean("onboarded", false); set(v) = p.edit { putBoolean("onboarded", v) }
    var biometricEnabled: Boolean get() = p.getBoolean("biometric", false); set(v) = p.edit { putBoolean("biometric", v) }
    var autoLockSeconds: Int get() = p.getInt("auto_lock", 30); set(v) = p.edit { putInt("auto_lock", v) }
    var failedAttempts: Int get() = p.getInt("failed", 0); set(v) = p.edit(commit = true) { putInt("failed", v) }
    var lockedUntil: Long get() = p.getLong("locked_until", 0); set(v) = p.edit(commit = true) { putLong("locked_until", v) }
    var loginAlerts: Boolean get() = p.getBoolean("login_alerts", true); set(v) = p.edit { putBoolean("login_alerts", v) }
    var knownSessionIds: Set<String> get() = p.getStringSet("known_sessions", emptySet()) ?: emptySet(); set(v) = p.edit { putStringSet("known_sessions", v) }
    var hideCodes: Boolean get() = p.getBoolean("hide_codes", false); set(v) = p.edit { putBoolean("hide_codes", v) }
}
