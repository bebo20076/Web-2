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
        am = ctx.applicationContext.getSystemService(android.media.AudioManager::class.java)
        tts = TextToSpeech(ctx.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                tts?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
                )
                tts?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) { if (id == "announce") Handler(Looper.getMainLooper()).postDelayed({ if (tts?.isSpeaking != true) duck(false) }, 300) }
                    @Deprecated("Deprecated in Java") override fun onError(id: String?) { duck(false) }
                })
                pending?.let { say(it, loud = loudPending) }
                pending = null
            }
        }
    }

    private var loudPending = false
    private var focus: android.media.AudioFocusRequest? = null
    private var am: android.media.AudioManager? = null

    /** [loud] = caller announcement: louder stream and music in other apps is turned down while it speaks. */
    fun say(text: String, flush: Boolean = true, loud: Boolean = false) {
        val t = tts
        if (t == null || !ready) { pending = text; loudPending = loud; return }
        t.language = when (Prefs.lang) { 1 -> Locale("ar"); 2 -> Locale.FRENCH; else -> Locale.ENGLISH }
        t.setAudioAttributes(AudioAttributes.Builder()
            .setUsage(if (loud) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        if (loud) duck(true)
        val params = android.os.Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1f) }
        t.speak(text, if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, params, if (loud) "announce" else "dialer")
    }

    private var savedRing = -1

    /** Ask music apps to lower their volume while we speak, and turn the ringtone down so the name is clear. */
    private fun duck(on: Boolean) {
        val a = am ?: return
        try {
            val s = android.media.AudioManager.STREAM_RING
            if (on && savedRing < 0) {
                savedRing = a.getStreamVolume(s)
                a.setStreamVolume(s, maxOf(1, savedRing / 4), 0)
            } else if (!on && savedRing >= 0) {
                a.setStreamVolume(s, savedRing, 0); savedRing = -1
            }
        } catch (_: Exception) { savedRing = -1 }
        try {
            if (on && focus == null) {
                focus = android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()).build()
                a.requestAudioFocus(focus!!)
            } else if (!on) focus?.let { a.abandonAudioFocusRequest(it); focus = null }
        } catch (_: Exception) {}
    }

    fun stop() { tts?.stop(); duck(false) }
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
        val silent = app.getSystemService(android.media.AudioManager::class.java)?.ringerMode != android.media.AudioManager.RINGER_MODE_NORMAL
        if ((Prefs.announceCaller || spam) && (!silent || Prefs.announceSilent)) {
            Speech.init(app)
            var left = if (Prefs.announceTimes == 0) Int.MAX_VALUE else Prefs.announceTimes
            val warn = if (spam) trNow("spam_warning") + ". " else ""
            val line = if (Prefs.announceCaller) "$warn$name ${trNow("is_calling")}" else warn
            val speak = object : Runnable {
                override fun run() {
                    if (!stillRinging()) return stop(app)
                    if (left-- <= 0) return
                    Speech.say(line, loud = true)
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
