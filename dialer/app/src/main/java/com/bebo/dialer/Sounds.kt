package com.bebo.dialer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import java.io.File
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Fun "ringback" sounds you hear while your outgoing call is ringing.
 * They are generated in code (no sound files), plus an option to use your own audio file.
 * Only you hear them; the network's own tone may still be audible underneath.
 */
object Ringback {
    const val CUSTOM_FILE = "ringback_custom"
    private const val RATE = 22050
    private var track: AudioTrack? = null
    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())

    /** Waiting song chosen for one person (plays instead of the general sound). */
    fun songName(number: String) = "songs/" + Spam.normalize(number).ifEmpty { "x" }
    fun hasSong(ctx: Context, number: String) = number.isNotBlank() && File(ctx.filesDir, songName(number)).exists()

    private var playing: String? = null   // file currently playing (so DIALING→CONNECTING doesn't restart it)
    private var appCtx: Context? = null

    private fun posKey(f: String) = "pos_" + f.replace('/', '_')

    fun start(ctx: Context, sound: Int = Prefs.ringback, preview: Boolean = false, number: String = "", songFile: String? = null) {
        val file = songFile ?: when {
            hasSong(ctx, number) -> songName(number)
            sound == 7 -> CUSTOM_FILE
            else -> null
        }
        if (!preview && file != null && file == playing && player != null) return
        stop()
        if (file == null && sound == 0) return
        appCtx = ctx.applicationContext
        val usage = if (preview) AudioAttributes.USAGE_MEDIA else AudioAttributes.USAGE_VOICE_COMMUNICATION
        val attrs = AudioAttributes.Builder().setUsage(usage)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        if (file != null) {
            val f = File(ctx.filesDir, file)
            if (!f.exists()) return
            val sp = ctx.getSharedPreferences("custom", Context.MODE_PRIVATE)
            try {
                player = MediaPlayer().apply {
                    setAudioAttributes(attrs); setDataSource(f.path); isLooping = true
                    setVolume(Prefs.ringbackVol, Prefs.ringbackVol)
                    setOnPreparedListener {
                        // carry on from where it stopped last time
                        val pos = sp.getInt(posKey(file), 0)
                        if (pos in 1 until it.duration - 3000) it.seekTo(pos)
                        it.start()
                    }
                    prepareAsync()
                }
                playing = file
            } catch (_: Exception) {}
        } else {
            val pcm = synth(sound)
            try {
                val t = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2).build()
                t.write(pcm, 0, pcm.size)
                t.setLoopPoints(0, pcm.size, -1)
                t.setVolume(Prefs.ringbackVol)
                t.play()
                track = t
            } catch (_: Exception) {}
        }
        if (preview) handler.postDelayed({ stop() }, 4000)
    }

    /** Fade the song out gently (used when the other person answers). */
    fun fadeOut() {
        val p = player ?: run { stop(); return }
        handler.removeCallbacksAndMessages(null)
        val steps = 10
        for (i in 1..steps) handler.postDelayed({
            val v = Prefs.ringbackVol * (1f - i.toFloat() / steps)
            try { p.setVolume(v, v) } catch (_: Exception) {}
            if (i == steps) stop()
        }, i * 80L)
    }

    fun stop() {
        handler.removeCallbacksAndMessages(null)
        val f = playing; val c = appCtx
        try { if (f != null && c != null && player != null)
            c.getSharedPreferences("custom", Context.MODE_PRIVATE).edit().putInt(posKey(f), player!!.currentPosition).apply()
        } catch (_: Exception) {}
        playing = null
        try { track?.stop() } catch (_: Exception) {}
        try { track?.release() } catch (_: Exception) {}
        try { player?.release() } catch (_: Exception) {}
        track = null; player = null
    }

    // ---------- tiny synthesizer ----------
    private class Buf(seconds: Double) {
        val a = FloatArray((RATE * seconds).toInt())
        fun tone(start: Double, dur: Double, vol: Double = 0.6, wave: (Double) -> Double = { sin(it) }, freq: (Double) -> Double) {
            val s0 = (start * RATE).toInt(); val n = (dur * RATE).toInt()
            var ph = 0.0
            for (i in 0 until n) {
                val idx = s0 + i; if (idx >= a.size) break
                val x = i.toDouble() / n
                ph += 2 * PI * freq(x) / RATE
                val env = minOf(1.0, x * 20) * minOf(1.0, (1 - x) * 8)
                a[idx] += (wave(ph) * env * vol).toFloat()
            }
        }
        fun pcm(): ShortArray = ShortArray(a.size) { (a[it].coerceIn(-1f, 1f) * 30000).toInt().toShort() }
    }

    private val square: (Double) -> Double = { if (sin(it) >= 0) 0.6 else -0.6 }
    private val saw: (Double) -> Double = { ((it / (2 * PI)) % 1.0) * 2 - 1 }
    private val rich: (Double) -> Double = { p -> (1..5).sumOf { k -> sin(p * k) / k } * 0.6 }

    private fun synth(sound: Int): ShortArray {
        val b = Buf(2.6)
        when (sound) {
            1 -> for (i in 0 until 5) b.tone(0.1 + i * 0.13, 0.09) { 2200 + 2200 * it }          // bird
            2 -> {                                                                                   // cat
                b.tone(0.1, 0.9, 0.5, rich) { x -> 480 + 380 * sin(PI * x) * (1 - 0.3 * x) + 8 * sin(x * 60) }
            }
            3 -> for (i in 0 until 2) b.tone(0.1 + i * 0.35, 0.24, 0.45, { p -> saw(p) * (0.6 + 0.4 * sin(p / 9)) }) { 340 - 90 * it } // duck
            4 -> listOf(523.0, 659.0, 784.0, 1046.0, 784.0, 1046.0).forEachIndexed { i, f ->         // 8-bit
                b.tone(0.05 + i * 0.14, 0.12, 0.35, square) { f }
            }
            5 -> for (i in 0 until 3) b.tone(0.1 + i * 0.3, 0.25) { 1800 - 1600 * it }            // laser
            6 -> { val r = Random(7); for (i in 0 until 9) {                                        // bubbles
                val f = 300.0 + r.nextInt(500); b.tone(0.05 + i * 0.12, 0.08, 0.5) { f + 900 * it } } }
        }
        return b.pcm()
    }
}

