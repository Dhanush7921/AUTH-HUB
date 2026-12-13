package com.authhub.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.authhub.app.ui.theme.Hub

@Composable
fun PinDots(length: Int, max: Int = 6, error: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.semantics { contentDescription = "$length digits entered" }) {
        repeat(maxOf(max, length)) { i ->
            val filled = i < length
            val c by animateColorAsState(if (error) Hub.Warning else if (filled) Hub.Electric else Hub.Black, label = "dot")
            Box(Modifier.size(14.dp).background(c, CircleShape).border(1.5.dp, if (error) Hub.Warning else Hub.Electric, CircleShape))
        }
    }
}

@Composable
fun PinPad(enabled: Boolean, onDigit: (Char) -> Unit, onDelete: () -> Unit, onBiometric: (() -> Unit)? = null, keySize: Dp = 72.dp) {
    val rows = listOf("123", "456", "789")
    Column(verticalArrangement = Arrangement.spacedBy(keySize / 6), horizontalAlignment = Alignment.CenterHorizontally) {
        rows.forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) { r.forEach { Key(it, enabled, onDigit, keySize) } } }
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBiometric != null) {
                FilledTonalIconButton(onClick = onBiometric, modifier = Modifier.size(keySize)) {
                    Icon(Icons.Filled.Fingerprint, contentDescription = "Unlock with biometrics", tint = Hub.Cyan, modifier = Modifier.size(32.dp))
                }
            } else Spacer(Modifier.width(keySize))
            Key('0', enabled, onDigit, keySize)
            FilledTonalIconButton(onClick = onDelete, enabled = enabled, modifier = Modifier.size(keySize),
                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Hub.Black)) {
                Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Delete digit")
            }
        }
    }
}

@Composable
private fun Key(c: Char, enabled: Boolean, onDigit: (Char) -> Unit, size: Dp) {
    TextButton(onClick = { onDigit(c) }, enabled = enabled, shape = CircleShape,
        modifier = Modifier.size(size).border(1.dp, Hub.Outline, CircleShape)) {
        Text(c.toString(), fontSize = (size.value * 0.36f).sp, color = Hub.Text)
    }
}
