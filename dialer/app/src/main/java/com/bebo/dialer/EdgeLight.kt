package com.bebo.dialer

import android.graphics.Matrix
import android.graphics.SweepGradient
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb

val EdgeColors = listOf(Color.Unspecified) + Accents + listOf(Color.White)

/** Color used by the edge light (Unspecified = follow accent). */
fun edgeColor(): Color = if (Prefs.edgeColor == -1) Color(Prefs.edgeCustom) else EdgeColors.getOrNull(Prefs.edgeColor)?.takeIf { it != Color.Unspecified } ?: Accents[Prefs.accent]

/**
 * Light running around the screen edges while a call rings.
 * Styles: 1 rainbow, 2 pulse, 3 comet, 4 neon (two colours chasing), 5 fire, 6 ocean,
 * 7 heartbeat, 8 sparkle (dots running round), 9 party (three rainbow comets).
 * [scaleDp] lets the settings preview draw a smaller copy with the same proportions.
 */
@Composable
fun EdgeLight(modifier: Modifier = Modifier.fillMaxSize(), style: Int = Prefs.edgeStyle, scale: Float = 1f) {
    if (style == 0 || Prefs.lite) return
    val t = rememberInfiniteTransition(label = "edge")
    val dur = (3000 / Prefs.edgeSpeed.coerceAtLeast(0.2f)).toInt()
    val phase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(dur, easing = LinearEasing)), label = "phase")
    val breathe by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(dur / 3), RepeatMode.Reverse), label = "breathe")
    val color = edgeColor()

    Canvas(modifier) {
        val w = Prefs.edgeWidth * density * scale
        val r = Prefs.edgeRadius * density * scale
        val inset = w / 2
        val path = Path().apply {
            val d = density * scale
            addRoundRect(RoundRect(inset + Prefs.edgeL * d, inset + Prefs.edgeT * d,
                size.width - inset - Prefs.edgeRt * d, size.height - inset - Prefs.edgeB * d, CornerRadius(r, r)))
        }
        when (style) {
            1 -> { // rainbow sweep spinning around the frame
                val cx = size.width / 2; val cy = size.height / 2
                val cols = intArrayOf(
                    0xFFFF3B30.toInt(), 0xFFFF9500.toInt(), 0xFFFFCC00.toInt(), 0xFF34C759.toInt(),
                    0xFF5AC8FA.toInt(), 0xFF007AFF.toInt(), 0xFFAF52DE.toInt(), 0xFFFF3B30.toInt()
                )
                val shader = SweepGradient(cx, cy, cols, null).apply {
                    setLocalMatrix(Matrix().apply { setRotate(phase * 360f, cx, cy) })
                }
                glowStroke(path, ShaderBrush(shader), w, 1f)
            }
            2 -> glowStroke(path, Brush.linearGradient(listOf(color, color)), w, breathe)
            3 -> comet(path, color, w, phase, listOf(0f))
            4 -> {
                val c2 = Color(0xFFFF2D55).takeIf { color.toArgb() != it.toArgb() } ?: Color(0xFF5AC8FA)
                comet(path, color, w, phase, listOf(0f))
                comet(path, c2, w, phase, listOf(0.5f))
            }
            5 -> { // fire: warm sweep with a flicker
                val cx = size.width / 2; val cy = size.height
                val cols = intArrayOf(0xFFFF2400.toInt(), 0xFFFF7A00.toInt(), 0xFFFFD000.toInt(), 0xFFFF4500.toInt(), 0xFFFF2400.toInt())
                val shader = SweepGradient(cx, cy, cols, null).apply { setLocalMatrix(Matrix().apply { setRotate(phase * 360f, cx, cy) }) }
                val flicker = 0.75f + 0.25f * kotlin.math.sin(phase * 50f)
                glowStroke(path, ShaderBrush(shader), w, flicker)
            }
            6 -> { // ocean: cool blues rolling round
                val cx = size.width / 2; val cy = size.height / 2
                val cols = intArrayOf(0xFF00C6FF.toInt(), 0xFF0072FF.toInt(), 0xFF00E5C0.toInt(), 0xFF0047AB.toInt(), 0xFF00C6FF.toInt())
                val shader = SweepGradient(cx, cy, cols, null).apply { setLocalMatrix(Matrix().apply { setRotate(-phase * 360f, cx, cy) }) }
                glowStroke(path, ShaderBrush(shader), w, 0.7f + 0.3f * breathe)
            }
            7 -> { // heartbeat: two quick beats, then rest
                val p = (phase * 2f) % 1f
                val beat = when { p < 0.08f -> p / 0.08f; p < 0.16f -> 1f - (p - 0.08f) / 0.08f
                    p < 0.24f -> (p - 0.16f) / 0.08f; p < 0.36f -> 1f - (p - 0.24f) / 0.12f; else -> 0f }
                glowStroke(path, Brush.linearGradient(listOf(color, color)), w * (1f + beat * 0.6f), 0.15f + 0.85f * beat)
            }
            8 -> { // sparkle: little dots running round the frame
                val pm = PathMeasure().apply { setPath(path, false) }
                val len = pm.length
                drawPath(path, color, alpha = 0.10f, style = Stroke(w * 0.5f))
                if (len > 0f) for (i in 0 until 14) {
                    val d = ((phase + i / 14f) % 1f) * len
                    val pos = pm.getPosition(d)
                    val tw = 0.5f + 0.5f * kotlin.math.sin((phase * 12f + i) * 3.1f)
                    drawCircle(color, radius = w * 1.6f, center = pos, alpha = 0.25f * tw)
                    drawCircle(Color.White, radius = w * 0.6f, center = pos, alpha = tw)
                }
            }
            9 -> { // party: three rainbow comets chasing
                listOf(Color(0xFFFF2D55), Color(0xFFFFCC00), Color(0xFF5AC8FA)).forEachIndexed { i, c ->
                    comet(path, c, w, phase, listOf(i / 3f))
                }
            }
        }
    }
}

