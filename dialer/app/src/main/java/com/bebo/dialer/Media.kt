package com.bebo.dialer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

object Media {
    const val MAIN = "bg_main.jpg"
    const val CALL = "bg_call.jpg"
    const val VIDEO = "call_video.mp4"

    fun file(ctx: Context, name: String) = File(ctx.filesDir, name)
    fun exists(ctx: Context, name: String) = file(ctx, name).exists()

    fun save(ctx: Context, uri: Uri, name: String): Boolean = try {
        ctx.contentResolver.openInputStream(uri)!!.use { i ->
            file(ctx, name).outputStream().use { i.copyTo(it) }
        }
        true
    } catch (_: Exception) { false }

    fun delete(ctx: Context, name: String) { file(ctx, name).delete() }

    fun loadBitmap(ctx: Context, name: String, maxSide: Int = 1600): ImageBitmap? {
        val f = file(ctx, name)
        if (!f.exists()) return null
        return try {
            val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, b)
            var sample = 1
            while (max(b.outWidth, b.outHeight) / sample > maxSide) sample *= 2
            var bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return null
            val rot = when (ExifInterface(f.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (rot != 0f) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rot) }, true)
            bmp.asImageBitmap()
        } catch (_: Exception) { null }
    }
}

/** Full-screen photo with blur + darkness overlay. Draws nothing if no photo is set. */
@Composable
fun PhotoBackground(name: String, dimColor: Color = Color.Black) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, name, Prefs.mediaVersion) {
        value = withContext(Dispatchers.IO) { Media.loadBitmap(ctx, name) }
    }
    bmp?.let {
        Box(Modifier.fillMaxSize()) {
            Image(
                it, null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().then(if (Prefs.blur > 0 && !Prefs.lite) Modifier.blur(Prefs.blur.dp) else Modifier)
            )
            Box(Modifier.fillMaxSize().background(dimColor.copy(alpha = Prefs.dim)))
        }
    }
}

/** Looping, center-cropped video. */
@Composable
fun VideoBackground(file: File, withSound: Boolean) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { c ->
            FrameLayout(c).apply {
                val frame = this
                val v = VideoView(c)
                addView(v, FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER))
                v.setVideoPath(file.path)
                v.setOnPreparedListener { mp ->
                    mp.isLooping = true
                    if (!withSound) mp.setVolume(0f, 0f)
                    v.post {
                        if (v.width > 0 && v.height > 0) {
                            val s = max(frame.width.toFloat() / v.width, frame.height.toFloat() / v.height)
                            v.scaleX = s; v.scaleY = s
                        }
                    }
                    v.start()
                }
                v.setOnErrorListener { _, _, _ -> true }
            }
        }
    )
}
