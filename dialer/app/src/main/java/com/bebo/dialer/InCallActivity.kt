package com.bebo.dialer

import android.os.Bundle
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Prefs.init(this)
        enableEdgeToEdge()
        val preview = intent.getBooleanExtra("preview", false)
        setContent { DialerTheme { InCallScreen(preview) { finish() } } }
    }
}

@Composable
fun InCallScreen(preview: Boolean, onFinish: () -> Unit) {
    val ctx = LocalContext.current
    val realCall by CallManager.call.collectAsState()
    val realState by CallManager.state.collectAsState()
    val muted by CallManager.muted.collectAsState()
    val speaker by CallManager.speaker.collectAsState()
    var previewState by remember { mutableIntStateOf(Call.STATE_RINGING) }
    var showKeys by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(0) }
    var dtmf by remember { mutableStateOf("") }
    var number by remember { mutableStateOf("") }

    val state = if (preview) previewState else realState
    val hasCall = preview || realCall != null

    LaunchedEffect(realCall) {
        if (preview) return@LaunchedEffect
        val n = realCall?.details?.handle?.schemeSpecificPart
        if (n != null) number = n
        if (realCall == null) { delay(900); onFinish() }
    }
    val name = if (preview) "Bebo" else remember(number) { lookupName(ctx, number) ?: number.ifEmpty { trNow("unknown") } }
    LaunchedEffect(state) {
        if (state == Call.STATE_ACTIVE) while (true) { delay(1000); seconds++ }
    }

    LaunchedEffect(preview) {
        if (preview && Prefs.announceCaller) { Speech.init(ctx); delay(600); if (previewState == Call.STATE_RINGING) Speech.say("Bebo ${trNow("is_calling")}") }
    }
    val answer: () -> Unit = { if (preview) previewState = Call.STATE_ACTIVE else CallManager.answer() }
    val hangup: () -> Unit = {
        if (preview) { previewState = Call.STATE_DISCONNECTED; onFinish() } else CallManager.hangup()
    }

    val status = when {
        !hasCall || state == Call.STATE_DISCONNECTED -> tr("ended")
        state == Call.STATE_RINGING -> tr("incoming")
        state == Call.STATE_DIALING || state == Call.STATE_CONNECTING -> tr("calling")
        state == Call.STATE_HOLDING -> tr("on_hold")
        state == Call.STATE_ACTIVE -> "%02d:%02d".format(seconds / 60, seconds % 60)
        else -> ""
    }
    val ringing = state == Call.STATE_RINGING
    val videoFile = remember(Prefs.mediaVersion) { Media.file(ctx, Media.VIDEO).takeIf { it.exists() } }
    val hasPhoto = remember(Prefs.mediaVersion) { Media.exists(ctx, Media.CALL) }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(CallBackgrounds[Prefs.callBg].colors))) {
        // Background layers: video while ringing (if set), otherwise photo (if set), otherwise gradient.
        if (ringing && videoFile != null) {
            VideoBackground(videoFile, Prefs.videoSound)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = Prefs.dim * 0.6f)))
        } else if (hasPhoto) {
            PhotoBackground(Media.CALL)
        }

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
                if (ringing && Prefs.incomingStyle == 2) {
                    PulseAvatar(name)
                } else if (!showKeys) {
                    Avatar(name, 96.dp)
                }
                Spacer(Modifier.height(16.dp))
                Text(if (showKeys && dtmf.isNotEmpty()) dtmf else name, color = Color.White,
                    fontSize = 34.sp, maxLines = 1, modifier = Modifier.padding(horizontal = 20.dp))
                Text(status, color = Color.White.copy(alpha = 0.8f), fontSize = 18.sp)
            }

            Column(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 50.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (ringing) {
                    when (Prefs.incomingStyle) {
                        1 -> {
                            Text(tr("decline"), color = Color.White, fontSize = 17.sp,
                                modifier = Modifier.padding(bottom = 30.dp).clickable { hangup() })
                            SlideToAnswer(answer)
                        }
                        else -> Row(horizontalArrangement = Arrangement.spacedBy(110.dp)) {
                            RoundAction(tr("decline"), Icons.Filled.CallEnd, IosRed, bounce = Prefs.incomingStyle == 2) { hangup() }
                            RoundAction(tr("accept"), Icons.Filled.Phone, IosGreen, bounce = Prefs.incomingStyle == 2) { answer() }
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
                        Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                            Control(tr("mute"), Icons.Filled.MicOff, muted) { CallManager.setMuted(!muted) }
                            Control(tr("keypad"), Icons.Filled.Dialpad, false) { showKeys = true }
                            Control(tr("speaker"), Icons.AutoMirrored.Filled.VolumeUp, speaker) { CallManager.setSpeaker(!speaker) }
                        }
                        Spacer(Modifier.height(22.dp))
                        Control(tr("hold"), Icons.Filled.Pause, state == Call.STATE_HOLDING) {
                            if (preview) previewState = if (previewState == Call.STATE_HOLDING) Call.STATE_ACTIVE else Call.STATE_HOLDING
                            else CallManager.toggleHold()
                        }
                        Spacer(Modifier.height(30.dp))
                    }
                    RoundAction("", Icons.Filled.CallEnd, IosRed) { hangup() }
                }
            }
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
        Avatar(name, 110.dp)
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
    val t = rememberInfiniteTransition(label = "b")
    val s by t.animateFloat(1f, if (bounce) 1.12f else 1f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "s")
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(76.dp).scale(s).glass(CircleShape, Prefs.glassCall).clip(CircleShape)
                .background(if (Prefs.glassCall) Brush.verticalGradient(listOf(color.copy(alpha = 0.75f), color.copy(alpha = 0.45f)))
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
            Modifier.size(76.dp).glass(CircleShape, Prefs.glassCall && !active).clip(CircleShape)
                .background(if (active) Color.White else Color.White.copy(alpha = if (Prefs.glassCall) 0.12f else 0.18f))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Icon(icon, label, tint = if (active) Color.Black else Color.White, modifier = Modifier.size(32.dp)) }
        Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    }
}
