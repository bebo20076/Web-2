@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.bebo.dialer

import androidx.compose.material.icons.filled.Videocam

import androidx.compose.material.icons.automirrored.filled.Message

import androidx.compose.material.icons.filled.Person

import androidx.compose.ui.graphics.lerp

import androidx.compose.ui.graphics.StrokeCap

import androidx.compose.ui.graphics.drawscope.Stroke

import androidx.compose.ui.draw.drawBehind

import androidx.compose.foundation.gestures.detectTapGestures

import androidx.compose.foundation.gestures.detectVerticalDragGestures

import androidx.compose.runtime.produceState

import androidx.compose.foundation.combinedClickable

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.compose.runtime.key
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
import android.provider.MediaStore
import android.telecom.CallAudioState
import android.util.Rational
import android.widget.Toast
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.SwapCalls
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import android.telecom.Call
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

class InCallActivity : ComponentActivity() {
    private var inPip by mutableStateOf(false)
    private var proximity: android.os.PowerManager.WakeLock? = null

    fun setProximity(on: Boolean) = try { setProximityInner(on) } catch (_: Exception) {}

    private fun setProximityInner(on: Boolean) {
        val pm = getSystemService(android.os.PowerManager::class.java) ?: return
        if (on) {
            if (proximity == null && pm.isWakeLockLevelSupported(android.os.PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK))
                proximity = pm.newWakeLock(android.os.PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "dialer:proximity")
            proximity?.let { if (!it.isHeld) it.acquire(3 * 60 * 60 * 1000L) }
        } else proximity?.let { if (it.isHeld) it.release(android.os.PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY) }
    }

    override fun onDestroy() {
        setProximity(false)
        super.onDestroy()
    }

    // floating mini window removed on request: leaving the call keeps it in the notification instead
    fun canPip(): Boolean {
        val st = CallManager.state.value
        return false && Prefs.pip && CallManager.call.value != null &&
            (st == Call.STATE_ACTIVE || st == Call.STATE_HOLDING || st == Call.STATE_DIALING || st == Call.STATE_CONNECTING)
    }

    fun enterPip(): Boolean = try {
        val hang = android.app.PendingIntent.getBroadcast(this, 3, android.content.Intent(this, DeclineReceiver::class.java),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
        val action = android.app.RemoteAction(android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.sym_call_missed),
            trNow("hang_up"), trNow("hang_up"), hang)
        enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(3, 4)).setActions(listOf(action)).build())
    } catch (_: Exception) { false }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (canPip()) enterPip()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        answerFromNotif(intent)
    }

    /** "Answer" tapped on the small incoming-call banner. */
    private fun answerFromNotif(i: android.content.Intent?) {
        if (i?.getBooleanExtra("answer", false) != true) return
        i.removeExtra("answer")
        try { getSystemService(android.telecom.TelecomManager::class.java)?.silenceRinger() } catch (_: Exception) {}
        RingAssist.stop(this)
        CallManager.answer()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Prefs.init(this)
        if (android.os.Build.VERSION.SDK_INT >= 30) window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        enableEdgeToEdge()
        val preview = intent.getBooleanExtra("preview", false)
        answerFromNotif(intent)
        setContent {
            LaunchedEffect(Prefs.fullscreen) { applyFullscreen(Prefs.fullscreen) }
            // turn the screen off when the phone is at your ear (earpiece only, not speaker / headset / Bluetooth)
            val st by CallManager.state.collectAsState()
            val au by CallManager.audio.collectAsState()
            val earpiece = au == null || au?.route == android.telecom.CallAudioState.ROUTE_EARPIECE
            val talking = !preview && (st == Call.STATE_ACTIVE || st == Call.STATE_DIALING || st == Call.STATE_CONNECTING || st == Call.STATE_HOLDING)
            LaunchedEffect(talking && earpiece && !inPip) { setProximity(talking && earpiece && !inPip) }
            DialerTheme {
                if (inPip) PipView() else CallAnim(onDone = { finish() }) { exit ->
                    InCallScreen(preview, onCamera = {
                        try { startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) } catch (_: Exception) {}
                    }) { exit() }
                }
            }
        }
    }
}

