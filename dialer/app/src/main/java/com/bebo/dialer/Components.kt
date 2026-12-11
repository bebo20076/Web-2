package com.bebo.dialer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.launch

@Composable
fun Avatar(name: String, size: Dp = 44.dp) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.55f), accent))),
        contentAlignment = Alignment.Center
    ) {
        Text(initials(name), color = Color.White, fontWeight = FontWeight.SemiBold,
            fontSize = (size.value * 0.38f).sp)
    }
}

/** iOS-style round keypad key with press effects (bounce / glow / wave) and glass look. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeyButton(
    digit: String, letters: String, dark: Boolean, onDark: Boolean = false,
    size: Dp = 78.dp, onLong: (() -> Unit)? = null, onClick: () -> Unit,
) {
    val fx = Prefs.keyEffect
    val bounce = fx == 1 || fx == 4
    val glow = fx == 2 || fx == 4
    val wave = fx == 3 || fx == 4
    val accent = MaterialTheme.colorScheme.primary
    val glassOn = Prefs.glass && !onDark
    val neonOn = Prefs.neon && !onDark
    val minimal = Prefs.keyShape == 3 && !onDark

    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (bounce && pressed) 0.86f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "scale"
    )
    val glowAmt by animateFloatAsState(if (glow && pressed) 1f else 0f, tween(if (pressed) 60 else 380), label = "glow")
    val waveAnim = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    val base = when {
        onDark -> Color.White.copy(alpha = 0.18f)
        glassOn -> Color.White.copy(alpha = 0.12f)
        minimal -> Color.Transparent
        Prefs.themeStyle == 3 -> Color(0xFF161616)
        neonOn -> Color.Black
        Prefs.themeStyle == 4 -> Color.Black.copy(alpha = 0.3f)
        dark -> Color(0xFF333333)
        else -> Color(0xFFE5E5EA)
    }
    val fill = lerp(base, accent, glowAmt * 0.85f)
    val text = if (dark || onDark || glowAmt > 0.5f) Color.White else Color.Black
    val shape = when (Prefs.keyShape) {
        1 -> RoundedCornerShape(26)
        2 -> RoundedCornerShape(12)
        else -> CircleShape
    }

    var m = Modifier.size(size)
        .drawBehind {
            val p = waveAnim.value
            if (p < 1f) drawCircle(
                accent.copy(alpha = (1f - p) * 0.7f), radius = this.size.minDimension / 2 * (1f + p * 0.7f),
                style = Stroke(width = 3.dp.toPx() * (1f - p) + 1f)
            )
            if (glowAmt > 0f) drawCircle(accent.copy(alpha = glowAmt * 0.35f), radius = this.size.minDimension / 2 * 1.18f)
            if (neonOn && !Prefs.lite) drawCircle(accent.copy(alpha = 0.18f), radius = this.size.minDimension / 2 * 1.08f)
        }
        .scale(scale)
    if (glassOn || neonOn) m = m.glass(shape, true)
    m = m.clip(shape)
    m = if (Prefs.outlinedKeys && !onDark && !glassOn)
        m.border(1.5.dp, accent, shape).background(accent.copy(alpha = glowAmt * 0.85f))
    else m.background(
        if (glassOn) Brush.verticalGradient(listOf(fill.copy(alpha = (fill.alpha + 0.08f).coerceAtMost(1f)), fill))
        else Brush.verticalGradient(listOf(fill, fill))
    )
    Box(
        m.combinedClickable(
            interactionSource = source, indication = if (fx == 0) LocalIndication.current else null,
            onClick = {
                if (wave) scope.launch { waveAnim.snapTo(0f); waveAnim.animateTo(1f, tween(520)) }
                onClick()
            },
            onLongClick = onLong
        ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(digit, color = text, fontSize = 34.sp, fontWeight = FontWeight.Normal)
            if (Prefs.showLetters && letters.isNotEmpty())
                Text(letters, color = text, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        }
    }
}

val Keys = listOf(
    "1" to "", "2" to "ABC", "3" to "DEF",
    "4" to "GHI", "5" to "JKL", "6" to "MNO",
    "7" to "PQRS", "8" to "TUV", "9" to "WXYZ",
    "*" to "", "0" to "+", "#" to "",
)
