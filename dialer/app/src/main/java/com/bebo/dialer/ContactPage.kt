@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.bebo.dialer

import android.content.Intent
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.HideImage
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.QrCode2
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

private val cardShape = RoundedCornerShape(26.dp)

@Composable
private fun Modifier.card(): Modifier = this.themedCard(cardShape)

const val CARD_BG = "bg_card.jpg"
fun personBg(number: String) = "cardbg/" + Spam.normalize(number).ifEmpty { "x" } + ".jpg"

/** WhatsApp entries the WhatsApp app adds to a saved contact (chat / voice / video). */

fun callTypeIcon(type: Int): Pair<ImageVector, Color> = when (type) {
    CallLog.Calls.OUTGOING_TYPE -> Icons.AutoMirrored.Filled.CallMade to IosGreen
    CallLog.Calls.INCOMING_TYPE -> Icons.AutoMirrored.Filled.CallReceived to Color.Gray
    CallLog.Calls.REJECTED_TYPE, CallLog.Calls.BLOCKED_TYPE -> Icons.Filled.Block to Color(0xFF3D7BFF)
    else -> Icons.AutoMirrored.Filled.CallMissed to IosRed
}

fun callTypeText(r: RecentCall): String {
    val label = when (r.type) {
        CallLog.Calls.OUTGOING_TYPE -> trNow("t_out")
        CallLog.Calls.INCOMING_TYPE -> trNow("t_in")
        CallLog.Calls.REJECTED_TYPE -> trNow("t_declined")
        CallLog.Calls.BLOCKED_TYPE -> trNow("t_blocked")
        else -> trNow("t_missed")
    }
    val answered = r.type == CallLog.Calls.OUTGOING_TYPE || r.type == CallLog.Calls.INCOMING_TYPE
    return if (answered && r.duration > 0) "$label, ${formatDuration(r.duration)}" else label
}

