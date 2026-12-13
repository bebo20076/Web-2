package com.bebo.dialer

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import java.io.File
import androidx.compose.ui.graphics.asImageBitmap

/** Custom photos per contact, stored inside the app only. */
object Photos {
    fun name(number: String) = "avatars/" + Spam.normalize(number).ifEmpty { "x" } + ".jpg"
    fun has(ctx: Context, number: String) = number.isNotBlank() && Media.exists(ctx, name(number))
    fun save(ctx: Context, number: String, uri: Uri): Boolean {
        File(ctx.filesDir, "avatars").mkdirs()
        return Media.save(ctx, uri, name(number))
    }
    fun delete(ctx: Context, number: String) = Media.delete(ctx, name(number))

    private val sysCache = java.util.concurrent.ConcurrentHashMap<String, Any>() // number -> ImageBitmap or NONE
    private val NONE = Any()

    /** Photo saved for this number in the phone's own Contacts app (null if none). */
    fun system(ctx: Context, number: String): androidx.compose.ui.graphics.ImageBitmap? {
        val key = Spam.normalize(number).ifEmpty { return null }
        sysCache[key]?.let { return it as? androidx.compose.ui.graphics.ImageBitmap }
        val bmp = try {
            val uri = Uri.withAppendedPath(android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            val photo = ctx.contentResolver.query(uri, arrayOf(android.provider.ContactsContract.PhoneLookup.PHOTO_URI), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
            photo?.let { p -> ctx.contentResolver.openInputStream(Uri.parse(p))?.use { android.graphics.BitmapFactory.decodeStream(it) } }
                ?.let { b ->
                    val m = maxOf(b.width, b.height)
                    (if (m > 400) android.graphics.Bitmap.createScaledBitmap(b, b.width * 400 / m, b.height * 400 / m, true) else b)
                }?.let { it.asImageBitmap() }
        } catch (_: Exception) { null }
        sysCache[key] = bmp ?: NONE
        return bmp
    }

    /** App photo first, then the phone's contact photo. */
    fun best(ctx: Context, number: String): androidx.compose.ui.graphics.ImageBitmap? =
        (if (has(ctx, number)) Media.cached(ctx, name(number)) else null) ?: system(ctx, number)

    fun clearSystemCache() = sysCache.clear()
}

/** Share of the avatar size left for the photo inside a frame. */
const val FRAME_INNER = 0.76f

val FrameKeys = listOf("fr_none", "fr_gold", "fr_wood", "fr_marble", "fr_tile", "fr_tree", "fr_neon", "fr_rainbow", "fr_flowers", "fr_stone", "fr_ice")

/** Draws the chosen frame (wood, marble, tile, leaves…) as a ring on top of a round avatar. */
fun Modifier.avatarFrame(style: Int, accent: Color): Modifier = if (style == 0) this else drawWithContent {
    drawContent()
    val w = size.minDimension * 0.10f
    val r = size.minDimension / 2 - w / 2
    val tl = Offset(center.x - r, center.y - r); val sz = Size(r * 2, r * 2)
    fun ring(brush: Brush, width: Float = w, alpha: Float = 1f) =
        drawCircle(brush, r, center, alpha, Stroke(width))
    fun sweep(vararg c: Long) = Brush.sweepGradient(c.map { Color(it) }, center)
    when (style) {
        1 -> { ring(sweep(0xFFB8860B, 0xFFFFE08A, 0xFFD4A017, 0xFFFFF3B0, 0xFFB8860B)); edge(r, w, Color(0xFF7A5A00)) }
        2 -> { // wood with grain
            ring(sweep(0xFF8B5A2B, 0xFFA0522D, 0xFF6B3E1F, 0xFFC68642, 0xFF7B4A22, 0xFF8B5A2B))
            listOf(-0.3f, 0.05f, 0.32f).forEach { o -> drawCircle(Color(0xFF4A2A10), r + w * o, center, 0.35f, Stroke(w * 0.07f)) }
            for (i in 0 until 10) drawArc(Color(0xFF3B200C), i * 36f + 8f, 14f, false, tl, sz, 0.45f, Stroke(w * 0.5f, cap = StrokeCap.Round))
        }
        3 -> { // marble with veins
            ring(sweep(0xFFF5F5F5, 0xFFDADADA, 0xFFFFFFFF, 0xFFCFCFCF, 0xFFF5F5F5))
            listOf(20f, 95f, 170f, 250f, 310f).forEach { a ->
                drawArc(Color(0xFF8A8A8A), a, 28f, false, Offset(tl.x + w * 0.15f, tl.y - w * 0.1f), sz, 0.6f, Stroke(w * 0.08f))
            }
            edge(r, w, Color(0xFF9E9E9E))
        }
        4 -> { // tiles (blue & white)
            val n = 16; val step = 360f / n
            for (i in 0 until n) drawArc(if (i % 2 == 0) Color(0xFF1E5AA8) else Color(0xFFF2F2F2), i * step + 1f, step - 2f, false, tl, sz, 1f, Stroke(w))
            edge(r, w, Color(0xFF0D2F5E))
        }
        5 -> { // tree: branch + leaves
            ring(Brush.linearGradient(listOf(Color(0xFF5D3A1A), Color(0xFF7A4E24))), w * 0.35f)
            for (i in 0 until 16) rotate(i * 22.5f, center) {
                val c = if (i % 3 == 0) Color(0xFF7CC242) else Color(0xFF2E8B3A)
                drawOval(c, Offset(center.x - w * 0.32f, center.y - r - w * 0.55f), Size(w * 0.64f, w * 1.1f))
            }
        }
        6 -> { drawCircle(accent, r, center, 0.3f, Stroke(w * 1.8f)); ring(Brush.linearGradient(listOf(accent, accent)), w * 0.55f); drawCircle(Color.White, r, center, 0.8f, Stroke(w * 0.15f)) }
        7 -> ring(sweep(0xFFFF3B30, 0xFFFF9500, 0xFFFFCC00, 0xFF34C759, 0xFF5AC8FA, 0xFF007AFF, 0xFFAF52DE, 0xFFFF3B30))
        8 -> { // flowers
            ring(Brush.linearGradient(listOf(Color(0xFF6DBE45), Color(0xFF3E8E2F))), w * 0.3f)
            for (i in 0 until 10) rotate(i * 36f, center) {
                val p = Offset(center.x, center.y - r)
                val col = listOf(Color(0xFFFF6FA5), Color(0xFFFFD84D), Color(0xFFFFFFFF), Color(0xFFB57BFF))[i % 4]
                for (k in 0 until 5) rotate(k * 72f, p) { drawCircle(col, w * 0.26f, Offset(p.x, p.y - w * 0.28f)) }
                drawCircle(Color(0xFFFFB300), w * 0.18f, p)
            }
        }
        9 -> { // stone / bricks
            val lens = listOf(34f, 22f, 40f, 28f, 36f, 25f, 44f, 30f, 38f, 27f, 36f)
            var a = 0f; var i = 0
            while (a < 360f) { val l = lens[i % lens.size].coerceAtMost(360f - a)
                drawArc(listOf(Color(0xFF8D8D8D), Color(0xFF6E6E6E), Color(0xFFA5A5A5))[i % 3], a + 1.5f, l - 3f, false, tl, sz, 1f, Stroke(w)); a += l; i++ }
        }
        10 -> { ring(sweep(0xFFBFEFFF, 0xFFFFFFFF, 0xFF7FD4F5, 0xFFE8FAFF, 0xFFBFEFFF)); edge(r, w, Color(0xFF5AB4D6)) }
    }
}

private fun DrawScope.edge(r: Float, w: Float, c: Color) {
    drawCircle(c, r + w / 2, center, 0.7f, Stroke(w * 0.08f))
    drawCircle(c, r - w / 2, center, 0.7f, Stroke(w * 0.08f))
}

private val cardShape0 = RoundedCornerShape(26.dp)

/** Card background matching the current theme (or the style picked in "Contact card"). */
@Composable
fun Modifier.themedCard(shape: androidx.compose.ui.graphics.Shape = cardShape0): Modifier {
    val a = Prefs.cardAlpha
    val accent = MaterialTheme.colorScheme.primary
    val style = if (Prefs.cardStyle == 0) when (Prefs.themeStyle) { 0 -> 10; 1 -> 1; 2 -> 11; 3 -> 12; else -> 4 } else Prefs.cardStyle
    val base = this.glass(shape).clip(shape)
    return when (style) {
        10 -> base.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = a))
        1 -> base.background(Color.White.copy(alpha = 0.10f * a * 1.4f))
        2 -> base.background(Color(0xFF1C1C22).copy(alpha = a))
        3 -> base.border(1.dp, Color.White.copy(alpha = 0.35f), shape)
        4 -> base.background(Brush.linearGradient(listOf(accent.copy(alpha = 0.45f * a), Color.Black.copy(alpha = 0.45f * a))))
        11 -> base.background(Color.Black.copy(alpha = 0.6f * a)).border(1.5.dp, accent, shape)
        12 -> base.background(Color(0xFF0B0B0B).copy(alpha = a)).border(1.dp, Color.White.copy(alpha = 0.12f), shape)
        else -> base.background(Color.White.copy(alpha = 0.09f))
    }
}
