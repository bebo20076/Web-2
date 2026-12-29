package com.bebo.dialer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
        cache.remove(name)
        true
    } catch (_: Exception) { false }

    fun delete(ctx: Context, name: String) { file(ctx, name).delete(); cache.remove(name) }

    /** Decoded wallpapers kept in memory so they show on the first frame. */
    val cache = java.util.concurrent.ConcurrentHashMap<String, ImageBitmap>()

    fun cached(ctx: Context, name: String): ImageBitmap? =
        cache[name] ?: loadBitmap(ctx, name)?.also { cache[name] = it }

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

/** User placement for a wallpaper/video: zoom + offset (fractions of the frame). */
data class Xf(val scale: Float = 1f, val x: Float = 0f, val y: Float = 0f)

fun Modifier.placed(xf: Xf): Modifier = this.graphicsLayer {
    scaleX = xf.scale; scaleY = xf.scale
    translationX = xf.x * size.width; translationY = xf.y * size.height
}

/** Full-screen photo with blur + darkness overlay. Draws nothing if no photo is set. */
@Composable
fun PhotoBackground(name: String, dimColor: Color = Color.Black) {
    val ctx = LocalContext.current
    val bmp by produceState(Media.cache[name], name, Prefs.mediaVersion) {
        value = withContext(Dispatchers.IO) { Media.cached(ctx, name) }
    }
    bmp?.let {
        Box(Modifier.fillMaxSize().clipToBounds()) {
            Image(
                it, null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().placed(Prefs.xf(name))
                    .then(if (Prefs.blur > 0 && !Prefs.lite) Modifier.blur(Prefs.blur.dp) else Modifier)
            )
            Box(Modifier.fillMaxSize().background(dimColor.copy(alpha = Prefs.dim)))
        }
    }
}

private fun centerCrop(tv: TextureView, vw: Int, vh: Int) {
    if (vw == 0 || vh == 0 || tv.width == 0 || tv.height == 0) return
    val w = tv.width.toFloat(); val h = tv.height.toFloat()
    val s = max(w / vw, h / vh)
    tv.setTransform(Matrix().apply { setScale(vw * s / w, vh * s / h, w / 2, h / 2) })
}

/** Looping, center-cropped video (TextureView, so it can be clipped to a circle). */
@Composable
fun VideoBackground(file: File, withSound: Boolean, modifier: Modifier = Modifier.fillMaxSize(), xf: Xf = Xf()) {
    // One player for the whole call: answering only changes the volume, so the video never
    // restarts (re-creating it used to stall the screen for a moment right after answering).
    val holder = remember(file.path) { arrayOfNulls<MediaPlayer>(1) }
    val sound = rememberUpdatedState(withSound)
    Box(modifier.clipToBounds()) {
        AndroidView(
            modifier = Modifier.fillMaxSize().placed(xf),
            factory = { c ->
                TextureView(c).apply {
                    val tv = this
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                            try {
                                val p = MediaPlayer()
                                p.setDataSource(file.path)
                                p.setSurface(Surface(st))
                                p.isLooping = true
                                val v = if (sound.value) 1f else 0f
                                p.setVolume(v, v)
                                p.setOnVideoSizeChangedListener { _, vw, vh -> centerCrop(tv, vw, vh) }
                                p.setOnPreparedListener { it.start() }
                                p.setOnErrorListener { _, _, _ -> true }
                                p.prepareAsync()
                                holder[0] = p
                            } catch (_: Exception) {}
                        }
                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                            holder[0]?.let { centerCrop(tv, it.videoWidth, it.videoHeight) }
                        }
                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            val p = holder[0]; holder[0] = null
                            // release off the main thread so closing the call screen never janks
                            if (p != null) Thread { try { p.release() } catch (_: Exception) {} }.start()
                            return true
                        }
                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                    }
                }
            },
            update = { val v = if (withSound) 1f else 0f; try { holder[0]?.setVolume(v, v) } catch (_: Exception) {} }
        )
    }
}

