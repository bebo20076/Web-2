package com.bebo.dialer

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.tts.TextToSpeech
import android.telecom.Call
import java.util.Locale

/** Text-to-speech shared by the caller announcer and the talking keypad. */
object Speech {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: String? = null

    fun init(ctx: Context) {
        if (tts != null) return
        tts = TextToSpeech(ctx.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                tts?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
                )
                pending?.let { say(it) }
                pending = null
            }
        }
    }

    fun say(text: String, flush: Boolean = true) {
        val t = tts
        if (t == null || !ready) { pending = text; return }
        t.language = when (Prefs.lang) { 1 -> Locale("ar"); 2 -> Locale.FRENCH; else -> Locale.ENGLISH }
        t.speak(text, if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "dialer")
    }

    fun stop() { tts?.stop() }
}

/**
 * Runs while a call is ringing: repeats the caller's name out loud, blinks the
 * camera flash and vibrates strongly — whichever the user turned on.
 */
object RingAssist {
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var torchOn = false

    fun start(ctx: Context, name: String, spam: Boolean = false) {
        if (running) return
        running = true
        val app = ctx.applicationContext
        if (Prefs.announceCaller || spam) {
            Speech.init(app)
            val warn = if (spam) trNow("spam_warning") + ". " else ""
            val line = if (Prefs.announceCaller) "$warn$name ${trNow("is_calling")}" else warn
            val speak = object : Runnable {
                override fun run() {
                    if (!stillRinging()) return stop(app)
                    Speech.say(line)
                    handler.postDelayed(this, 4500)
                }
            }
            handler.postDelayed(speak, 1200) // let the ringtone start first
        }
        if (Prefs.flashAlert) {
            val cam = app.getSystemService(CameraManager::class.java)
            val id = try {
                cam.cameraIdList.firstOrNull {
                    cam.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                }
            } catch (_: Exception) { null }
            if (id != null) {
                val blink = object : Runnable {
                    override fun run() {
                        if (!stillRinging()) return stop(app)
                        torchOn = !torchOn
                        try { cam.setTorchMode(id, torchOn) } catch (_: Exception) {}
                        handler.postDelayed(this, if (torchOn) 120 else 380)
                    }
                }
                handler.post(blink)
            }
        }
        if (Prefs.strongVibe) {
            @Suppress("DEPRECATION")
            val v = app.getSystemService(Vibrator::class.java)
            v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 900, 300, 900, 300, 300, 200, 300, 800), 0))
        }
    }

    private fun stillRinging() = CallManager.state.value == Call.STATE_RINGING && CallManager.call.value != null

    fun stop(ctx: Context) {
        if (!running) return
        running = false
        handler.removeCallbacksAndMessages(null)
        Speech.stop()
        if (torchOn) {
            val cam = ctx.applicationContext.getSystemService(CameraManager::class.java)
            try {
                cam.cameraIdList.forEach { id ->
                    if (cam.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true)
                        cam.setTorchMode(id, false)
                }
            } catch (_: Exception) {}
            torchOn = false
        }
        ctx.applicationContext.getSystemService(Vibrator::class.java)?.cancel()
    }
}
