package com.authhub.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.authhub.app.ui.components.ShieldLogo
import com.authhub.app.ui.theme.Hub
import kotlinx.coroutines.launch

private data class Slide(val icon: ImageVector?, val title: String, val body: String)

private val slides = listOf(
    Slide(null, "Welcome to AUTH HUB", "One place for your two-factor codes, passkeys and sign-ins across every project."),
    Slide(Icons.Filled.CloudOff, "Works offline", "Codes are generated on this device every 30 seconds. No network needed."),
    Slide(Icons.Filled.Key, "Keys never leave the vault", "Secrets are encrypted with a hardware-backed Android Keystore key."),
    Slide(Icons.Filled.Lock, "Locked by you", "Protect the app with a PIN and, if you like, your fingerprint or face."),
)

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val pager = rememberPagerState { slides.size }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(Hub.Black).safeDrawingPadding().padding(24.dp).testTag("onboarding")) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDone) { Text("Skip") }
        }
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            val s = slides[page]
            val scale by animateFloatAsState(if (pager.currentPage == page) 1f else 0.85f, label = "slide")
            Column(Modifier.fillMaxSize().scale(scale), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                if (s.icon == null) ShieldLogo(110.dp) else Box(Modifier.size(110.dp).background(Hub.SurfaceHigh, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(s.icon, null, tint = Hub.Cyan, modifier = Modifier.size(56.dp))
                }
                Spacer(Modifier.height(36.dp))
                Text(s.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(s.body, style = MaterialTheme.typography.bodyLarge, color = Hub.Muted, textAlign = TextAlign.Center)
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
            repeat(slides.size) { i ->
                val w by animateFloatAsState(if (i == pager.currentPage) 24f else 8f, label = "dot")
                Box(Modifier.padding(4.dp).height(8.dp).width(w.dp).background(if (i == pager.currentPage) Hub.Electric else Hub.Outline, CircleShape))
            }
        }
        val last = pager.currentPage == slides.lastIndex
        Button(onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(if (last) "Set up my PIN" else "Next") }
    }
}