@Composable
fun InCallScreen(preview: Boolean, onCamera: () -> Unit = {}, onFinish: () -> Unit) {
    val ctx = LocalContext.current
    val realCall by CallManager.call.collectAsState()
    val realState by CallManager.state.collectAsState()
    val muted by CallManager.muted.collectAsState()
    val speaker by CallManager.speaker.collectAsState()
    val audio by CallManager.audio.collectAsState()
    val recording by CallManager.recording.collectAsState()
    var showRoutes by remember { mutableStateOf(false) }
    var spamTick by remember { mutableIntStateOf(0) }
    var previewState by remember { mutableIntStateOf(Call.STATE_RINGING) }
    var showKeys by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(0) }
    var dtmf by remember { mutableStateOf("") }
    var number by remember { mutableStateOf("") }
    var ended by remember { mutableStateOf(false) }
    var wasDeclined by remember { mutableStateOf(false) }
    var lastSim by remember { mutableStateOf<String?>(null) }

    val state = if (preview) previewState else realState
    val hasCall = preview || realCall != null

    LaunchedEffect(realCall) {
        if (preview) return@LaunchedEffect
        val n = realCall?.details?.handle?.schemeSpecificPart
        if (n != null) number = n
        if (realCall == null) {
            if (Prefs.endScreen && number.isNotBlank() && !wasDeclined) ended = true
            else { delay(900); onFinish() }
        }
    }
    if (ended) {
        CallEndedView(name, number, seconds, lastSim, onFinish)
        return
    }
    val name = if (preview) "Bebo" else remember(number) { lookupName(ctx, number) ?: number.ifEmpty { trNow("unknown") } }
    // timer from the real start of the call, so leaving the app and coming back doesn't reset it
    LaunchedEffect(state, realCall) {
        while (state == Call.STATE_ACTIVE) {
            val t0 = realCall?.details?.connectTimeMillis ?: 0L
            seconds = if (t0 > 0) ((System.currentTimeMillis() - t0) / 1000).toInt() else seconds + 1
            delay(1000)
        }
    }

    LaunchedEffect(preview) {
        if (preview && Prefs.announceCaller) { Speech.init(ctx); delay(600); if (previewState == Call.STATE_RINGING) Speech.say("Bebo ${trNow("is_calling")}") }
    }
    val scope = rememberCoroutineScope()
    val answerFx = remember { Animatable(1f) }      // green burst when answering
    val enter = remember { Animatable(1f) }         // controls sliding in after answer
    var answering by remember { mutableStateOf(false) }
    var quickReply by remember { mutableStateOf(false) }
    if (quickReply) QuickReplyDialog({ quickReply = false }, onRemind = { m -> quickReply = false; Remind.schedule(ctx, number, if (name == number) "" else name, m); CallManager.hangup() }) { msg -> quickReply = false; CallManager.rejectWithMessage(msg) }
    var wasRinging by remember { mutableStateOf(false) }
    LaunchedEffect(ringing0(state) && !answering) {
        if (ringing0(state) && !answering) wasRinging = true
        else if (wasRinging) {
            wasRinging = false
            if (!Prefs.lite) { enter.snapTo(0f); enter.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 300f)) }
        }
    }
    // Switch to the in-call screen the moment you tap answer; the network takes a second to
    // confirm, but the ringing, the announcer and the incoming UI should stop instantly.
    val answer: () -> Unit = {
        answering = true
        if (!Prefs.lite) scope.launch { answerFx.snapTo(0f); answerFx.animateTo(1f, tween(650)) }
        if (preview) previewState = Call.STATE_ACTIVE else {
            try { ctx.getSystemService(android.telecom.TelecomManager::class.java)?.silenceRinger() } catch (_: Exception) {}
            RingAssist.stop(ctx)
            CallManager.answer()
        }
    }
    LaunchedEffect(state) { if (state != Call.STATE_RINGING) answering = false }
    val hangup: () -> Unit = {
        if (preview) { previewState = Call.STATE_DISCONNECTED; onFinish() } else CallManager.hangup()
    }

    val status = when {
        !hasCall || state == Call.STATE_DISCONNECTED -> tr("ended")
        state == Call.STATE_RINGING && answering -> tr("connecting")
        state == Call.STATE_RINGING -> tr("incoming")
        state == Call.STATE_SELECT_PHONE_ACCOUNT -> tr("choose_sim")
        state == Call.STATE_DIALING || state == Call.STATE_CONNECTING -> tr("calling")
        state == Call.STATE_HOLDING -> tr("on_hold")
        state == Call.STATE_ACTIVE -> "%02d:%02d".format(seconds / 60, seconds % 60)
        else -> ""
    }
    val ringing = state == Call.STATE_RINGING && !answering
    val spam = remember(number, spamTick, Prefs.mediaVersion) {
        if (preview) SpamLevel.OK else Spam.check(ctx, number, realCall)
    }
    val videoFile = remember(Prefs.mediaVersion) { Media.file(ctx, Media.VIDEO).takeIf { it.exists() } }
    val hasPhoto = remember(Prefs.mediaVersion) { Media.exists(ctx, Media.CALL) }
    val personHasBg = remember(number, Prefs.mediaVersion) { number.isNotBlank() && Media.exists(ctx, personBg(number)) }
    val contactPhoto by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, number, Prefs.mediaVersion) {
        value = if (number.isBlank()) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Photos.best(ctx, number) }
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(CallBackgrounds[Prefs.callBg].colors))) {
        // Background layers: video while ringing (if set), otherwise photo (if set), otherwise gradient.
        if (videoFile != null && !Prefs.lite) {
            // video plays behind the whole call; sound only while ringing (if enabled)
            VideoBackground(videoFile, ringing && Prefs.videoSound, xf = Prefs.xf(Media.VIDEO))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
                Color.Black.copy(alpha = Prefs.dim * 0.5f), Color.Transparent, Color.Black.copy(alpha = 0.55f)))))
        } else if (!personHasBg && Prefs.photoFirst && contactPhoto != null) {
            BlurredPhoto(contactPhoto!!)  // setting: the caller's own photo wins over the app-wide background
        } else if (personHasBg) {
            PhotoBackground(personBg(number))
        } else if (hasPhoto) {
            PhotoBackground(Media.CALL)
        } else contactPhoto?.let { BlurredPhoto(it) }  // nothing chosen: the caller's own photo, blurred

        if (ringing && Prefs.screenFlash) {
            val ft = rememberInfiniteTransition(label = "flash")
            val fa by ft.animateFloat(0f, 0.85f, infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "fa")
            Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = fa)))
        }
        Box(Modifier.fillMaxSize().systemBarsPadding()) {
            Column(
                Modifier.fillMaxWidth().padding(top = 60.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (spam != SpamLevel.OK) {
                    Text(
                        if (spam == SpamLevel.SPAM) "⚠  " + tr("spam_likely") else "⚠  " + tr("spam_maybe"),
                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                        modifier = Modifier.padding(bottom = 14.dp).clip(RoundedCornerShape(20.dp))
                            .background(if (spam == SpamLevel.SPAM) IosRed else Color(0xFFFF9500))
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
                if (ringing && Prefs.incomingStyle == 2 && !Prefs.lite) {
                    PulseAvatar(name)
                } else if (!showKeys && (videoFile == null || Prefs.lite)) {
                    CallAvatar(name, 110.dp)
                } else if (!showKeys) Spacer(Modifier.height(40.dp))
                Spacer(Modifier.height(16.dp))
                Text(if (showKeys && dtmf.isNotEmpty()) dtmf else name, color = Color.White,
                    fontSize = 34.sp, maxLines = 1, modifier = Modifier.padding(horizontal = 20.dp))
                if (!preview && number.isNotBlank() && name != number && !showKeys)
                    Text("${tr("mobile")}  $number", color = Color.White.copy(alpha = 0.9f), fontSize = 17.sp,
                        modifier = Modifier.combinedClickable(onClick = {}, onLongClick = { copyNumber(ctx, number) }))
                Text(status, color = Color.White.copy(alpha = 0.8f), fontSize = 18.sp)
                // which SIM this call is on (only shown on dual-SIM phones)
                val simInfo = remember(realCall, state) {
                    val all = Sims.list(ctx)
                    val h = realCall?.details?.accountHandle
                    val i = all.indexOfFirst { it.handle == h }
                    if (all.size > 1 && i >= 0) "SIM ${i + 1} · ${all[i].label}" else null
                }
                LaunchedEffect(simInfo) { if (simInfo != null) lastSim = simInfo }
                simInfo?.let {
                    Text("📶 $it", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.18f)).padding(horizontal = 12.dp, vertical = 4.dp))
                }
                if (recording) Text("● REC", color = IosRed, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                if (!preview && number.isNotBlank() && lookupName(ctx, number) == null) {
                    val reported = remember(number, spamTick) { Spam.isReported(ctx, number) }
                    Text(tr(if (reported) "not_spam" else "report_spam"), color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp,
                        modifier = Modifier.padding(top = 10.dp).clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.15f))
                            .clickable { Spam.setReported(ctx, number, !reported); spamTick++ }
                            .padding(horizontal = 14.dp, vertical = 6.dp))
                }
            }

            Column(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 50.dp)
                    .graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * 260f },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (ringing) {
                    if (!preview) Text("💬 " + tr("reply_msg"), color = Color.White, fontSize = 15.sp,
                        modifier = Modifier.padding(bottom = 26.dp).clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.16f)).clickable { quickReply = true }
                            .padding(horizontal = 18.dp, vertical = 8.dp))
                    when (if (Prefs.lite && Prefs.incomingStyle == 2) 0 else Prefs.incomingStyle) {
                        1 -> {
                            Text(tr("decline"), color = Color.White, fontSize = 17.sp,
                                modifier = Modifier.padding(bottom = 30.dp).clickable { hangup() })
                            SlideToAnswer(answer)
                        }
                        3 -> SwipeUpAnswer(onAnswer = answer, onDecline = { wasDeclined = true; hangup() })
                        4 -> HoldToAnswer(onAnswer = answer, onDecline = { wasDeclined = true; hangup() })
                        5 -> Column(Modifier.padding(horizontal = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            BigPill(tr("accept"), Icons.Filled.Phone, IosGreen) { answer() }
                            BigPill(tr("decline"), Icons.Filled.CallEnd, IosRed) { wasDeclined = true; hangup() }
                        }
                        else -> Row(horizontalArrangement = Arrangement.spacedBy(110.dp)) {
                            RoundAction(tr("decline"), Icons.Filled.CallEnd, IosRed, bounce = Prefs.incomingStyle == 2 && !Prefs.lite) { hangup() }
                            RoundAction(tr("accept"), Icons.Filled.Phone, IosGreen, bounce = Prefs.incomingStyle == 2 && !Prefs.lite) { answer() }
                        }
                    }
                } else {
                    if (showKeys) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Keys.chunked(3).forEach { row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                                        row.forEach { (d, l) ->
                                            KeyButton(d, l, dark = true, onDark = true, size = 72.dp) {
                                                dtmf += d; if (!preview) CallManager.dtmf(d[0])
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Text(tr("hide"), color = Color.White, fontSize = 17.sp,
                            modifier = Modifier.padding(12.dp).clickable { showKeys = false })
                    } else {
                        val btAvailable = audio?.let { (it.supportedRouteMask and CallAudioState.ROUTE_BLUETOOTH) != 0 } == true
                        val route = audio?.route ?: CallAudioState.ROUTE_EARPIECE
                        val audioIcon = when (route) {
                            CallAudioState.ROUTE_BLUETOOTH -> Icons.Filled.Bluetooth
                            CallAudioState.ROUTE_WIRED_HEADSET -> Icons.Filled.Headphones
                            else -> Icons.AutoMirrored.Filled.VolumeUp
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                            Control(tr("mute"), Icons.Filled.MicOff, muted) { CallManager.setMuted(!muted) }
                            Control(tr("keypad"), Icons.Filled.Dialpad, false) { showKeys = true }
                            Control(tr("speaker"), Icons.AutoMirrored.Filled.VolumeUp, route == CallAudioState.ROUTE_SPEAKER) {
                                CallManager.setSpeaker(route != CallAudioState.ROUTE_SPEAKER)
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        val live by CallManager.calls.collectAsState()
                        val others = live.count { it.parent == null }
                        var more by remember { mutableStateOf(false) }
                        val addCall = {
                            if (!preview) try { ctx.startActivity(android.content.Intent(ctx, MainActivity::class.java)
                                .setAction(android.content.Intent.ACTION_DIAL).setData(android.net.Uri.parse("tel:"))
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
                        }
                        val toggleRec = {
                            if (!preview) {
                                if (recording) { Recorder.stop(ctx); CallManager.recording.value = false }
                                else if (Recorder.start(ctx, name)) {
                                    CallManager.recording.value = true
                                    Toast.makeText(ctx, trNow("rec_note"), Toast.LENGTH_LONG).show()
                                } else Toast.makeText(ctx, trNow("rec_fail"), Toast.LENGTH_LONG).show()
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                            Control(tr("hold"), Icons.Filled.Pause, state == Call.STATE_HOLDING) {
                                if (preview) previewState = if (previewState == Call.STATE_HOLDING) Call.STATE_ACTIVE else Call.STATE_HOLDING
                                else CallManager.toggleHold()
                            }
                            Control(tr("audio"), audioIcon, route == CallAudioState.ROUTE_BLUETOOTH || route == CallAudioState.ROUTE_WIRED_HEADSET) {
                                showRoutes = true
                            }
                            Box {
                                Control(tr("more"), Icons.Filled.MoreHoriz, recording) { more = true }
                                androidx.compose.material3.DropdownMenu(more, { more = false }) {
                                    if (others > 1) androidx.compose.material3.DropdownMenuItem(text = { Text("🔗 " + tr("merge")) }, onClick = {
                                        more = false
                                        if (!CallManager.merge()) Toast.makeText(ctx, trNow("merge_fail"), Toast.LENGTH_LONG).show()
                                    })
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("➕ " + tr("add_call")) }, onClick = { more = false; addCall() })
                                    androidx.compose.material3.DropdownMenuItem(text = { Text((if (recording) "⏹ " else "⏺ ") + tr("record")) }, onClick = { more = false; toggleRec() })
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("📷 " + tr("camera")) }, onClick = { more = false; if (!preview) onCamera() })
                                    if (others > 1) {
                                        androidx.compose.material3.DropdownMenuItem(text = { Text("🔀 " + tr("swap")) }, onClick = { more = false; CallManager.swap() })
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(30.dp))
                    }
                    RoundAction("", Icons.Filled.CallEnd, IosRed) { hangup() }
                }
            }
        }
    }
    if (ringing) EdgeLight()
    if (answerFx.value < 1f) {
        val p = answerFx.value
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(IosGreen.copy(alpha = (1f - p) * 0.55f), radius = size.maxDimension * 1.1f * p,
                center = Offset(size.width * 0.72f, size.height * 0.85f))
        }
    }
    if (showRoutes) AudioRouteDialog(audio) { showRoutes = false }
    // close the SIM dialog right after a tap, even if the state update from Telecom comes late
    var simPicked by remember(realCall) { mutableStateOf(false) }
    if (!preview && state == Call.STATE_SELECT_PHONE_ACCOUNT && !simPicked) {
        val sims = remember(realCall) { Sims.forCall(ctx, realCall) }
        var remember0 by remember { mutableStateOf(false) }
        val pick: (Sim) -> Unit = { sim ->
            if (remember0) {
                val idx = Sims.list(ctx).indexOfFirst { it.handle == sim.handle }
                if (idx >= 0) { Prefs.simChoice = idx + 1; Prefs.save() }
            }
            simPicked = true
            try { (realCall ?: CallManager.call.value)?.phoneAccountSelected(sim.handle, false) } catch (_: Exception) {}
        }
        // modern bottom sheet: one big colored card per SIM
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { CallManager.hangup() },
            containerColor = Color(0xFF1C1C22), dragHandle = null) {
            Column(Modifier.fillMaxWidth().padding(20.dp).padding(bottom = 16.dp)) {
                Text(tr("choose_sim"), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(name, color = Color.White.copy(alpha = 0.6f), fontSize = 15.sp, modifier = Modifier.padding(top = 2.dp, bottom = 16.dp))
                val colors = listOf(Color(0xFF0A84FF), Color(0xFFFF9F0A), Color(0xFF30D158))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    sims.forEachIndexed { i, sim ->
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(24.dp))
                                .background(Brush.verticalGradient(listOf(colors[i % 3], colors[i % 3].copy(alpha = 0.65f))))
                                .clickable { pick(sim) }.padding(vertical = 22.dp, horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                                Text("${i + 1}", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(sim.label, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                                modifier = Modifier.padding(top = 10.dp))
                            Text("SIM ${i + 1}", color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
                        }
                    }
                }
                if (sims.isEmpty()) Text(tr("no_sim"), color = Color.White)
                Row(Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(14.dp)).clickable { remember0 = !remember0 }
                    .padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Switch(remember0, { remember0 = it })
                    Text(tr("sim_remember"), color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 12.dp))
                }
                Box(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.08f))
                    .clickable { CallManager.hangup() }.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                    Text(tr("cancel"), color = IosRed, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun AudioRouteDialog(state: CallAudioState?, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val mask = state?.supportedRouteMask ?: 0
    val r = state?.route
    // modern bottom sheet with big tiles: Phone / Speaker / Headset / each Bluetooth device
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFF1C1C22)) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(tr("audio"), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 14.dp))
            @Composable
            fun tile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, act: () -> Unit) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(20.dp))
                        .background(if (selected) androidx.compose.material3.MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.08f))
                        .clickable { act(); onDismiss() }.padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.size(16.dp))
                    Text(label, color = Color.White, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    if (selected) Icon(Icons.Filled.Check, null, tint = Color.White)
                }
            }
            if (mask and CallAudioState.ROUTE_EARPIECE != 0) tile(Icons.Filled.PhoneInTalk, tr("phone_ear"), r == CallAudioState.ROUTE_EARPIECE) { CallManager.route(CallAudioState.ROUTE_EARPIECE) }
            tile(Icons.AutoMirrored.Filled.VolumeUp, tr("speaker"), r == CallAudioState.ROUTE_SPEAKER) { CallManager.route(CallAudioState.ROUTE_SPEAKER) }
            if (mask and CallAudioState.ROUTE_WIRED_HEADSET != 0) tile(Icons.Filled.Headphones, tr("headset"), r == CallAudioState.ROUTE_WIRED_HEADSET) { CallManager.route(CallAudioState.ROUTE_WIRED_HEADSET) }
            val devices = try { state?.supportedBluetoothDevices?.toList() ?: emptyList() } catch (_: Exception) { emptyList() }
            if (devices.isEmpty() && mask and CallAudioState.ROUTE_BLUETOOTH != 0)
                tile(Icons.Filled.Bluetooth, "Bluetooth", r == CallAudioState.ROUTE_BLUETOOTH) { CallManager.route(CallAudioState.ROUTE_BLUETOOTH) }
            devices.forEach { d ->
                val n = try { if (ctx.has(android.Manifest.permission.BLUETOOTH_CONNECT)) d.name else null } catch (_: SecurityException) { null }
                val active = try { state?.activeBluetoothDevice?.address == d.address } catch (_: Exception) { false }
                tile(Icons.Filled.Bluetooth, n ?: "Bluetooth", r == CallAudioState.ROUTE_BLUETOOTH && active) { CallManager.bluetooth(d) }
            }
            if (devices.isEmpty() && mask and CallAudioState.ROUTE_BLUETOOTH == 0)
                tile(Icons.Filled.Bluetooth, tr("bt_settings"), false) {
                    try { ctx.startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
                }
        }
    }
}

