package com.bebo.dialer

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import androidx.core.app.NotificationCompat

class CallService : InCallService() {

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        // decode the call wallpaper early so the call screen can show it on its first frame
        Thread { Media.cached(this, Media.CALL); updateWallAccent(this) }.start()
    }

    override fun onCallAdded(call: Call) {
        CallManager.service = this
        @Suppress("DEPRECATION")
        val ringingNow = call.state == Call.STATE_RINGING
        val number = call.details?.handle?.schemeSpecificPart ?: ""
        if (ringingNow && Prefs.autoBlockSpam && Spam.isReported(this, number)) {
            @Suppress("DEPRECATION")
            call.reject(false, null)
            return
        }
        CallManager.add(call)
        showUi(call)
        Thread { Photos.best(this, number) }.start()
        @Suppress("DEPRECATION")
        if (call.state == Call.STATE_DIALING || call.state == Call.STATE_CONNECTING) Ringback.start(this, number = number)
        if (ringingNow) {
            val spoken = lookupName(this, number) ?: if (number.isEmpty()) trNow("unknown") else number.toList().joinToString(" ")
            val spam = Spam.check(this, number, call)
            RingAssist.start(this, spoken, spam != SpamLevel.OK)
        }
        call.registerCallback(object : Call.Callback() {
            var last = call.state
            override fun onStateChanged(c: Call, state: Int) {
                if (state != Call.STATE_RINGING) RingAssist.stop(this@CallService)
                val outgoing = last == Call.STATE_DIALING || last == Call.STATE_CONNECTING
                if (state == Call.STATE_DIALING || state == Call.STATE_CONNECTING) Ringback.start(this@CallService, number = number)
                else if (state == Call.STATE_ACTIVE) {
                    Ringback.fadeOut()
                    // swap the big incoming notification for a quiet "ongoing call" one: Android shows it
                    // as the green timer chip in the status bar; tapping it returns to the call
                    showOngoing(c)
                }
                else Ringback.stop()
                if (state == Call.STATE_ACTIVE && outgoing && Prefs.vibeAnswer > 0) CallVibes.play(this@CallService, Prefs.vibeAnswer - 1)
                if (state == Call.STATE_ACTIVE && last == Call.STATE_RINGING && Prefs.vibeMine > 0) CallVibes.play(this@CallService, Prefs.vibeMine - 1)
                if (state == Call.STATE_DISCONNECTED && (last == Call.STATE_ACTIVE || last == Call.STATE_HOLDING) && Prefs.vibeEnd > 0)
                    CallVibes.play(this@CallService, Prefs.vibeEnd - 1)
                last = state
            }
        })
    }

    override fun onCallRemoved(call: Call) {
        RingAssist.stop(this)
        Ringback.stop()
        if (CallManager.call.value == call && Recorder.isRecording) { Recorder.stop(this); CallManager.recording.value = false }
        CallManager.remove(call)
        // another call still going (the one on hold): keep a notification for it instead of removing it
        val next = CallManager.call.value
        if (next != null) showOngoing(next)
        else getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
    }

    @Deprecated("Deprecated in Java")
    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        CallManager.audio.value = audioState
        CallManager.muted.value = audioState.isMuted
        CallManager.speaker.value = audioState.route == CallAudioState.ROUTE_SPEAKER
    }

    override fun onDestroy() {
        if (CallManager.service == this) CallManager.service = null
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun showUi(call: Call) {
        val intent = Intent(this, InCallActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        val incoming0 = call.state == Call.STATE_RINGING
        // Phone unlocked and in use (WhatsApp, a game...): show only a small banner at the top
        // with Answer / Decline, instead of taking over the screen.
        val inUse = getSystemService(android.os.PowerManager::class.java)?.isInteractive == true &&
            getSystemService(android.app.KeyguardManager::class.java)?.isKeyguardLocked != true
        val banner = incoming0 && inUse && Prefs.headsUp
        // open the screen first, the notification (needs a contacts lookup) comes right after
        if (!banner) try { startActivity(intent) } catch (_: Exception) {}
        val pi = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("calls", "Calls", NotificationManager.IMPORTANCE_HIGH)
        )
        val number = call.details?.handle?.schemeSpecificPart ?: ""
        val name = lookupName(this, number) ?: number.ifEmpty { trNow("unknown") }
        val incoming = call.state == Call.STATE_RINGING
        if (!incoming) {
            // outgoing: our call screen is already open, so a quiet notification (no pop-up banner at the top)
            nm.createNotificationChannel(NotificationChannel("ongoing", "Ongoing call", NotificationManager.IMPORTANCE_LOW))
            val quiet = NotificationCompat.Builder(this, "ongoing")
                .setSmallIcon(android.R.drawable.sym_action_call)
                .setContentTitle(name).setContentText(trNow("calling"))
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setOngoing(true).setSilent(true)
                .setContentIntent(pi)
                .build()
            try { nm.notify(NOTIF_ID, quiet) } catch (_: Exception) {}
            return
        }
        if (incoming) {
            val answerPi = PendingIntent.getActivity(this, 1,
                Intent(this, InCallActivity::class.java).putExtra("answer", true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val declinePi = PendingIntent.getBroadcast(this, 2, Intent(this, DeclineReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val person = androidx.core.app.Person.Builder().setName(name).setImportant(true).build()
            val n = NotificationCompat.Builder(this, "calls")
                .setSmallIcon(android.R.drawable.sym_action_call)
                .setContentTitle(name)
                .setContentText(trNow("incoming"))
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setOngoing(true)
                .setContentIntent(pi)
                .setFullScreenIntent(pi, true)
                .setStyle(NotificationCompat.CallStyle.forIncomingCall(person, declinePi, answerPi))
                .build()
            try { nm.notify(NOTIF_ID, n) } catch (_: Exception) {}
            return
        }
        val n = NotificationCompat.Builder(this, "calls")
            .setSmallIcon(android.R.drawable.sym_action_call)
            .setContentTitle(name)
            .setContentText(if (incoming) trNow("incoming") else trNow("calling"))
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setContentIntent(pi)
            .setFullScreenIntent(pi, true)
            .build()
        try { nm.notify(NOTIF_ID, n) } catch (_: SecurityException) {}
    }

    private fun showOngoing(call: Call) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("ongoing", "Ongoing call", NotificationManager.IMPORTANCE_LOW))
        val number = call.details?.handle?.schemeSpecificPart ?: ""
        val name = lookupName(this, number) ?: number.ifEmpty { trNow("unknown") }
        val open = PendingIntent.getActivity(this, 0, Intent(this, InCallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val hang = PendingIntent.getBroadcast(this, 2, Intent(this, DeclineReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val person = androidx.core.app.Person.Builder().setName(name).setImportant(true).build()
        val start = call.details?.connectTimeMillis?.takeIf { it > 0 } ?: System.currentTimeMillis()
        val n = NotificationCompat.Builder(this, "ongoing")
            .setSmallIcon(android.R.drawable.sym_action_call)
            .setContentTitle(name)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true).setSilent(true).setOnlyAlertOnce(true)
            .setUsesChronometer(true).setWhen(start).setShowWhen(true)
            .setContentIntent(open)
            .setStyle(NotificationCompat.CallStyle.forOngoingCall(person, hang))
            .build()
        try { nm.notify(NOTIF_ID, n); return } catch (_: Exception) {}
        // fallback that always works: normal ongoing notification with timer + Hang up button
        val plain = NotificationCompat.Builder(this, "ongoing")
            .setSmallIcon(android.R.drawable.sym_action_call)
            .setContentTitle(name).setContentText(trNow("in_call"))
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true).setSilent(true).setOnlyAlertOnce(true)
            .setUsesChronometer(true).setWhen(start).setShowWhen(true)
            .setContentIntent(open)
            .addAction(android.R.drawable.sym_call_missed, trNow("hang_up"), hang)
            .build()
        try { nm.notify(NOTIF_ID, plain) } catch (_: Exception) {}
    }

    companion object { const val NOTIF_ID = 42 }
}

/** "Decline" on the incoming-call banner. */
class DeclineReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(ctx: android.content.Context, i: Intent) {
        try { ctx.getSystemService(android.telecom.TelecomManager::class.java)?.silenceRinger() } catch (_: Exception) {}
        RingAssist.stop(ctx)
        CallManager.hangup()
    }
}
