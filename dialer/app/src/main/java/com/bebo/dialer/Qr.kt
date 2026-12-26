package com.bebo.dialer

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/** vCard text any phone camera understands: scanning offers "Add contact" with name and number. */
fun contactVCard(name: String, number: String): String {
    val n = name.takeIf { it.isNotBlank() && it != number } ?: number
    return "BEGIN:VCARD\nVERSION:3.0\nFN:$n\nN:$n;;;;\nTEL;TYPE=CELL:$number\nEND:VCARD"
}

fun qrBitmap(text: String, size: Int = 720): Bitmap {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size,
        mapOf(EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.MARGIN to 1))
    val px = IntArray(size * size) { i -> if (m.get(i % size, i / size)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
}

@Composable
fun QrDialog(name: String, number: String, onDismiss: () -> Unit) {
    val bmp = remember(name, number) { try { qrBitmap(contactVCard(name, number)) } catch (_: Exception) { null } }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
        title = { Text(name.ifBlank { number }, fontWeight = FontWeight.Bold) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                if (bmp != null) Box(Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp)) {
                    Image(bmp.asImageBitmap(), "QR", Modifier.size(240.dp), filterQuality = FilterQuality.None)
                }
                Text(number, fontSize = 16.sp, modifier = Modifier.padding(top = 10.dp))
                Text(tr("qr_hint"), fontSize = 13.sp, color = Color.Gray, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp))
            }
        }
    )
}
