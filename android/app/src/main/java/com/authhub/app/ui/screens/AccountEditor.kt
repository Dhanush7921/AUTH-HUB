package com.authhub.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.authhub.app.core.OtpAccount
import com.authhub.app.core.OtpAlgorithm
import com.authhub.app.ui.LocalContainer
import com.authhub.app.ui.components.SectionTitle
import com.authhub.app.ui.theme.Hub

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountEditorScreen(editId: String?, onBack: () -> Unit, onSaved: () -> Unit) {
    val c = LocalContainer.current
    val existing = remember(editId) { editId?.let { c.vault.get(it) } }
    var issuer by remember { mutableStateOf(existing?.issuer ?: "") }
    var label by remember { mutableStateOf(existing?.label ?: "") }
    var secret by remember { mutableStateOf(existing?.secret ?: "") }
    var showSecret by remember { mutableStateOf(false) }
    var algorithm by remember { mutableStateOf(existing?.algorithm ?: OtpAlgorithm.SHA1) }
    var digits by remember { mutableIntStateOf(existing?.digits ?: 6) }
    var period by remember { mutableStateOf((existing?.period ?: 30).toString()) }
    var advanced by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Scaffold(containerColor = Hub.Black, topBar = {
        TopAppBar(title = { Text(if (existing == null) "Enter setup key" else "Edit account") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Hub.Black))
    }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(issuer, { issuer = it.take(OtpAccount.MAX_FIELD) }, Modifier.fillMaxWidth().testTag("field_issuer"), label = { Text("Service (issuer)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            OutlinedTextField(label, { label = it.take(OtpAccount.MAX_FIELD) }, Modifier.fillMaxWidth().testTag("field_label"), label = { Text("Account (e.g. email)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
            if (existing == null) {
                OutlinedTextField(secret, { secret = it.take(256) }, Modifier.fillMaxWidth().testTag("field_secret"), label = { Text("Secret key") }, singleLine = true,
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    trailingIcon = { IconButton(onClick = { showSecret = !showSecret }) { Icon(if (showSecret) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, if (showSecret) "Hide secret" else "Show secret") } })
                TextButton(onClick = { advanced = !advanced }) { Text(if (advanced) "Hide advanced options" else "Advanced options") }
                if (advanced) {
                    SectionTitle("Algorithm")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { OtpAlgorithm.entries.forEach { a -> FilterChip(algorithm == a, { algorithm = a }, { Text(a.uriName) }) } }
                    SectionTitle("Digits")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(6, 7, 8).forEach { d -> FilterChip(digits == d, { digits = d }, { Text("$d") }) } }
                    OutlinedTextField(period, { period = it.filter(Char::isDigit).take(3) }, Modifier.fillMaxWidth(), label = { Text("Period (seconds)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            }
            error?.let { Text(it, color = Hub.Warning, modifier = Modifier.testTag("editor_error")) }
            Spacer(Modifier.height(8.dp))
            Button(onClick = {
                error = null
                try {
                    if (existing != null) {
                        val updated = OtpAccount.create(issuer, label, existing.secret, existing.algorithm, existing.digits, existing.period, existing.id)
                        c.vault.update(updated.copy(createdAt = existing.createdAt)); onSaved()
                    } else {
                        val acc = OtpAccount.create(issuer, label, secret, algorithm, digits, period.toIntOrNull() ?: 0)
                        if (c.vault.add(acc)) onSaved() else error = "This account is already in AUTH HUB"
                    }
                } catch (e: IllegalArgumentException) { error = e.message }
            }, modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save")) { Text("Save") }
        }
    }
}
