package com.authhub.app.ui.screens

import android.Manifest
import android.content.Intent
import androidx.core.net.toUri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.authhub.app.BuildConfig
import com.authhub.app.auth.LoginAlertWorker
import com.authhub.app.security.BackupException
import com.authhub.app.ui.LocalContainer
import com.authhub.app.ui.LocalHubActions
import com.authhub.app.ui.components.HubCard
import com.authhub.app.ui.components.SectionTitle
import com.authhub.app.ui.theme.Hub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onChangePin: () -> Unit, onSessions: () -> Unit, biometricAvailable: Boolean) {
    val c = LocalContainer.current
    val hub = LocalHubActions.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    val authState by c.auth.state.collectAsState()
    var biometric by remember { mutableStateOf(c.settings.biometricEnabled && biometricAvailable) }
    var alerts by remember { mutableStateOf(c.settings.loginAlerts) }
    var hideCodes by remember { mutableStateOf(c.settings.hideCodes) }
    var autoLock by remember { androidx.compose.runtime.mutableIntStateOf(c.settings.autoLockSeconds) }
    var chooseLock by remember { mutableStateOf(false) }
    var passwordFor by remember { mutableStateOf<String?>(null) }  // "export" | "import"
    var pendingImport by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var exportText by remember { mutableStateOf<String?>(null) }
    val createDoc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val text = exportText; exportText = null
        if (uri != null && text != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }.isSuccess }
            snack.showSnackbar(if (ok) "Encrypted backup saved" else "Could not save the backup")
        }
    }
    val openDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() } }.getOrNull() }
            if (text == null || text.size > 2_000_000) snack.showSnackbar("Could not read that file") else { pendingImport = text.decodeToString(); passwordFor = "import" }
        }
    }

    Scaffold(containerColor = Hub.Black, snackbarHost = { SnackbarHost(snack) }, topBar = {
        TopAppBar(title = { Text("Settings") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Hub.Black))
    }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()).testTag("settings")) {
            SectionTitle("AUTH HUB account")
            HubCard {
                if (authState.isAuthorized) {
                    Text("Signed in as ${c.auth.userName() ?: "your account"}", color = Hub.Text)
                    Text(c.auth.issuer, color = Hub.Muted)
                    Row(Icons.Filled.Devices, "Devices & sessions", "See where you're signed in and sign out remotely") { onSessions() }
                    Row(Icons.Filled.Key, "Add a passkey", "Sign in with your fingerprint or screen lock instead of a password") { hub.runAction("webauthn-register-passwordless") }
                    Row(Icons.Filled.VerifiedUser, "Set up authenticator codes", "Protect your hub account with a TOTP second factor") { hub.runAction("CONFIGURE_TOTP") }
                    Row(Icons.Filled.Restore, "Recovery codes", "Generate one-time codes for when you lose this device") { hub.runAction("CONFIGURE_RECOVERY_AUTHN_CODES") }
                    Row(Icons.Filled.Password, "Change password", null) { hub.runAction("UPDATE_PASSWORD") }
                    Row(Icons.Filled.ManageAccounts, "Account console", "Profile, linked apps and full security settings") {
                        CustomTabsIntent.Builder().build().launchUrl(ctx, c.auth.accountConsoleUrl().toUri())
                    }
                    ToggleRow(Icons.Filled.NotificationsActive, "New sign-in alerts", "Notify me when my account signs in somewhere new", alerts) { on ->
                        alerts = on; c.settings.loginAlerts = on
                        if (on) {
                            if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            LoginAlertWorker.schedule(ctx)
                        } else LoginAlertWorker.cancel(ctx)
                    }
                    Row(Icons.AutoMirrored.Filled.Logout, "Sign out", null, danger = true) { confirmSignOut = true }
                } else {
                    Text("Sign in to manage passkeys, recovery codes and devices for every app that uses AUTH HUB.", color = Hub.Muted)
                    Row(Icons.AutoMirrored.Filled.Login, "Sign in with AUTH HUB", c.auth.issuer) { hub.runAction(null) }
                }
            }

            SectionTitle("App security")
            HubCard {
                if (biometricAvailable) ToggleRow(Icons.Filled.Fingerprint, "Unlock with biometrics", "Strong (Class 3) biometrics only", biometric) { on ->
                    if (on) hub.enrollBiometric { ok -> biometric = ok; c.settings.biometricEnabled = ok }
                    else { biometric = false; c.settings.biometricEnabled = false }
                } else Text("Biometric unlock is unavailable: no strong biometric is enrolled on this device.", color = Hub.Muted)
                Row(Icons.Filled.Pin, "Change PIN", null) { onChangePin() }
                Row(Icons.Filled.Timer, "Auto-lock", lockLabel(autoLock)) { chooseLock = true }
                ToggleRow(Icons.Filled.VisibilityOff, "Hide codes", "Tap an account to reveal its code", hideCodes) { hideCodes = it; c.settings.hideCodes = it }
            }

            SectionTitle("Backup & restore")
            HubCard {
                Text("Backups are encrypted with your password (PBKDF2-SHA256, 600,000 rounds + AES-256-GCM). Without the password they cannot be opened.", color = Hub.Muted)
                Row(Icons.Filled.Upload, "Export encrypted backup", null) { passwordFor = "export" }
                Row(Icons.Filled.Download, "Import backup", "Accounts are merged; duplicates are skipped") { openDoc.launch(arrayOf("*/*")) }
            }

            SectionTitle("About")
            HubCard {
                Text("AUTH HUB ${BuildConfig.VERSION_NAME}", color = Hub.Text)
                Text("TOTP: RFC 6238 · Sign-in: OAuth 2.0 + PKCE / OpenID Connect", color = Hub.Muted)
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (busy) AlertDialog(onDismissRequest = {}, confirmButton = {}, title = { Text("Working…") }, text = { CircularProgressIndicator() })

    if (chooseLock) AlertDialog(onDismissRequest = { chooseLock = false }, confirmButton = { TextButton(onClick = { chooseLock = false }) { Text("Done") } },
        title = { Text("Lock after leaving the app") }, text = {
            Column { listOf(0, 30, 60, 300).forEach { s ->
                ListItem(headlineContent = { Text(lockLabel(s)) }, leadingContent = { RadioButton(autoLock == s, null) },
                    modifier = Modifier.clickable { autoLock = s; c.settings.autoLockSeconds = s }, colors = ListItemDefaults.colors(containerColor = Hub.Surface))
            } }
        })

    passwordFor?.let { mode ->
        PasswordDialog(confirm = mode == "export", onDismiss = { passwordFor = null; pendingImport = null }) { pw ->
            passwordFor = null; busy = true
            scope.launch {
                try {
                    if (mode == "export") {
                        exportText = withContext(Dispatchers.Default) { c.vault.exportBackup(pw) }
                        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                        busy = false
                        createDoc.launch("authhub-backup-$stamp.ahb")
                    } else {
                        val (added, skipped) = withContext(Dispatchers.Default) { c.vault.importBackup(pendingImport!!, pw) }
                        busy = false; pendingImport = null
                        snack.showSnackbar("Imported $added account(s), skipped $skipped")
                    }
                } catch (e: BackupException) { busy = false; snack.showSnackbar(e.message ?: "Import failed") }
                catch (e: Exception) { busy = false; snack.showSnackbar("Operation failed") }
                finally { pw.fill('\u0000') }
            }
        }
    }

    if (confirmSignOut) AlertDialog(onDismissRequest = { confirmSignOut = false },
        title = { Text("Sign out of AUTH HUB?") }, text = { Text("Your authenticator codes stay on this device. Your sign-in token will be revoked.") },
        confirmButton = { TextButton(onClick = { confirmSignOut = false; scope.launch { c.auth.signOut(); LoginAlertWorker.cancel(ctx); c.settings.knownSessionIds = emptySet() } }) { Text("Sign out", color = Hub.Warning) } },
        dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } })
}