/** Compact view shown in the floating picture-in-picture window. */
@Composable
private fun PipView() {
    val call by CallManager.call.collectAsState()
    val state by CallManager.state.collectAsState()
    val ctx = LocalContext.current
    val number = call?.details?.handle?.schemeSpecificPart ?: ""
    val name = remember(number) { lookupName(ctx, number) ?: number }
    var seconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(state, call) {
        while (true) {
            val t0 = call?.details?.connectTimeMillis ?: 0L
            seconds = if (t0 > 0 && state != Call.STATE_DIALING && state != Call.STATE_CONNECTING) ((System.currentTimeMillis() - t0) / 1000).toInt() else 0
            delay(1000)
        }
    }
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(CallBackgrounds[Prefs.callBg].colors)),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Avatar(name, 40.dp)
        Text(name, color = Color.White, fontSize = 14.sp, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
        Text(when (state) { Call.STATE_HOLDING -> tr("on_hold"); Call.STATE_DIALING, Call.STATE_CONNECTING -> tr("calling")
            else -> "%02d:%02d".format(seconds / 60, seconds % 60) },
            color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
        Box(Modifier.padding(top = 6.dp).size(34.dp).clip(CircleShape).background(IosRed)
            .clickable { CallManager.hangup() }, contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.CallEnd, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

/** Avatar with expanding rings. */
@Composable
private fun PulseAvatar(name: String) {
    val t = rememberInfiniteTransition(label = "pulse")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "p")
    Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
        listOf(0f, 0.5f).forEach { off ->
            val f = (p + off) % 1f
            Box(
                Modifier.size(110.dp).scale(1f + f * 0.8f).alpha(1f - f).clip(CircleShape)
                    .background(Accents[Prefs.accent].copy(alpha = 0.5f))
            )
        }
        CallAvatar(name, 110.dp)
    }
}

/** iOS-style "slide to answer" track. */
@Composable
private fun SlideToAnswer(onAnswer: () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            Modifier.padding(horizontal = 30.dp).fillMaxWidth().height(76.dp)
                .glass(RoundedCornerShape(38.dp), Prefs.glassCall)
                .clip(RoundedCornerShape(38.dp)).background(Color.White.copy(alpha = if (Prefs.glassCall) 0.14f else 0.22f))
        ) {
            val density = LocalDensity.current
            val maxPx = with(density) { (maxWidth - 76.dp).toPx() }
            var drag by remember { mutableFloatStateOf(0f) }
            var done by remember { mutableStateOf(false) }
            val x by animateFloatAsState(if (done) maxPx else drag, label = "x")
            val shimmer = rememberInfiniteTransition(label = "s")
            val a by shimmer.animateFloat(0.35f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "a")
            Text(tr("slide"), color = Color.White.copy(alpha = a), fontSize = 19.sp,
                modifier = Modifier.align(Alignment.Center).padding(start = 60.dp).alpha(1f - (x / maxPx).coerceIn(0f, 1f)))
            Box(
                Modifier.absoluteOffset { IntOffset(x.roundToInt(), 0) }.padding(4.dp).size(68.dp)
                    .clip(CircleShape).background(IosGreen)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (drag > maxPx * 0.8f) { done = true; onAnswer() } else drag = 0f
                            },
                            onDragCancel = { drag = 0f }
                        ) { _, d -> drag = (drag + d).coerceIn(0f, maxPx) }
                    },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Phone, null, tint = Color.White, modifier = Modifier.size(32.dp)) }
        }
    }
}

