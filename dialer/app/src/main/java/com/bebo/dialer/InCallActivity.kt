package com.bebo.dialer

import android.os.Bundle
import android.telecom.Call
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

class InCallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Prefs.init(this)
        enableEdgeToEdge()
        setContent { DialerTheme { InCallScreen { finish() } } }
    }
}

@Composable
fun InCallScreen(onFinish: () -> Unit) {
    val ctx = LocalContext.current
    val call by CallManager.call.collectAsState()
    val state by CallManager.state.collectAsState()
    val muted by CallManager.muted.collectAsState()
    val speaker by CallManager.speaker.collectAsState()
    var showKeys by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(0) }
    var dtmf by remember { mutableStateOf("") }

    var number by remember { mutableStateOf("") }
    LaunchedEffect(call) {
        val n = call?.details?.handle?.schemeSpecificPart
        if (n != null) number = n
        if (call == null) { delay(900); onFinish() }
    }
    val name = remember(number) { lookupName(ctx, number) ?: number.ifEmpty { "Unknown" } }
    LaunchedEffect(state) {
        if (state == Call.STATE_ACTIVE) while (true) { delay(1000); seconds++ }
    }

    val status = when {
        call == null || state == Call.STATE_DISCONNECTED -> "Call ended"
        state == Call.STATE_RINGING -> "incoming call…"
        state == Call.STATE_DIALING || state == Call.STATE_CONNECTING -> "calling…"
        state == Call.STATE_HOLDING -> "on hold"
        state == Call.STATE_ACTIVE -> "%02d:%02d".format(seconds / 60, seconds % 60)
        else -> ""
    }
    val ringing = state == Call.STATE_RINGING

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(CallBackgrounds[Prefs.callBg].colors))
            .systemBarsPadding()
    ) {
        Column(
            Modifier.fillMaxWidth().padding(top = 60.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!showKeys) {
                Avatar(name, 96.dp)
                Spacer(Modifier.height(16.dp))
            }
            Text(if (showKeys && dtmf.isNotEmpty()) dtmf else name, color = Color.White,
                fontSize = 32.sp, fontWeight = FontWeight.Normal, maxLines = 1,
                modifier = Modifier.padding(horizontal = 20.dp))
            Text(status, color = Color.White.copy(alpha = 0.75f), fontSize = 18.sp)
        }

        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 50.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (ringing) {
                Row(horizontalArrangement = Arrangement.spacedBy(110.dp)) {
                    RoundAction("Decline", Icons.Filled.CallEnd, IosRed) { CallManager.hangup() }
                    RoundAction("Accept", Icons.Filled.Phone, IosGreen) { CallManager.answer() }
                }
            } else {
                if (showKeys) {
                    Keys.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                            row.forEach { (d, l) ->
                                KeyButton(d, l, dark = true, onDark = true, size = 72.dp) {
                                    dtmf += d; CallManager.dtmf(d[0])
                                }
                            }
                        }
                    }
                    Text("Hide", color = Color.White, fontSize = 17.sp,
                        modifier = Modifier.padding(12.dp).clickable { showKeys = false })
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                        Control("mute", Icons.Filled.MicOff, muted) { CallManager.setMuted(!muted) }
                        Control("keypad", Icons.Filled.Dialpad, false) { showKeys = true }
                        Control("speaker", Icons.AutoMirrored.Filled.VolumeUp, speaker) { CallManager.setSpeaker(!speaker) }
                    }
                    Spacer(Modifier.height(22.dp))
                    Control("hold", Icons.Filled.Pause, state == Call.STATE_HOLDING) { CallManager.toggleHold() }
                    Spacer(Modifier.height(30.dp))
                }
                RoundAction("", Icons.Filled.CallEnd, IosRed) { CallManager.hangup() }
            }
        }
    }
}

@Composable
private fun RoundAction(label: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(76.dp).clip(CircleShape).background(color).clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Icon(icon, label, tint = Color.White, modifier = Modifier.size(36.dp)) }
        if (label.isNotEmpty()) Text(label, color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun Control(label: String, icon: ImageVector, active: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(76.dp).clip(CircleShape)
                .background(if (active) Color.White else Color.White.copy(alpha = 0.18f))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Icon(icon, label, tint = if (active) Color.Black else Color.White, modifier = Modifier.size(32.dp)) }
        Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    }
}
