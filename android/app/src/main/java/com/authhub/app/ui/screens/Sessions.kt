package com.authhub.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.authhub.app.auth.HubSession
import com.authhub.app.ui.LocalContainer
import com.authhub.app.ui.components.HubCard
import com.authhub.app.ui.theme.Hub
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionsScreen(onBack: () -> Unit) {
    val c = LocalContainer.current
    val scope = rememberCoroutineScope()
    var sessions by remember { mutableStateOf<List<HubSession>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf<HubSession?>(null) }
    var confirmAll by remember { mutableStateOf(false) }

    LaunchedEffect(reload) {
        error = null
        runCatching { c.auth.sessions() }.onSuccess { sessions = it; c.settings.knownSessionIds = it.map { s -> s.id }.toSet() }
            .onFailure { error = it.message ?: "Could not load sessions" }
    }
    fun act(block: suspend () -> Unit) = scope.launch { runCatching { block() }.onFailure { error = it.message }; reload++ }

    Scaffold(containerColor = Hub.Black, topBar = {
        TopAppBar(title = { Text("Devices & sessions") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = { IconButton(onClick = { reload++ }) { Icon(Icons.Filled.Refresh, "Refresh") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Hub.Black))
    }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            val list = sessions
            when {
                error != null && list == null -> Text(error!!, color = Hub.Warning, modifier = Modifier.padding(24.dp))
                list == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                else -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    error?.let { item { Text(it, color = Hub.Warning) } }
                    items(list, key = { it.id }) { s -> SessionCard(s) { confirm = s } }
                    if (list.count { !it.current } > 0) item {
                        OutlinedButton(onClick = { confirmAll = true }, modifier = Modifier.fillMaxWidth()) { Text("Sign out all other sessions", color = Hub.Warning) }
                    }
                }
            }
        }
    }
    confirm?.let { s ->
        AlertDialog(onDismissRequest = { confirm = null }, title = { Text("Sign out this session?") },
            text = { Text("${s.browser} on ${s.os.trim()} (${s.ipAddress}) will be signed out immediately and its tokens revoked.") },
            confirmButton = { TextButton(onClick = { confirm = null; act { c.auth.revokeSession(s.id) } }) { Text("Sign out", color = Hub.Warning) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } })
    }
    if (confirmAll) AlertDialog(onDismissRequest = { confirmAll = false }, title = { Text("Sign out everywhere else?") },
        text = { Text("Every session except this one will be signed out.") },
        confirmButton = { TextButton(onClick = { confirmAll = false; act { c.auth.revokeOtherSessions() } }) { Text("Sign out others", color = Hub.Warning) } },
        dismissButton = { TextButton(onClick = { confirmAll = false }) { Text("Cancel") } })
}

@Composable
private fun SessionCard(s: HubSession, onRevoke: () -> Unit) {
    val fmt = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    HubCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (s.os.contains("Android", true) || s.os.contains("iOS", true)) Icons.Filled.PhoneAndroid else Icons.Filled.Computer, null, tint = Hub.Cyan)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("${s.browser.ifBlank { "Unknown browser" }} · ${s.os.trim().ifBlank { "Unknown OS" }}", style = MaterialTheme.typography.titleSmall)
                Text("IP ${s.ipAddress} · last active ${fmt.format(Date(s.lastAccess * 1000))}", color = Hub.Muted, style = MaterialTheme.typography.bodySmall)
                if (s.clients.isNotEmpty()) Text("Apps: ${s.clients.joinToString()}", color = Hub.Muted, style = MaterialTheme.typography.bodySmall)
                if (s.current) Text("This session", color = Hub.Success, style = MaterialTheme.typography.labelMedium)
            }
            if (!s.current) Button(onClick = onRevoke, colors = ButtonDefaults.buttonColors(containerColor = Hub.SurfaceHigh, contentColor = Hub.Warning)) { Text("Sign out") }
        }
    }
}