@Composable
private fun RoundAction(label: String, icon: ImageVector, color: Color, bounce: Boolean = false, onClick: () -> Unit) {
    val glassCall = Prefs.glassCall && !Prefs.lite
    val t = rememberInfiniteTransition(label = "b")
    val s by t.animateFloat(1f, if (bounce) 1.12f else 1f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "s")
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(76.dp).scale(s).glass(CircleShape, glassCall).clip(CircleShape)
                .background(if (glassCall) Brush.verticalGradient(listOf(color.copy(alpha = 0.75f), color.copy(alpha = 0.45f)))
                            else Brush.verticalGradient(listOf(color, color)))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Icon(icon, label, tint = Color.White, modifier = Modifier.size(36.dp)) }
        if (label.isNotEmpty()) Text(label, color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun Control(label: String, icon: ImageVector, active: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(70.dp).glass(CircleShape, Prefs.glassCall && !active).clip(CircleShape)
                .background(if (active) Color.White else Color.White.copy(alpha = if (Prefs.glassCall) 0.12f else 0.18f))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Icon(icon, label, tint = if (active) Color.Black else Color.White, modifier = Modifier.size(30.dp)) }
        Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

private fun ringing0(s: Int) = s == Call.STATE_RINGING

@Composable
private fun QuickReplyDialog(onDismiss: () -> Unit, onRemind: (Int) -> Unit, onSend: (String) -> Unit) {
    var custom by remember { mutableStateOf("") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(tr("cancel")) } },
        title = { Text(tr("reply_msg")) },
        text = {
            Column {
                Text(tr("remind_me"), fontSize = 13.sp, color = Color.Gray)
                Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15 to "15m", 60 to "1h", 180 to "3h").forEach { (m, l) ->
                        androidx.compose.material3.FilledTonalButton(onClick = { onRemind(m) }) { Text("⏰ $l") }
                    }
                }
                listOf("qr1", "qr2", "qr3", "qr4").forEach { k ->
                    val t = tr(k)
                    Text(t, fontSize = 16.sp, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .clickable { onSend(t) }.padding(vertical = 12.dp, horizontal = 6.dp))
                }
                androidx.compose.material3.OutlinedTextField(custom, { custom = it }, placeholder = { Text(tr("custom_msg")) },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    trailingIcon = { if (custom.isNotBlank()) androidx.compose.material3.TextButton(onClick = { onSend(custom.trim()) }) { Text(tr("send")) } })
            }
        }
    )
}

