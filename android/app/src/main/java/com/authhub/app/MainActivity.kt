package com.authhub.app

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.authhub.app.auth.LoginAlertWorker
import com.authhub.app.security.BiometricGate
import com.authhub.app.ui.AuthHubRoot
import com.authhub.app.ui.HubActions
import com.authhub.app.ui.LocalContainer
import com.authhub.app.ui.LocalHubActions
import com.authhub.app.ui.theme.AuthHubTheme
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private lateinit var biometric: BiometricGate
    private val openRequest = mutableStateOf<String?>(null)
    private val container get() = (application as AuthHubApp).container

    private val authLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val data = res.data ?: return@registerForActivityResult toast("Sign-in was cancelled")
        lifecycleScope.launch {
            container.auth.handleResult(data)
                .onSuccess {
                    toast("Signed in to AUTH HUB")
                    if (container.settings.loginAlerts) LoginAlertWorker.schedule(this@MainActivity)
                }
                .onFailure { toast(it.message ?: "Sign-in failed") }
        }
    }

    private val actions = object : HubActions {
        override fun runAction(kcAction: String?) {
            lifecycleScope.launch {
                runCatching { container.auth.authIntent(kcAction) }
                    .onSuccess { authLauncher.launch(it) }
                    .onFailure { toast("Cannot reach AUTH HUB: ${it.message ?: "network error"}") }
            }
        }
        override fun enrollBiometric(done: (Boolean) -> Unit) {
            biometric.reset()
            biometric.prompt("Turn on biometric unlock") { ok, msg -> msg?.let(::toast); done(ok) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Block screenshots, screen recording and recent-apps thumbnails of OTP codes.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        if (android.os.Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        enableEdgeToEdge()
        biometric = BiometricGate(this)
        openRequest.value = intent.getStringExtra(EXTRA_OPEN)
        setContent {
            AuthHubTheme {
                CompositionLocalProvider(LocalContainer provides container, LocalHubActions provides actions) {
                    AuthHubRoot(container, biometric.available(), onBiometricUnlock = {
                        biometric.prompt("Unlock AUTH HUB") { ok, msg ->
                            if (ok) container.lock.unlockWithBiometric()
                            else if (msg != null) { container.settings.biometricEnabled = false; toast(msg) }
                        }
                    }, openRequest = openRequest.value, consumeOpen = { openRequest.value = null })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_OPEN)?.let { openRequest.value = it }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    companion object { const val EXTRA_OPEN = "open" }
}
