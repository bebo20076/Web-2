package com.bebo.dialer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * First-run screen: says plainly what each permission is for before Android asks for it
 * (Google Play's "prominent disclosure" for call log and contacts).
 */
object Onboarding {
    private const val KEY = "onboarded"
    fun done(ctx: android.content.Context) = ctx.getSharedPreferences("custom", 0).getBoolean(KEY, false)
    fun finish(ctx: android.content.Context) = ctx.getSharedPreferences("custom", 0).edit().putBoolean(KEY, true).apply()
}

@Composable
fun OnboardingScreen(onContinue: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF2A1060), Color(0xFF1B2A8C), Color(0xFF0E5BD8))))) {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(24.dp))
            Box(Modifier.size(88.dp).clip(RoundedCornerShape(26.dp)).background(Color.White.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center) {
                Text("d", color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(16.dp))
            Text(tr("ob_title"), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(tr("ob_sub"), color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp,
                modifier = Modifier.padding(top = 6.dp, bottom = 22.dp))
            Item(Icons.Filled.Phone, tr("ob_phone"), tr("ob_phone_d"))
            Item(Icons.Filled.History, tr("ob_log"), tr("ob_log_d"))
            Item(Icons.Filled.Contacts, tr("ob_contacts"), tr("ob_contacts_d"))
            Item(Icons.Filled.Notifications, tr("ob_notif"), tr("ob_notif_d"))
            Item(Icons.Filled.Mic, tr("ob_mic"), tr("ob_mic_d"))
            Item(Icons.Filled.Lock, tr("ob_privacy"), tr("ob_privacy_d"))
            Spacer(Modifier.height(20.dp))
            Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF2A1060))) {
                Text(tr("ob_continue"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Item(icon: ImageVector, title: String, desc: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(18.dp))
        .background(Color.White.copy(alpha = 0.10f)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.padding(start = 14.dp)) {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(desc, color = Color.White.copy(alpha = 0.78f), fontSize = 13.sp)
        }
    }
}