/** Wraps the call screen with the chosen open / close animation. */
@Composable
fun CallAnim(onDone: () -> Unit, content: @Composable (exit: () -> Unit) -> Unit) {
    val scope = rememberCoroutineScope()
    val inA = remember { Animatable(if (Prefs.openAnim == 0 || Prefs.lite) 1f else 0f) }
    val outA = remember { Animatable(0f) }
    LaunchedEffect(Unit) { inA.animateTo(1f, tween(if (Prefs.openAnim == 3) 520 else 380)) }
    val exit: () -> Unit = {
        if (Prefs.endAnim == 0 || Prefs.lite) onDone()
        else scope.launch { outA.animateTo(1f, tween(360)); onDone() }
    }
    Box(Modifier.fillMaxSize().background(Color.Black).graphicsLayer {
        val i = inA.value; val o = outA.value
        when (Prefs.openAnim) {
            1 -> translationY = (1f - i) * size.height * 0.35f                    // slide up
            2 -> { scaleX = 0.85f + 0.15f * i; scaleY = scaleX }                 // zoom in
            3 -> { clip = true; shape = CircleShape; scaleX = 0.2f + 0.8f * i * 1.6f; scaleY = scaleX }  // circle reveal
            4 -> rotationY = (1f - i) * 80f                                      // flip
        }
        alpha = i * (1f - o)
        when (Prefs.endAnim) {
            1 -> { scaleX *= 1f - 0.3f * o; scaleY *= 1f - 0.3f * o }            // shrink
            2 -> translationY += o * size.height * 0.4f                           // slide down
            3 -> { rotationZ = o * 25f; scaleX *= 1f - 0.4f * o; scaleY *= 1f - 0.4f * o }  // spin away
        }
    }) { content(exit) }
}

