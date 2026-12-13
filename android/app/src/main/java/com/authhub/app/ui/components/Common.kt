package com.authhub.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.authhub.app.ui.theme.Hub

@Composable
fun HubCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(listOf(Hub.SurfaceHigh, Hub.Surface)))
            .border(1.dp, Hub.Outline, RoundedCornerShape(20.dp)).padding(16.dp),
        content = content,
    )
}

@Composable
fun ShieldLogo(size: Dp = 72.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size / 3.5f))
            .background(Brush.linearGradient(listOf(Hub.Electric, Hub.Cyan))),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Filled.Shield, contentDescription = null, tint = Hub.Black, modifier = Modifier.size(size * 0.55f)) }
}

@Composable
fun SectionTitle(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = Hub.Cyan, modifier = Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp))
}

fun formatCode(code: String): String = when (code.length) {
    6 -> code.substring(0, 3) + " " + code.substring(3)
    8 -> code.substring(0, 4) + " " + code.substring(4)
    else -> code
}