/** Full-screen contact page: info, SIM per contact, call/message/video, WhatsApp, history. */
@Composable
fun ContactPage(c: Contact, navBar: (@Composable () -> Unit)? = null, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var showHistory by remember { mutableStateOf(false) }
    BackHandler { if (showHistory) showHistory = false else onClose() }
    val history = remember(c.number, Repo.recents) { Repo.historyFor(c.number) }
    val sims = remember { Sims.list(ctx) }
    var simPick by remember { mutableIntStateOf(ContactSim.get(ctx, c.number)) }
    var simMenu by remember { mutableStateOf(false) }
    val id = remember(c) { if (c.id != 0L) c.id else lookupContactId(ctx, c.number) }
    var starred by remember { Favs.load(ctx); mutableStateOf(Favs.has(c.number) || (Prefs.favPhone && Repo.contacts.any { it.starred && Spam.normalize(it.number) == Spam.normalize(c.number) })) }
    var blocked by remember { mutableStateOf(Spam.isReported(ctx, c.number)) }
    val hasWhatsApp = remember {
        listOf("com.whatsapp", "com.whatsapp.w4b").any {
            try { ctx.packageManager.getPackageInfo(it, 0); true } catch (_: Exception) { false }
        }
    }
    val saved = id != 0L
    val wa = remember(id) { whatsappFor(ctx, id, c.number) }
    var igUser by remember { mutableStateOf(Insta.get(ctx, c.number)) }
    var igEdit by remember { mutableStateOf(false) }
    var showQr by remember { mutableStateOf(false) }
    if (showQr) QrDialog(c.name, c.number) { showQr = false }
    var photoMenu by remember { mutableStateOf(false) }
    var bgMenu by remember { mutableStateOf(false) }
    var hasSong by remember { mutableStateOf(Ringback.hasSong(ctx, c.number)) }
    var songMenu by remember { mutableStateOf(false) }
    val pickSong = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            java.io.File(ctx.filesDir, "songs").mkdirs()
            ctx.getSharedPreferences("custom", android.content.Context.MODE_PRIVATE).edit()
                .remove("pos_" + Ringback.songName(c.number).replace('/', '_')).apply()
            hasSong = Media.save(ctx, uri, Ringback.songName(c.number))
            if (hasSong) Toast.makeText(ctx, trNow("saved"), Toast.LENGTH_SHORT).show()
        }
    }
    val pickBg = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            java.io.File(ctx.filesDir, "cardbg").mkdirs()
            if (Media.save(ctx, uri, personBg(c.number))) Prefs.mediaVersion++
        }
    }
    val pickPhoto = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && Photos.save(ctx, c.number, uri)) Prefs.mediaVersion++
    }
    val pickTone = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { res ->
        @Suppress("DEPRECATION")
        val u: Uri? = res.data?.getParcelableExtra(android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        if (res.resultCode == android.app.Activity.RESULT_OK) try {
            val v = android.content.ContentValues().apply { put(ContactsContract.Contacts.CUSTOM_RINGTONE, u?.toString()) }
            ctx.contentResolver.update(android.content.ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id), v, null, null)
            Toast.makeText(ctx, trNow("saved"), Toast.LENGTH_SHORT).show()
        } catch (_: Exception) { Toast.makeText(ctx, trNow("need_contacts_write"), Toast.LENGTH_SHORT).show() }
    }
    if (igEdit) {
        var t by remember { mutableStateOf(igUser) }
        androidx.compose.material3.AlertDialog(onDismissRequest = { igEdit = false },
            title = { Text("Instagram") },
            text = { Column {
                Text(tr("ig_hint"), fontSize = 13.sp, color = Color.Gray)
                androidx.compose.material3.OutlinedTextField(t, { t = it }, singleLine = true, placeholder = { Text("@username") })
            } },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { Insta.set(ctx, c.number, t); igUser = Insta.get(ctx, c.number); igEdit = false }) { Text(tr("save")) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { igEdit = false }) { Text(tr("cancel")) } })
    }

    val kb = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val fm = androidx.compose.ui.platform.LocalFocusManager.current
    LaunchedEffect(c) { fm.clearFocus(true); kb?.hide() }
    val cardBg by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, Prefs.mediaVersion) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Media.cached(ctx, personBg(c.number)) ?: Media.cached(ctx, CARD_BG) ?: Media.cached(ctx, Media.MAIN) }
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (Prefs.glass) GlassBackdrop()
        cardBg?.let {
            androidx.compose.foundation.Image(it, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = Prefs.dim)))
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = 120.dp)) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(58.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.25f))
                    .clickable { if (showHistory) showHistory = false else onClose() },
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("back"), tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(34.dp))
                }
                if (!showHistory) {
                    Spacer(Modifier.weight(1f))
                    // QR: big and obvious, top right
                    Box(Modifier.size(50.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.25f)).clickable { showQr = true },
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.QrCode2, "QR", tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    // Personalize: Instagram, waiting song, ringtone, background, photo
                    Box(Modifier.size(50.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.25f)).clickable { bgMenu = true },
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.AutoAwesome, tr("personalize"), tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(26.dp))
                    }
                }
                if (showHistory) {
                    Avatar(c.name, 40.dp, c.number)
                    Column(Modifier.padding(start = 10.dp)) {
                        Text(c.name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground, maxLines = 1)
                        Text(c.number, fontSize = 13.sp, color = Color.Gray)
                    }
                }
            }

            if (!showHistory) {
                // ---- header card
                Column(Modifier.padding(horizontal = 14.dp).fillMaxWidth().card().padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(c.name, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val mobileLbl = tr("mobile")
                            val nums = remember(id) { allNumbers(ctx, id).ifEmpty { listOf(mobileLbl to c.number) } }
                            nums.forEach { (label, n) ->
                                Row(Modifier.padding(top = 4.dp).clip(RoundedCornerShape(10.dp))
                                    .combinedClickable(onClick = { placeCall(ctx, n) }, onLongClick = { copyNumber(ctx, n) }),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text("$label  $n", fontSize = 16.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f))
                                    if (nums.size > 1) Icon(Icons.Filled.Phone, null, tint = IosGreen, modifier = Modifier.padding(start = 8.dp).size(18.dp))
                                }
                            }
                        }
                        Box {
                            Box(Modifier.clip(CircleShape).clickable { photoMenu = true }) { Avatar(c.name, 64.dp, c.number) }
                            DropdownMenu(photoMenu, { photoMenu = false }) {
                                DropdownMenuItem({ Text(tr("set_photo")) }, {
                                    photoMenu = false
                                    pickPhoto.launch(androidx.activity.result.PickVisualMediaRequest(
                                        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                                })
                                if (Photos.has(ctx, c.number)) DropdownMenuItem({ Text(tr("remove")) }, {
                                    photoMenu = false; Photos.delete(ctx, c.number); Prefs.mediaVersion++
                                })
                            }
                        }
                    }
                    // SIM pill
                    if (sims.size > 1) Box(Modifier.padding(top = 12.dp)) {
                        Row(
                            Modifier.clip(RoundedCornerShape(20.dp)).background(Color.Gray.copy(alpha = 0.25f))
                                .clickable { simMenu = true }.padding(horizontal = 18.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (simPick == 0) tr("use_default") else "SIM $simPick · ${sims.getOrNull(simPick - 1)?.label ?: ""}",
                                color = MaterialTheme.colorScheme.onBackground, fontSize = 15.sp)
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onBackground)
                        }
                        DropdownMenu(simMenu, { simMenu = false }) {
                            DropdownMenuItem({ Text(tr("use_default")) }, { simPick = 0; ContactSim.set(ctx, c.number, 0); simMenu = false })
                            sims.forEachIndexed { i, s ->
                                DropdownMenuItem({ Text("SIM ${i + 1} · ${s.label}") },
                                    { simPick = i + 1; ContactSim.set(ctx, c.number, i + 1); simMenu = false })
                            }
                        }
                    }
                    // last call
                    history.firstOrNull()?.let { r ->
                        val (ic, col) = callTypeIcon(r.type)
                        Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(ic, null, tint = col, modifier = Modifier.size(18.dp))
                            Text(" " + callTypeText(r), color = col, fontSize = 14.sp)
                        }
                        Text(DateUtils.getRelativeTimeSpanString(r.date).toString() + " · " +
                            DateFormat.getTimeFormat(ctx).format(Date(r.date)), color = Color.Gray, fontSize = 13.sp)
                    }
                    // actions
                    Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        RoundBtn(Icons.Filled.Phone, IosGreen, tr("call")) { placeCall(ctx, c.number) }
                        RoundBtn(Icons.AutoMirrored.Filled.Message, Color(0xFF2E9BFF), tr("message")) {
                            try { ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + c.number))) } catch (_: Exception) {}
                        }
                        RoundBtn(Icons.Filled.Videocam, Color(0xFF1FB15A), tr("video")) { placeCall(ctx, c.number, video = true) }
                    }
                }

                if (hasWhatsApp) Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp).fillMaxWidth().card()) {
                    Row(Modifier.fillMaxWidth().clickable {
                        openWhatsAppChat(ctx, c.number, wa)
                    }.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("WhatsApp", fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
                            val st = when { wa == null -> tr("wa_unknown"); wa!!.chat != null || wa!!.voice != null -> "✓ " + tr("wa_yes"); else -> tr("wa_no") }
                            Text(st, fontSize = 13.sp, color = if (wa?.chat != null || wa?.voice != null) IosGreen else Color.Gray)
                        }
                        // both WhatsApp and WhatsApp Business installed: one icon each, so the phone doesn't pick for you
                        val both = remember { isInstalled(ctx, "com.whatsapp") && isInstalled(ctx, "com.whatsapp.w4b") }
                        if (both) {
                            Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF25D366))
                                .clickable { openWhatsAppChat(ctx, c.number, wa, "com.whatsapp") }, contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Filled.Message, "WhatsApp", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.size(10.dp))
                            Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF128C7E))
                                .clickable { openWhatsAppChat(ctx, c.number, wa, "com.whatsapp.w4b") }, contentAlignment = Alignment.Center) {
                                Text("B", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            }
                        } else Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF25D366)), contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.Message, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    if (wa?.voice != null || wa?.video != null) Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        wa!!.voice?.let { v -> RoundBtn(Icons.Filled.Phone, Color(0xFF25D366), "WhatsApp") { openData(ctx, v, "vnd.android.cursor.item/vnd.com.whatsapp.voip.call", wa!!.pkg) } }
                        wa!!.video?.let { v -> RoundBtn(Icons.Filled.Videocam, Color(0xFF25D366), "WhatsApp video") { openData(ctx, v, "vnd.android.cursor.item/vnd.com.whatsapp.video.call", wa!!.pkg) } }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(tr("history"), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 60.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(30.dp))
                        .background(Color.Gray.copy(alpha = 0.25f)).clickable { showHistory = true }.padding(vertical = 16.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            } else {
                // ---- history grouped by day
                if (history.isEmpty()) Text(tr("no_recent"), color = Color.Gray, modifier = Modifier.padding(24.dp))
                history.groupBy { DateUtils.formatDateTime(ctx, it.date, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY) }
                    .forEach { (day, calls) ->
                        Text(day, color = Color.Gray, fontSize = 14.sp, modifier = Modifier.padding(start = 26.dp, top = 14.dp, bottom = 8.dp))
                        Column(Modifier.padding(horizontal = 14.dp).fillMaxWidth().card()) {
                            calls.forEachIndexed { i, r ->
                                val (ic, col) = callTypeIcon(r.type)
                                Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                                    Text(DateFormat.getTimeFormat(ctx).format(Date(r.date)), fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(ic, null, tint = col, modifier = Modifier.size(18.dp))
                                        Text(" " + callTypeText(r), color = col, fontSize = 15.sp)
                                    }
                                }
                                if (i < calls.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = Color.Gray.copy(alpha = 0.25f))
                            }
                        }
                    }
            }
        }


        if (bgMenu) androidx.compose.material3.ModalBottomSheet(onDismissRequest = { bgMenu = false; Ringback.stop() }) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                Text(tr("personalize"), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
                // Instagram (linked by hand: Instagram doesn't let apps look people up by phone number)
                Row(Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp))
                    .combinedClick(onClick = { if (igUser.isBlank()) igEdit = true else Insta.open(ctx, igUser) }, onLong = { igEdit = true })
                    .padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Instagram", fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text(if (igUser.isBlank()) tr("ig_link") else "@$igUser · " + tr("ig_open"), fontSize = 13.sp, color = Color.Gray)
                    }
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                        .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFFEDA75), Color(0xFFD62976), Color(0xFF4F5BD5)))),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Videocam, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }

                // Waiting song: plays in your ear while you wait for this person to answer
                Box(Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp)) {
                    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).clickable { if (hasSong) songMenu = true else pickSong.launch(arrayOf("audio/*")) }
                        .padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("🎧 " + tr("waiting_song"), fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
                            Text(tr(if (hasSong) "waiting_song_on" else "waiting_song_hint"), fontSize = 13.sp,
                                color = if (hasSong) IosGreen else Color.Gray)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Color.Gray)
                    }
                    DropdownMenu(songMenu, { songMenu = false; Ringback.stop() }) {
                        DropdownMenuItem({ Text("▶ " + tr("listen")) }, { Ringback.start(ctx, preview = true, songFile = Ringback.songName(c.number)) })
                        DropdownMenuItem({ Text(tr("change")) }, { songMenu = false; Ringback.stop(); pickSong.launch(arrayOf("audio/*")) })
                        DropdownMenuItem({ Text(tr("remove"), color = IosRed) }, {
                            songMenu = false; Ringback.stop(); Media.delete(ctx, Ringback.songName(c.number)); hasSong = false
                        })
                    }
                }

                // Ringtone for this contact
                if (saved) Row(Modifier.padding(14.dp).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).clickable {
                    pickTone.launch(Intent(android.media.RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TYPE, android.media.RingtoneManager.TYPE_RINGTONE)
                        .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TITLE, c.name))
                }.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("contact_tone"), fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Color.Gray)
                } else Spacer(Modifier.height(14.dp))


                SheetRow(Icons.Filled.Wallpaper, tr("person_bg")) {
                    bgMenu = false
                    pickBg.launch(androidx.activity.result.PickVisualMediaRequest(
                        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                if (Media.exists(ctx, personBg(c.number))) SheetRow(Icons.Filled.HideImage, tr("person_bg_remove")) {
                    bgMenu = false; Media.delete(ctx, personBg(c.number)); Prefs.mediaVersion++
                }
                SheetRow(Icons.Filled.AddAPhoto, tr("set_photo")) {
                    bgMenu = false
                    pickPhoto.launch(androidx.activity.result.PickVisualMediaRequest(
                        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            }
        }
        // ---- bottom bar
        Column(Modifier.align(Alignment.BottomCenter).then(if (navBar == null) Modifier.navigationBarsPadding() else Modifier)) {
        Row(
            Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                .fillMaxWidth().themedCard(RoundedCornerShape(30.dp)).background(Color.Black.copy(alpha = if (Prefs.themeStyle == 0) 0f else 0.35f))
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            BarBtn(if (starred) Icons.Filled.Star else Icons.Filled.StarBorder, tr("favorites"),
                if (starred) Color(0xFFFFCC00) else null) {
                val key = Spam.normalize(c.number)
                val phoneStar = Repo.contacts.any { it.starred && Spam.normalize(it.number) == key }
                if (starred) {
                    if (Favs.has(c.number)) Favs.toggle(ctx, c)
                    if (phoneStar) {  // starred in the phone's own contacts: un-star it there too
                        if (setStarred(ctx, id, false)) Repo.contacts = Repo.contacts.map { if (Spam.normalize(it.number) == key) it.copy(starred = false) else it }
                        else Toast.makeText(ctx, trNow("need_contacts_write"), Toast.LENGTH_SHORT).show()
                    }
                } else Favs.toggle(ctx, c)
                starred = !starred
            }
            if (saved) BarBtn(Icons.Filled.Edit, tr("edit")) {
                try {
                    ctx.startActivity(Intent(Intent.ACTION_EDIT,
                        android.content.ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id)))
                } catch (_: Exception) {}
            } else BarBtn(Icons.Filled.PersonAdd, tr("add_contact")) {
                try {
                    ctx.startActivity(Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI)
                        .putExtra(ContactsContract.Intents.Insert.PHONE, c.number))
                } catch (_: Exception) {}
            }
            BarBtn(Icons.Filled.Share, tr("share")) {
                val text = "${c.name}\n${c.number}"
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
            }
            BarBtn(Icons.Filled.Block, tr(if (blocked) "unblock" else "block"), if (blocked) IosRed else null) {
                blocked = !blocked
                Spam.setReported(ctx, c.number, blocked)
                if (blocked) { Prefs.autoBlockSpam = true; Prefs.save() }
                Toast.makeText(ctx, trNow(if (blocked) "blocked_note" else "unreported"), Toast.LENGTH_SHORT).show()
            }
        }
        navBar?.invoke()
        }
    }
}

@Composable
private fun RoundBtn(icon: ImageVector, color: Color, label: String, onClick: () -> Unit) {
    Box(Modifier.size(60.dp).clip(CircleShape).background(Color.Gray.copy(alpha = 0.22f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = color, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun BarBtn(icon: ImageVector, label: String, tint: Color? = null, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, label, tint = tint ?: MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun Modifier.combinedClick(onClick: () -> Unit, onLong: () -> Unit) =
    this.then(Modifier.combinedClickable(onClick = onClick, onLongClick = onLong))

@Suppress("unused") private val keepWidth = Modifier.width(0.dp)

@Composable
private fun SheetRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick)
        .padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Text(label, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 14.dp))
    }
}
