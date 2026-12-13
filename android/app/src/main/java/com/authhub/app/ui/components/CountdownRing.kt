package com.authhub.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.authhub.app.ui.theme.Hub

/** Smooth countdown ring; [progress] is the fraction of the period remaining (1 → 0). */
@Composable
fun CountdownRing(progress: Float, secondsLeft: Int, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val urgent = secondsLeft <= 5
    val color by animateColorAsState(if (urgent) Hub.Warning else Hub.Electric, tween(400), label = "ring")
    Box(modifier.size(size).semantics { contentDescription = "$secondsLeft seconds left" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = 4.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(Hub.Outline, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            val brush = if (urgent) Brush.sweepGradient(listOf(color, color)) else Brush.sweepGradient(listOf(Hub.Cyan, Hub.Electric, Hub.Cyan))
            drawArc(brush, -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Text("$secondsLeft", color = color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
