package com.authhub.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.authhub.app.data.AppLock
import com.authhub.app.ui.LocalContainer
import com.authhub.app.ui.components.PinDots
import com.authhub.app.ui.components.PinPad
import com.authhub.app.ui.components.ShieldLogo
import com.authhub.app.ui.theme.Hub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PIN_LEN = 6

/** Create (or change) the PIN: enter twice. */
@Composable
fun PinSetupScreen(onDone: () -> Unit) {
    val c = LocalContainer.current
    var first by remember { mutableStateOf<String?>(null) }
    var entry by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun submit(pin: String) {
        if (first == null) {
            if (AppLock.isTrivial(pin.toCharArray())) { error = "That PIN is too easy to guess"; entry = ""; return }
            first = pin; entry = ""; error = null
        } else if (first != pin) {
            error = "PINs did not match. Try again."; first = null; entry = ""
        } else {
            busy = true
            scope.launch {
                withContext(Dispatchers.Default) { c.lock.setPin(pin.toCharArray()) }
                c.lock.unlockAfterSetup()
                onDone()
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Hub.Black).safeDrawingPadding()) {
    val compact = maxHeight < 640.dp
    val key = if (compact) ((maxHeight - 240.dp) / 4.6f).coerceIn(44.dp, 64.dp) else 72.dp
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = if (compact) 8.dp else 24.dp).testTag("pin_setup"),
        horizontalAlignment = Alignment.CenterHorizontally) {
        if (!compact) { Spacer(Modifier.height(24.dp)); ShieldLogo(64.dp); Spacer(Modifier.height(24.dp)) } else Spacer(Modifier.height(8.dp))
        Text(if (first == null) "Create a 6-digit PIN" else "Confirm your PIN", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(error ?: "You'll use it to unlock AUTH HUB.", color = if (error != null) Hub.Warning else Hub.Muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(if (compact) 12.dp else 28.dp)); PinDots(entry.length, PIN_LEN, error != null); Spacer(Modifier.weight(1f))
        PinPad(enabled = !busy, onDigit = { d -> if (entry.length < PIN_LEN) { entry += d; error = null; if (entry.length == PIN_LEN) submit(entry) } },
            onDelete = { entry = entry.dropLast(1) }, keySize = key)
        Spacer(Modifier.height(if (compact) 8.dp else 24.dp))
    }
    }
}

@Composable
fun LockScreen(biometricAvailable: Boolean, onBiometric: () -> Unit) {
    val c = LocalContainer.current
    var entry by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf(false) }
    var lockedUntil by remember { mutableLongStateOf(c.lock.lockedUntil()) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var tick by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { if (biometricAvailable && lockedUntil == 0L) onBiometric() }
    LaunchedEffect(lockedUntil, tick) {
        while (lockedUntil > System.currentTimeMillis()) { now = System.currentTimeMillis(); delay(250) }
        if (lockedUntil != 0L) { lockedUntil = 0; message = null }
    }
    val locked = lockedUntil > now
    BoxWithConstraints(Modifier.fillMaxSize().background(Hub.Black).safeDrawingPadding()) {
    val compact = maxHeight < 640.dp
    val key = if (compact) ((maxHeight - 240.dp) / 4.6f).coerceIn(44.dp, 64.dp) else 72.dp
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = if (compact) 8.dp else 24.dp).testTag("lock"),
        horizontalAlignment = Alignment.CenterHorizontally) {
        if (!compact) { Spacer(Modifier.height(24.dp)); ShieldLogo(64.dp); Spacer(Modifier.height(24.dp)) } else Spacer(Modifier.height(8.dp))
        Text("Enter your PIN", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        val text = if (locked) "Too many attempts. Try again in ${((lockedUntil - now) / 1000) + 1} s" else message ?: "AUTH HUB is locked"
        Text(text, color = if (locked || error) Hub.Warning else Hub.Muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(if (compact) 12.dp else 28.dp)); PinDots(entry.length, PIN_LEN, error); Spacer(Modifier.weight(1f))
        PinPad(enabled = !locked && !busy,
            onDigit = { d ->
                if (entry.length < PIN_LEN) {
                    entry += d; error = false
                    if (entry.length == PIN_LEN) {
                        val pin = entry; busy = true
                        scope.launch {
                            val r = withContext(Dispatchers.Default) { c.lock.verify(pin.toCharArray()) }
                            busy = false; entry = ""
                            when (r) {
                                AppLock.Result.Ok -> Unit
                                is AppLock.Result.Wrong -> { error = true; message = "Wrong PIN. ${r.remainingFree} attempt(s) before a timeout." }
                                is AppLock.Result.LockedOut -> { error = true; lockedUntil = r.untilMillis; tick++ }
                            }
                        }
                    }
                }
            },
            onDelete = { entry = entry.dropLast(1) },
            onBiometric = if (biometricAvailable && !locked) onBiometric else null, keySize = key)
        Spacer(Modifier.height(if (compact) 8.dp else 24.dp))
    }
    }
}
