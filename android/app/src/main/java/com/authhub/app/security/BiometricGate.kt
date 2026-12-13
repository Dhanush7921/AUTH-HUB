package com.authhub.app.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Biometric unlock bound to a Keystore key that requires Class 3 biometric authentication for every use
 * and is invalidated when new biometrics are enrolled. Success is proven by a cipher operation, not a callback flag.
 */
class BiometricGate(private val activity: FragmentActivity) {
    private val alias = "authhub_bio_v1"
    private val ks by lazy { KeyStore.getInstance("AndroidKeyStore").apply { load(null) } }

    fun available(): Boolean = BiometricManager.from(activity).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    private fun createKey(): SecretKey {
        val b = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256)
            .setUserAuthenticationRequired(true).setInvalidatedByBiometricEnrollment(true)
        if (android.os.Build.VERSION.SDK_INT >= 30) b.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run { init(b.build()); generateKey() }
    }

    fun reset() { if (ks.containsAlias(alias)) ks.deleteEntry(alias) }

    private fun cipher(): Cipher? {
        val key = (ks.getKey(alias, null) as? SecretKey) ?: createKey()
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key) }
        } catch (e: KeyPermanentlyInvalidatedException) { reset(); null }
    }

    /** [onResult] receives true only after a successful biometric-authorised cipher operation. */
    fun prompt(title: String, onResult: (Boolean, String?) -> Unit) {
        val c = cipher() ?: return onResult(false, "Biometrics changed. Unlock with your PIN and turn biometric unlock on again.")
        val info = BiometricPrompt.PromptInfo.Builder().setTitle(title).setSubtitle("AUTH HUB")
            .setAllowedAuthenticators(BIOMETRIC_STRONG).setNegativeButtonText("Use PIN").setConfirmationRequired(false).build()
        BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                val ok = runCatching { result.cryptoObject?.cipher?.doFinal(ByteArray(16)) != null }.getOrDefault(false)
                onResult(ok, null)
            }
            override fun onAuthenticationError(code: Int, msg: CharSequence) { onResult(false, null) }
        }).authenticate(info, BiometricPrompt.CryptoObject(c))
    }
}
