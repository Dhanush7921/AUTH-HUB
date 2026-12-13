package com.authhub.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.authhub.app.core.OtpAccount
import com.authhub.app.core.Totp
import com.authhub.app.ui.LocalContainer
import com.authhub.app.ui.components.CountdownRing
import com.authhub.app.ui.components.HubCard
import com.authhub.app.ui.components.ShieldLogo
import com.authhub.app.ui.components.formatCode
import com.authhub.app.ui.components.rememberNow
import com.authhub.app.ui.theme.CodeStyle
import com.authhub.app.ui.theme.Hub
import com.authhub.app.util.SecureClipboard
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onScan: () -> Unit, onManual: () -> Unit, onEdit: (String) -> Unit, onSettings: () -> Unit) {
    val c = LocalContainer.current
    val ctx = LocalContext.current
    val accounts by c.vault.accounts.collectAsState()
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<OtpAccount?>(null) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val now by rememberNow()
    val filtered = accounts.filter { query.isBlank() || it.issuer.contains(query, true) || it.label.contains(query, true) }

    Scaffold(
        containerColor = Hub.Black,
        topBar = {
            TopAppBar(
                title = { Row(verticalAlignment = Alignment.CenterVertically) { ShieldLogo(28.dp); Spacer(Modifier.width(10.dp)); Text("AUTH HUB") } },
                actions = {
                    IconButton(onClick = { searching = !searching; if (!searching) query = "" }) { Icon(Icons.Filled.Search, "Search accounts") }
                    IconButton(onClick = { c.lock.lock() }) { Icon(Icons.Filled.Lock, "Lock now") }
                    IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "Settings") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Hub.Black),
            )
        },
        floatingActionButton = {
            if (accounts.isNotEmpty()) ExtendedFloatingActionButton(onClick = { showAdd = true }, icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Add account") },
                containerColor = Hub.Electric, contentColor = Hub.Black, modifier = Modifier.testTag("fab_add"))
        },
        snackbarHost = { SnackbarHost(snack) },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (searching) OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), singleLine = true,
                placeholder = { Text("Search issuer or account") }, leadingIcon = { Icon(Icons.Filled.Search, null) })
            if (accounts.isEmpty()) EmptyState(onScan, onManual)
            else LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.testTag("account_list")) {
                items(filtered, key = { it.id }) { a ->
                    AccountRow(a, now, c.settings.hideCodes,
                        onCopy = { code ->
                            SecureClipboard.copy(ctx, "${a.issuer} code", code)
                            scope.launch { snack.showSnackbar("Code copied. Clipboard clears in 30 s.") }
                        },
                        onEdit = { onEdit(a.id) }, onDelete = { confirmDelete = a },
                        onUp = { c.vault.move(a.id, -1) }, onDown = { c.vault.move(a.id, 1) })
                }
                if (filtered.isEmpty()) item { Text("No accounts match \"$query\"", color = Hub.Muted, modifier = Modifier.fillMaxWidth().padding(32.dp), textAlign = TextAlign.Center) }
            }
        }
    }
    if (showAdd) ModalBottomSheet(onDismissRequest = { showAdd = false }, containerColor = Hub.Surface) {
        ListItem(headlineContent = { Text("Scan QR code") }, supportingContent = { Text("Point the camera at the setup code") },
            leadingContent = { Icon(Icons.Filled.QrCodeScanner, null, tint = Hub.Cyan) },
            modifier = Modifier.combinedClickable(onClick = { showAdd = false; onScan() }).testTag("add_scan"))
        ListItem(headlineContent = { Text("Enter setup key") }, supportingContent = { Text("Type the secret key manually") },
            leadingContent = { Icon(Icons.Filled.Keyboard, null, tint = Hub.Cyan) },
            modifier = Modifier.combinedClickable(onClick = { showAdd = false; onManual() }).testTag("add_manual"))
        Spacer(Modifier.height(32.dp))
    }
    confirmDelete?.let { a ->
        AlertDialog(onDismissRequest = { confirmDelete = null },
            title = { Text("Remove ${a.issuer.ifBlank { a.label }}?") },
            text = { Text("You will no longer get codes for this account. Make sure 2-step verification is turned off on the service or you have another way to sign in.") },
            confirmButton = { TextButton(onClick = { c.vault.delete(a.id); confirmDelete = null }) { Text("Remove", color = Hub.Warning) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } })
    }
}

@Composable
private fun EmptyState(onScan: () -> Unit, onManual: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        ShieldLogo(96.dp); Spacer(Modifier.height(24.dp))
        Text("No accounts yet", style = MaterialTheme.typography.titleLarge); Spacer(Modifier.height(8.dp))
        Text("Add an account by scanning the QR code a service shows when you turn on 2-step verification.", color = Hub.Muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        androidx.compose.material3.Button(onClick = onScan) { Icon(Icons.Filled.QrCodeScanner, null); Spacer(Modifier.width(8.dp)); Text("Scan QR code") }
        TextButton(onClick = onManual) { Text("Enter a setup key instead") }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AccountRow(a: OtpAccount, now: Long, hide: Boolean, onCopy: (String) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, onUp: () -> Unit, onDown: () -> Unit) {
    val counter = Totp.counterAt(now, a.period)
    val code = remember(a.id, a.secret, counter) { a.code(now) }
    var menu by remember { mutableStateOf(false) }
    var reveal by remember { mutableStateOf(false) }
    val secs = Totp.secondsRemaining(now, a.period)
    val shown = if (hide && !reveal) "••• •••" else formatCode(code)
    HubCard(Modifier.combinedClickable(onClick = { if (hide && !reveal) reveal = true else onCopy(code) }, onLongClick = { menu = true })
        .semantics(mergeDescendants = true) { contentDescription = "${a.issuer} ${a.label}. Tap to copy code." }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(a.issuer.ifBlank { a.label }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (a.issuer.isNotBlank()) Text(a.label, style = MaterialTheme.typography.bodySmall, color = Hub.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                AnimatedContent(shown, transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) }, label = "code") { t ->
                    Text(t, style = CodeStyle, color = if (secs <= 5) Hub.Warning else Hub.Text, modifier = Modifier.testTag("code_${a.id}"))
                }
            }
            CountdownRing(Totp.progressRemaining(now, a.period), secs)
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More options for ${a.issuer}") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("Edit") }, leadingIcon = { Icon(Icons.Filled.Edit, null) }, onClick = { menu = false; onEdit() })
                    DropdownMenuItem(text = { Text("Move up") }, leadingIcon = { Icon(Icons.Filled.ArrowUpward, null) }, onClick = { menu = false; onUp() })
                    DropdownMenuItem(text = { Text("Move down") }, leadingIcon = { Icon(Icons.Filled.ArrowDownward, null) }, onClick = { menu = false; onDown() })
                    DropdownMenuItem(text = { Text("Remove", color = Hub.Warning) }, leadingIcon = { Icon(Icons.Filled.Delete, null, tint = Hub.Warning) }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}