/** Summary shown when a call ends: who, how long, which SIM, and quick actions. Closes by itself. */
@Composable
fun CallEndedView(name: String, number: String, seconds: Int, sim: String?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { delay(7000); onClose() }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF16161E), Color(0xFF0B0B10)))).systemBarsPadding()) {
        Column(Modifier.fillMaxWidth().padding(top = 70.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("📵  " + tr("ended") + if (seconds > 0) "  ·  " + "%02d:%02d".format(seconds / 60, seconds % 60) else "",
                color = IosRed, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.size(18.dp))
            Avatar(name, 96.dp, number)
            Text(name, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 14.dp, start = 24.dp, end = 24.dp))
            if (name != number) Text(number, color = Color.White.copy(alpha = 0.7f), fontSize = 16.sp)
            sim?.let { Text("📶 $it", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp)) }
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 50.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.clip(RoundedCornerShape(16.dp)).clickable {
                Repo.open = Contact(name, number, false)
                try { ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
                onClose()
            }.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Person, null, tint = Color.White, modifier = Modifier.size(28.dp))
                Text(tr("view_contact"), color = Color.White, fontSize = 14.sp)
            }
            Spacer(Modifier.size(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(36.dp)) {
                EndBtn(Icons.Filled.Phone, IosGreen) { onClose(); placeCall(ctx, number) }
                EndBtn(Icons.AutoMirrored.Filled.Message, Color(0xFF2E9BFF)) {
                    try { ctx.startActivity(Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
                    onClose()
                }
                EndBtn(Icons.Filled.Videocam, Color(0xFF1FB15A)) { onClose(); placeCall(ctx, number, video = true) }
            }
            Text(tr("close"), color = Color.White.copy(alpha = 0.6f), fontSize = 15.sp,
                modifier = Modifier.padding(top = 22.dp).clip(RoundedCornerShape(50)).clickable { onClose() }.padding(horizontal = 20.dp, vertical = 8.dp))
        }
    }
}