private fun lockLabel(s: Int) = when (s) { 0 -> "Immediately"; 30 -> "After 30 seconds"; 60 -> "After 1 minute"; else -> "After ${s / 60} minutes" }

@Composable
private fun Row(icon: ImageVector, title: String, subtitle: String?, danger: Boolean = false, onClick: () -> Unit) {
    ListItem(headlineContent = { Text(title, color = if (danger) Hub.Warning else Hub.Text) },
        supportingContent = subtitle?.let { { Text(it, color = Hub.Muted) } },
        leadingContent = { Icon(icon, null, tint = if (danger) Hub.Warning else Hub.Cyan) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick))
}

@Composable
private fun ToggleRow(icon: ImageVector, title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(headlineContent = { Text(title) }, supportingContent = subtitle?.let { { Text(it, color = Hub.Muted) } },
        leadingContent = { Icon(icon, null, tint = Hub.Cyan) }, trailingContent = { Switch(checked, onChange) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = Modifier.clickable { onChange(!checked) })
}

@Composable
fun PasswordDialog(confirm: Boolean, onDismiss: () -> Unit, onOk: (CharArray) -> Unit) {
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    val err = when {
        confirm && p1.isNotEmpty() && p1.length < 12 -> "Use at least 12 characters"
        confirm && p2.isNotEmpty() && p1 != p2 -> "Passwords do not match"
        else -> null
    }
    val ok = p1.isNotEmpty() && (!confirm || (p1.length >= 12 && p1 == p2))
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (confirm) "Protect your backup" else "Backup password") },
        text = {
            Column {
                OutlinedTextField(p1, { p1 = it }, label = { Text("Password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.testTag("backup_pw1"))
                if (confirm) OutlinedTextField(p2, { p2 = it }, label = { Text("Confirm password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.testTag("backup_pw2"))
                err?.let { Text(it, color = Hub.Warning) }
                if (confirm) Text("If you forget this password the backup cannot be recovered.", color = Hub.Muted)
            }
        },
        confirmButton = { TextButton(enabled = ok, onClick = { onOk(p1.toCharArray()) }) { Text(if (confirm) "Export" else "Import") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}
