package com.bebo.dialer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** Contact card: info + call with a chosen SIM, message, copy. */
@Composable
fun ContactSheet(c: Contact, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val sims = remember { Sims.list(ctx) }
    val spam = remember { Spam.isReported(ctx, c.number) }
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp))
                .background(if (Prefs.glass) Color(0xEE1A1A2E) else MaterialTheme.colorScheme.surfaceVariant)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Avatar(c.name, 92.dp)
            Text(c.name, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 12.dp))
            Text(c.number, fontSize = 17.sp, color = Color.Gray)
            if (c.starred) Text("★ " + tr("favorites"), color = Color(0xFFFFCC00), fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
            if (spam) Text("⚠ " + tr("spam"), color = IosRed, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))

            Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (sims.size <= 1) {
                    ActionRow(Icons.Filled.Phone, tr("call"), IosGreen) { placeCall(ctx, c.number); onClose() }
                } else sims.forEachIndexed { i, s ->
                    ActionRow(Icons.Filled.Phone, "${tr("call")} · ${i + 1}  ${s.label}", IosGreen) {
                        placeCall(ctx, c.number, s.handle); onClose()
                    }
                }
                ActionRow(Icons.AutoMirrored.Filled.Message, tr("message"), MaterialTheme.colorScheme.primary) {
                    try { ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + c.number))) } catch (_: Exception) {}
                }
                ActionRow(Icons.Filled.ContentCopy, tr("copy"), Color.Gray) {
                    ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("number", c.number))
                    Toast.makeText(ctx, c.number, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.16f))
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
        Text(label, color = MaterialTheme.colorScheme.onBackground, fontSize = 16.sp)
    }
}