@Composable
private fun EndBtn(icon: ImageVector, color: Color, onClick: () -> Unit) {
    Box(Modifier.size(66.dp).clip(CircleShape).background(color).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(30.dp))
    }
}

/** Answer style 3: drag the round button up to answer, down to decline. */
@Composable
private fun SwipeUpAnswer(onAnswer: () -> Unit, onDecline: () -> Unit) {
    val scope = rememberCoroutineScope()
    val off = remember { Animatable(0f) }
    val limit = with(androidx.compose.ui.platform.LocalDensity.current) { 140.dp.toPx() }
    val t = rememberInfiniteTransition(label = "sw")
    val hint by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1300), RepeatMode.Restart), label = "h")
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("⌃  " + tr("accept"), color = IosGreen, fontSize = 15.sp, modifier = Modifier.graphicsLayer { alpha = 1f - hint; translationY = -hint * 30f })
        Spacer(Modifier.size(30.dp))
        Box(Modifier.graphicsLayer { translationY = off.value }.size(84.dp).clip(CircleShape)
            .background(lerp(IosGreen, IosRed, (off.value / limit).coerceIn(0f, 1f)))
            .pointerInput(Unit) {
                detectVerticalDragGestures(onDragEnd = {
                    scope.launch {
                        when {
                            off.value < -limit * 0.8f -> onAnswer()
                            off.value > limit * 0.8f -> onDecline()
                        }
                        off.animateTo(0f, spring())
                    }
                }) { _, d -> scope.launch { off.snapTo((off.value + d).coerceIn(-limit, limit)) } }
            }, contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Phone, null, tint = Color.White, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.size(30.dp))
        Text("⌄  " + tr("decline"), color = IosRed.copy(alpha = 0.85f), fontSize = 15.sp)
    }
}

