package com.bebo.dialer

import androidx.compose.foundation.layout.fillMaxSize

import androidx.compose.ui.draw.blur

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer

@Composable
fun Avatar(name: String, size: Dp = 44.dp, number: String? = null) {
    val accent = MaterialTheme.colorScheme.primary
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val photo by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, number, Prefs.mediaVersion) {
        value = if (number.isNullOrBlank()) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            Photos.best(ctx, number)
        }
    }
    // the frame is drawn around the circle, so it never covers the photo
    val inner = if (Prefs.frame != 0) size * FRAME_INNER else size
    Box(Modifier.size(size).avatarFrame(Prefs.frame, accent), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(inner).clip(CircleShape)
                .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.55f), accent))),
            contentAlignment = Alignment.Center
        ) {
            val p = photo
            if (p != null) androidx.compose.foundation.Image(p, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.matchParentSize())
            else Text(initials(name), color = Color.White, fontWeight = FontWeight.SemiBold,
                fontSize = (inner.value * 0.38f).sp)
        }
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
    val ripple = fx == 5
    val rainbow = fx == 6
    val sparkle = fx == 7
    val jelly = fx == 8
    val accent0 = MaterialTheme.colorScheme.primary
    var hue by remember { mutableFloatStateOf(0f) }
    val accent = if (rainbow) Color.hsv(hue, 0.85f, 1f) else accent0
    val glassOn = Prefs.glass && !onDark
    val neonOn = Prefs.neon && !onDark
    val minimal = Prefs.keyShape == 3 && !onDark

    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (bounce && pressed) 0.86f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "scale"
    )
    val sx by animateFloatAsState(if (jelly && pressed) 1.14f else 1f,
        spring(dampingRatio = 0.3f, stiffness = 500f), label = "sx")
    val sy by animateFloatAsState(if (jelly && pressed) 0.86f else 1f,
        spring(dampingRatio = 0.3f, stiffness = 500f), label = "sy")
    val glowAmt by animateFloatAsState(if ((glow || rainbow) && pressed) 1f else 0f, tween(if (pressed) 60 else 380), label = "glow")
    val waveAnim = remember { Animatable(1f) }
    val rippleAnim = remember { Animatable(1f) }
    val sparkAnim = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    val base = when {
        onDark -> Color.White.copy(alpha = 0.18f)
        glassOn -> Color.White.copy(alpha = 0.12f)
        minimal -> Color.Transparent
        Prefs.themeStyle == 3 -> Color(0xFF161616)
        neonOn -> Color.Black
        Prefs.themeStyle >= 4 -> Color.Black.copy(alpha = 0.3f)
        dark -> Color(0xFF333333)
        else -> Color(0xFFE5E5EA)
    }
    val fill = lerp(base, accent, glowAmt * 0.85f)
    val text = if (dark || onDark || glowAmt > 0.5f || Prefs.keyShape == 6) Color.White else Color.Black
    val ks = if (onDark) 0 else Prefs.keyShape
    val shape = when (ks) {
        1 -> RoundedCornerShape(26)
        2 -> RoundedCornerShape(12)
        4 -> RoundedCornerShape(50)
        7 -> HexShape
        else -> CircleShape
    }

    var m = (if (ks == 4) Modifier.size(width = size * 1.2f, height = size * 0.8f) else Modifier.size(size))
        .drawBehind {
            val p = waveAnim.value
            if (p < 1f) drawCircle(
                accent.copy(alpha = (1f - p) * 0.7f), radius = this.size.minDimension / 2 * (1f + p * 0.7f),
                style = Stroke(width = 3.dp.toPx() * (1f - p) + 1f)
            )
            if (glowAmt > 0f) drawCircle(accent.copy(alpha = glowAmt * 0.35f), radius = this.size.minDimension / 2 * 1.18f)
            val sp = sparkAnim.value
            if (sp < 1f) {
                val r0 = this.size.minDimension / 2
                for (k in 0 until 10) {
                    val ang = Math.toRadians(k * 36.0 + 18.0)
                    val d = r0 * (0.9f + sp * 0.75f)
                    drawCircle(
                        if (k % 2 == 0) accent else Color.White, radius = (1f - sp) * 4.dp.toPx() + 1f, alpha = 1f - sp,
                        center = center + Offset((kotlin.math.cos(ang) * d).toFloat(), (kotlin.math.sin(ang) * d).toFloat())
                    )
                }
            }
            if (neonOn && !Prefs.lite) drawCircle(accent.copy(alpha = 0.18f), radius = this.size.minDimension / 2 * 1.08f)
        }
        .scale(scale)
        .graphicsLayer { scaleX = sx; scaleY = sy }
    if (glassOn || neonOn) m = m.glass(shape, true)
    m = m.clip(shape)
    m = if (ks == 5)  // neon ring: no fill, glowing accent border
        m.border(2.dp, Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.4f))), shape).background(accent.copy(alpha = 0.08f + glowAmt * 0.6f))
    else if (ks == 6)  // gradient bubble filled with the accent color
        m.background(Brush.linearGradient(listOf(lerp(accent, Color.White, 0.25f + glowAmt * 0.3f), accent.copy(alpha = 0.75f))))
    else if (Prefs.outlinedKeys && !onDark && !glassOn)
        m.border(1.5.dp, accent, shape).background(accent.copy(alpha = glowAmt * 0.85f))
    else m.background(
        if (glassOn) Brush.verticalGradient(listOf(fill.copy(alpha = (fill.alpha + 0.08f).coerceAtMost(1f)), fill))
        else Brush.verticalGradient(listOf(fill, fill))
    )
    m = m.drawWithContent {
        drawContent()
        val rp = rippleAnim.value
        if (rp < 1f) drawCircle(accent.copy(alpha = (1f - rp) * 0.55f), radius = this.size.maxDimension * 0.75f * rp)
    }
    Box(
        m.combinedClickable(
            interactionSource = source, indication = if (fx == 0) LocalIndication.current else null,
            onClick = {
                if (wave) scope.launch { waveAnim.snapTo(0f); waveAnim.animateTo(1f, tween(520)) }
                if (ripple) scope.launch { rippleAnim.snapTo(0f); rippleAnim.animateTo(1f, tween(450)) }
                if (sparkle) scope.launch { sparkAnim.snapTo(0f); sparkAnim.animateTo(1f, tween(600)) }
                if (rainbow) hue = (hue + 47f) % 360f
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

/** Wrapping row of selectable chips (for lists too long for a segmented control). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun Chips(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
    ) {
        options.forEachIndexed { i, label ->
            val sel = i == selected
            Text(
                label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                color = if (sel) Color.White else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.glass(RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp))
                    .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}

/** A person's photo as a full-screen background: heavily blurred and darkened, so it never
 *  clashes with the sharp round photo and the text drawn on top of it. */
@androidx.compose.runtime.Composable
fun BlurredPhoto(img: androidx.compose.ui.graphics.ImageBitmap) {
    androidx.compose.foundation.Image(img, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        modifier = Modifier.fillMaxSize().blur(40.dp).graphicsLayer { scaleX = 1.15f; scaleY = 1.15f })
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(
        listOf(Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.7f)))))
}

/** Six-sided key shape. */
val HexShape = androidx.compose.foundation.shape.GenericShape { sz, _ ->
    val w = sz.width; val h = sz.height
    moveTo(w * 0.25f, h * 0.06f); lineTo(w * 0.75f, h * 0.06f); lineTo(w, h * 0.5f)
    lineTo(w * 0.75f, h * 0.94f); lineTo(w * 0.25f, h * 0.94f); lineTo(0f, h * 0.5f); close()
}
