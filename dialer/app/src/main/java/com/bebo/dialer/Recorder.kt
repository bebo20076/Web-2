package com.bebo.dialer

import android.content.ContentValues
import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Best-effort call recorder. Android does not let normal apps capture the call audio
 * itself, so this records the microphone. Files go to Music/Recordings/Dialer.
 */
object Recorder {
    private var rec: MediaRecorder? = null
    private var pfd: ParcelFileDescriptor? = null
    private var uri: Uri? = null
    val isRecording get() = rec != null

    fun start(ctx: Context, name: String): Boolean {
        if (rec != null) return true
        if (!ctx.has(android.Manifest.permission.RECORD_AUDIO)) return false
        return try {
            val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(Date())
            val safe = name.replace(Regex("[^\\p{L}\\p{N}+ ]"), "").trim().ifEmpty { "call" }
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, "${safe}_$stamp.m4a")
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/Recordings/Dialer")
            }
            val u = ctx.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            val fd = ctx.contentResolver.openFileDescriptor(u, "w") ?: return false
            @Suppress("DEPRECATION")
            val r = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96000)
                setAudioSamplingRate(44100)
                setOutputFile(fd.fileDescriptor)
                prepare()
                start()
            }
            rec = r; pfd = fd; uri = u
            true
        } catch (_: Exception) {
            stop(ctx); false
        }
    }

    fun stop(ctx: Context) {
        try { rec?.stop() } catch (_: Exception) {
            uri?.let { try { ctx.contentResolver.delete(it, null, null) } catch (_: Exception) {} }
        }
        try { rec?.release() } catch (_: Exception) {}
        try { pfd?.close() } catch (_: Exception) {}
        rec = null; pfd = null; uri = null
    }
}
