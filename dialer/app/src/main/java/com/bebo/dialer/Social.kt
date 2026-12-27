package com.bebo.dialer

import android.content.Intent
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Date

/** WhatsApp and Instagram links for the contact page. */
data class WaInfo(val chat: Long?, val voice: Long?, val video: Long?, val pkg: String = "com.whatsapp")

fun whatsappFor(ctx: android.content.Context, contactId: Long, number: String = ""): WaInfo? {
    val tail = Spam.normalize(number)
    if (contactId == 0L && tail.length < 7) return null
    var chat: Long? = null; var voice: Long? = null; var video: Long? = null; var pkg = "com.whatsapp"
    // WhatsApp (and WhatsApp Business) add their own rows to synced contacts. Match them by the
    // contact, or by the number inside WhatsApp's id ("2010…@s.whatsapp.net") when the page was
    // opened from Recents or the keypad and has no contact id.
    val where = StringBuilder("${ContactsContract.Data.MIMETYPE} LIKE ? AND (")
    val args = mutableListOf("%com.whatsapp%")
    if (contactId != 0L) { where.append("${ContactsContract.Data.CONTACT_ID}=?"); args += contactId.toString() }
    if (tail.length >= 7) {
        if (contactId != 0L) where.append(" OR ")
        where.append("${ContactsContract.Data.DATA1} LIKE ?"); args += "%$tail@%"
    }
    where.append(")")
    try {
        ctx.contentResolver.query(ContactsContract.Data.CONTENT_URI,
            arrayOf(ContactsContract.Data._ID, ContactsContract.Data.MIMETYPE),
            where.toString(), args.toTypedArray(), null)?.use { cur ->
            while (cur.moveToNext()) {
                val id = cur.getLong(0); val m = cur.getString(1) ?: ""
                if (m.contains("w4b")) pkg = "com.whatsapp.w4b"
                when {
                    m.endsWith("voip.call") -> voice = id
                    m.endsWith("video.call") -> video = id
                    m.endsWith("profile") -> chat = id
                }
            }
        }
    } catch (_: Exception) { return null }
    return WaInfo(chat, voice, video, pkg)
}

internal fun openData(ctx: android.content.Context, dataId: Long, mime: String, pkg: String = "com.whatsapp") {
    val uri = android.content.ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, dataId)
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_: Exception) { Toast.makeText(ctx, "WhatsApp?", Toast.LENGTH_SHORT).show() }
    }
}

object Insta {
    private fun p(ctx: android.content.Context) = ctx.getSharedPreferences("custom", android.content.Context.MODE_PRIVATE)
    fun get(ctx: android.content.Context, number: String) = p(ctx).getString("ig_" + Spam.normalize(number), "") ?: ""
    fun set(ctx: android.content.Context, number: String, user: String) =
        p(ctx).edit().putString("ig_" + Spam.normalize(number), user.trim().removePrefix("@").substringAfterLast("instagram.com/").trim('/')).apply()
    fun open(ctx: android.content.Context, user: String) {
        val app = Intent(Intent.ACTION_VIEW, Uri.parse("https://ig.me/m/$user")).setPackage("com.instagram.android")
        try { ctx.startActivity(app) } catch (_: Exception) {
            try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://instagram.com/$user"))) } catch (_: Exception) {}
        }
    }
}

/**
 * Opens the WhatsApp chat with this number directly (not just the WhatsApp home screen).
 * Tries the chat link inside WhatsApp itself first, then the contact's WhatsApp row, then the browser link.
 */
fun openWhatsAppChat(ctx: android.content.Context, number: String, wa: WaInfo?, only: String? = null) {
    val phone = intlNumber(ctx, number)
    val pkgs = if (only != null) listOf(only) else listOfNotNull(wa?.pkg, "com.whatsapp", "com.whatsapp.w4b").distinct()
    for (pkg in pkgs) {
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=$phone"))
                .setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: Exception) {}
    }
    if (wa?.chat != null) { openData(ctx, wa.chat, "vnd.android.cursor.item/vnd.com.whatsapp.profile", wa.pkg); return }
    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$phone")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
}

fun isInstalled(ctx: android.content.Context, pkg: String) = try { ctx.packageManager.getPackageInfo(pkg, 0); true } catch (_: Exception) { false }