private fun DrawScope.glowStroke(path: Path, brush: Brush, w: Float, alpha: Float) {
    drawPath(path, brush, alpha = 0.25f * alpha, style = Stroke(w * 3.2f))
    drawPath(path, brush, alpha = 0.45f * alpha, style = Stroke(w * 1.8f))
    drawPath(path, brush, alpha = alpha, style = Stroke(w))
}

private fun DrawScope.comet(path: Path, color: Color, w: Float, phase: Float, offsets: List<Float>) {
    val pm = PathMeasure().apply { setPath(path, false) }
    val len = pm.length
    if (len <= 0f) return
    val seg = len * 0.22f
    // faint full frame so the edge is always visible
    drawPath(path, color, alpha = 0.12f, style = Stroke(w * 0.6f))
    offsets.forEach { off ->
        val head = ((phase + off) % 1f) * len
        // draw the tail in a few slices that fade out
        val slices = 6
        for (i in 0 until slices) {
            val a = head - seg * (i + 1) / slices
            val b = head - seg * i / slices
            val alpha = 1f - i.toFloat() / slices
            pieceOf(pm, len, a, b) { p ->
                drawPath(p, color, alpha = alpha * 0.3f, style = Stroke(w * 2.6f, cap = StrokeCap.Round))
                drawPath(p, color, alpha = alpha, style = Stroke(w, cap = StrokeCap.Round))
            }
        }
    }
}

private inline fun pieceOf(pm: PathMeasure, len: Float, a0: Float, b0: Float, draw: (Path) -> Unit) {
    var a = a0; var b = b0
    while (a < 0f) { a += len; b += len }
    if (b <= len) {
        val p = Path(); if (pm.getSegment(a, b, p, true)) draw(p)
    } else {
        val p1 = Path(); if (pm.getSegment(a, len, p1, true)) draw(p1)
        val p2 = Path(); if (pm.getSegment(0f, b - len, p2, true)) draw(p2)
    }
}

@Suppress("unused")
private val unusedOffset = Offset.Zero