/** Short vibration patterns for "answered" and "call ended". */
object CallVibes {
    val patterns = listOf(
        longArrayOf(0, 60),                      // tap
        longArrayOf(0, 60, 90, 60),              // double
        longArrayOf(0, 400),                     // long
        longArrayOf(0, 80, 120, 80, 450, 80, 120, 80), // heartbeat
        longArrayOf(0, 50, 70, 50, 70, 50),        // triple
        longArrayOf(0, 80, 80, 80, 80, 80, 200, 250, 80, 250, 80, 250, 200, 80, 80, 80, 80, 80), // SOS
        longArrayOf(0, 30, 40, 60, 40, 90, 40, 130, 40, 180), // wave (growing)
        longArrayOf(0, 25, 35, 25, 35, 25, 35, 25, 35, 25, 35, 25), // rapid buzz
        longArrayOf(0, 120, 200, 120),             // knock knock
        longArrayOf(0, 80, 120, 80, 450, 80, 120, 80, 450, 80, 120, 80), // long heartbeat
        longArrayOf(0, 200, 100, 60, 100, 60),     // cha-cha
    )

    fun play(ctx: Context, pattern: Int) {
        val v = ctx.getSystemService(Vibrator::class.java) ?: return
        val p = patterns.getOrNull(pattern) ?: return
        try { v.vibrate(VibrationEffect.createWaveform(p, -1)) } catch (_: Exception) {}
    }
}