/** Answer style 4: press and hold the button until the ring fills. */
@Composable
private fun HoldToAnswer(onAnswer: () -> Unit, onDecline: () -> Unit) {
    val scope = rememberCoroutineScope()
    val prog = remember { Animatable(0f) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(70.dp)) {
        RoundAction(tr("decline"), Icons.Filled.CallEnd, IosRed) { onDecline() }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(96.dp).pointerInput(Unit) {
                detectTapGestures(onPress = {
                    val job = scope.launch { prog.animateTo(1f, tween(700)); onAnswer() }
                    tryAwaitRelease()
                    if (prog.value < 1f) { job.cancel(); scope.launch { prog.animateTo(0f, tween(200)) } }
                })
            }.drawBehind {
                drawCircle(Color.White.copy(alpha = 0.15f), style = Stroke(6.dp.toPx()))
                drawArc(IosGreen, -90f, 360f * prog.value, false, style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
            }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(76.dp).clip(CircleShape).background(IosGreen), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Phone, null, tint = Color.White, modifier = Modifier.size(34.dp))
                }
            }
            Text(tr("hold_answer"), color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

/** Answer style 5: two big full-width buttons. */
@Composable
private fun BigPill(label: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(50)).background(color).clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(28.dp))
        Text("  $label", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
    }
}