/** Caller circle: shows your call video (muted) or call photo, else initials. */
@Composable
fun CallAvatar(name: String, size: Dp) {
    val ctx = LocalContext.current
    val video = remember(Prefs.mediaVersion) { Media.file(ctx, Media.VIDEO).takeIf { it.exists() } }
    val photo by produceState<ImageBitmap?>(null, Prefs.mediaVersion) {
        value = withContext(Dispatchers.IO) { Media.loadBitmap(ctx, Media.CALL, 700) }
    }
    val number = CallManager.call.value?.details?.handle?.schemeSpecificPart ?: ""
    val own by produceState(false, number, Prefs.mediaVersion) {
        value = withContext(Dispatchers.IO) { Photos.best(ctx, number) != null }
    }
    if (own || (video == null || Prefs.lite) && photo == null) { Avatar(name, size, if (own) number else null); return }
    // frame sits around the photo/video, not on top of it
    val inner = if (Prefs.frame != 0) size * FRAME_INNER else size
    Box(Modifier.size(size).avatarFrame(Prefs.frame, androidx.compose.material3.MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center) {
        val m = Modifier.size(inner).clip(CircleShape).border(2.dp, Color.White.copy(alpha = 0.5f), CircleShape)
        if (video != null && !Prefs.lite) VideoBackground(video, withSound = false, modifier = m)
        else Image(photo!!, null, contentScale = ContentScale.Crop, modifier = m)
    }
}

/** Full-screen editor: pinch to zoom, drag to move. Preview frame has a phone's shape. */
@Composable
fun MediaEditor(name: String, video: Boolean, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val start = Prefs.xf(name)
    var scale by remember { mutableFloatStateOf(start.scale) }
    var ox by remember { mutableFloatStateOf(start.x) }
    var oy by remember { mutableFloatStateOf(start.y) }
    val bmp by produceState<ImageBitmap?>(null) {
        if (!video) value = withContext(Dispatchers.IO) { Media.loadBitmap(ctx, name) }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(Color.Black).padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(tr("adjust_hint"), color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp,
                modifier = Modifier.padding(bottom = 12.dp, start = 16.dp, end = 16.dp))
            BoxWithConstraints(
                Modifier.weight(1f).aspectRatio(9f / 19.5f).clip(RoundedCornerShape(28.dp))
                    .border(2.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(28.dp))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            val lim = (scale - 1f) / 2f
                            ox = (ox + pan.x / size.width).coerceIn(-lim, lim)
                            oy = (oy + pan.y / size.height).coerceIn(-lim, lim)
                        }
                    }
            ) {
                val xf = Xf(scale, ox, oy)
                val fw = maxWidth; val fh = maxHeight
                if (video) VideoBackground(Media.file(ctx, name), false, Modifier.fillMaxSize(), xf)
                else bmp?.let {
                    Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().placed(xf))
                }
                // small preview of the caller circle + buttons so you can see where things land
                Column(Modifier.align(Alignment.TopCenter).padding(top = fh * 0.08f),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(fw * 0.26f).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)))
                    Text("Bebo", color = Color.White, fontSize = 18.sp, modifier = Modifier.padding(top = 6.dp))
                }
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = fh * 0.07f)
                    .size(fw * 0.2f).clip(CircleShape).background(IosRed.copy(alpha = 0.7f)))
            }
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onClose) { Text(tr("cancel"), color = Color.White) }
                TextButton(onClick = { scale = 1f; ox = 0f; oy = 0f }) { Text(tr("reset"), color = Color.White) }
                Button(onClick = { Prefs.setXf(name, Xf(scale, ox, oy)); onClose() }) { Text(tr("save")) }
            }
        }
    }
}

/**
 * Opens the phone's full Gallery app (all albums: camera, screenshots, WhatsApp...) instead of
 * Android's photo picker, which on some phones only shows recent photos. Input: true = videos.
 */
class PickFromGallery : androidx.activity.result.contract.ActivityResultContract<Boolean, android.net.Uri?>() {
    override fun createIntent(context: android.content.Context, input: Boolean): android.content.Intent {
        val pick = android.content.Intent(android.content.Intent.ACTION_PICK,
            if (input) android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI else android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        if (pick.resolveActivity(context.packageManager) != null) return pick
        return android.content.Intent(android.content.Intent.ACTION_GET_CONTENT).setType(if (input) "video/*" else "image/*")
            .addCategory(android.content.Intent.CATEGORY_OPENABLE)
    }
    override fun parseResult(resultCode: Int, intent: android.content.Intent?): android.net.Uri? =
        if (resultCode == android.app.Activity.RESULT_OK) intent?.data else null
}
