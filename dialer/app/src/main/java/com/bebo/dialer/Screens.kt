@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.bebo.dialer

import androidx.compose.material3.*

import android.provider.CallLog
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LargeTitle(text: String) {
    Text(text, fontSize = 34.sp, fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp))
}

@Composable
fun Empty(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = Color.Gray)
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun ContactRow(name: String, sub: String, subColor: Color = Color.Gray, trailing: String = "",
               icon: (@Composable () -> Unit)? = null, badge: String = "", onLong: (() -> Unit)? = null, number: String? = null,
               onClick: () -> Unit) {
    if (number.isNullOrBlank()) { ContactRowBody(name, sub, subColor, trailing, icon, badge, onLong, number, onClick); return }
    // Swipe right on a row to call straight away (asks which SIM if there are two).
    val ctx = LocalContext.current
    var pickSim by remember { mutableStateOf<List<Sim>?>(null) }
    val state = rememberSwipeToDismissBoxState(confirmValueChange = {
        if (it == SwipeToDismissBoxValue.StartToEnd) {
            val sims = Sims.list(ctx)
            if (sims.size > 1 && Prefs.simChoice == 0 && ContactSim.get(ctx, number) <= 0) pickSim = sims else placeCall(ctx, number)
        }
        false
    })
    pickSim?.let { sims ->
        AlertDialog(onDismissRequest = { pickSim = null }, title = { Text(name) },
            text = { Column { sims.forEach { s -> TextButton(onClick = { pickSim = null; placeCall(ctx, number, s.handle) }) { Text("📞 " + s.label, fontSize = 17.sp) } } } },
            confirmButton = {}, dismissButton = { TextButton(onClick = { pickSim = null }) { Text(tr("cancel")) } })
    }
    SwipeToDismissBox(state, enableDismissFromEndToStart = false, backgroundContent = {
        if (state.dismissDirection == SwipeToDismissBoxValue.StartToEnd)
            Box(Modifier.fillMaxSize().background(IosGreen).padding(start = 24.dp), contentAlignment = Alignment.CenterStart) {
                Icon(Icons.Filled.Phone, null, tint = Color.White)
            }
    }) {
        // transparent at rest so the theme/wallpaper shows through; only solid while sliding
        val sliding = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
        Box(Modifier.background(if (sliding) MaterialTheme.colorScheme.background else Color.Transparent)) {
            ContactRowBody(name, sub, subColor, trailing, icon, badge, onLong, number, onClick)
        }
    }
}

@Composable
private fun ContactRowBody(name: String, sub: String, subColor: Color, trailing: String,
               icon: (@Composable () -> Unit)?, badge: String, onLong: (() -> Unit)?, number: String?,
               onClick: () -> Unit) {
    val ctx0 = LocalContext.current
    val st = Prefs.contactStyle
    val cardBg = if (Prefs.themeStyle == 0 && !isDark()) Color.Black.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.10f)
    // 3 = each row in its own rounded card, 4 = big photos, 5 = pill rows with the time in a bubble
    val outer = when (st) {
        3 -> Modifier.padding(horizontal = 12.dp, vertical = 4.dp).clip(RoundedCornerShape(20.dp)).background(cardBg)
        5 -> Modifier.padding(horizontal = 10.dp, vertical = 3.dp).clip(RoundedCornerShape(50)).background(cardBg)
        else -> Modifier
    }
    Row(
        Modifier.fillMaxWidth().then(outer).combinedClickable(onClick = onClick,
            onLongClick = onLong ?: number?.takeIf { it.isNotBlank() }?.let { n -> { copyNumber(ctx0, n) } })
            .padding(horizontal = if (st == 5) 8.dp else 16.dp, vertical = when (st) { 2 -> 5.dp; 4 -> 12.dp; 5 -> 6.dp; else -> 8.dp }),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (st != 2) {
            Avatar(name, size = when (st) { 4 -> 60.dp; 5 -> 42.dp; else -> 44.dp }, number = number)
            Spacer(Modifier.width(if (st == 4) 16.dp else 12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = if (st == 4) 19.sp else 17.sp, fontWeight = if (st == 4) FontWeight.SemiBold else null,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (subColor == IosRed) IosRed else MaterialTheme.colorScheme.onBackground)
            Row(verticalAlignment = Alignment.CenterVertically) {
                icon?.invoke()
                Text(sub, fontSize = 14.sp, color = Color.Gray, maxLines = 1)
                if (badge.isNotEmpty()) Text("  ⚠ $badge", fontSize = 13.sp, color = IosRed, fontWeight = FontWeight.Bold)
            }
        }
        if (trailing.isNotEmpty()) {
            if (st == 5) Text(trailing, fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    .padding(horizontal = 10.dp, vertical = 4.dp))
            else Text(trailing, fontSize = 14.sp, color = Color.Gray)
        }
    }
}

@Composable
fun FavoritesScreen(refresh: Int) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { Favs.load(ctx) }
    val list = if (!Prefs.favPhone) Favs.items else
        (Favs.items + Repo.contacts.filter { it.starred && !Favs.has(it.number) }).distinctBy { Spam.normalize(it.number) }.sortedBy { it.name.lowercase() }
    var adding by remember { mutableStateOf(false) }
    if (adding) FavPicker { adding = false }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { LargeTitle(tr("favorites")) }
            IconButton(onClick = { adding = true }, modifier = Modifier.padding(end = 8.dp)) {
                Icon(Icons.Filled.Add, tr("add_contact"), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
            }
        }
        if (list.isEmpty()) Empty(tr("no_fav"))
        val open: (Contact) -> Unit = { c -> if (Prefs.favTapCall) placeCall(ctx, c.number) else Repo.open = c }
        if (Prefs.favCards) FavCards(list, onLong = { Repo.open = it }, onClick = open)
        else if (Prefs.contactStyle == 1) ContactGrid(list, open)
        else LazyColumn {
            items(list) { c -> ContactRow(c.name, c.number, number = c.number, onLong = { Repo.open = c }) { open(c) } }
        }
    }
}

@Composable
fun RecentsScreen(refresh: Int) {
    val ctx = LocalContext.current
    val list = Repo.recents
    var missedOnly by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val isMissed = { r: RecentCall -> r.type == CallLog.Calls.MISSED_TYPE || r.type == CallLog.Calls.REJECTED_TYPE }
    val visible = list.filter { it.date > Prefs.hideBefore && !(isMissed(it) && it.date <= Prefs.hideMissedBefore) }
    val shown = if (missedOnly && Prefs.missedTab) visible.filter { isMissed(it) } else visible
    Column {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(52.dp))  // same width as the ⋮ button, so All/Missed sits in the true middle
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (Prefs.missedTab) Segmented(listOf(tr("all"), tr("missed")), if (missedOnly) 1 else 0) { missedOnly = it == 1 }
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, null, tint = MaterialTheme.colorScheme.onBackground)
                }
                androidx.compose.material3.DropdownMenu(menu, { menu = false }) {
                    androidx.compose.material3.DropdownMenuItem({ Text(tr("clear_missed")) }, {
                        Prefs.hideMissedBefore = System.currentTimeMillis(); Prefs.save(); menu = false })
                    androidx.compose.material3.DropdownMenuItem({ Text(tr("clear_all")) }, {
                        Prefs.hideBefore = System.currentTimeMillis(); Prefs.save(); menu = false })
                    if (Prefs.hideBefore > 0 || Prefs.hideMissedBefore > 0)
                        androidx.compose.material3.DropdownMenuItem({ Text(tr("show_hidden")) }, {
                            Prefs.hideBefore = 0; Prefs.hideMissedBefore = 0; Prefs.save(); menu = false })
                    androidx.compose.material3.DropdownMenuItem({ Text(tr(if (Prefs.missedTab) "hide_missed_tab" else "show_missed_tab")) }, {
                        Prefs.missedTab = !Prefs.missedTab; missedOnly = false; Prefs.save(); menu = false })
                }
            }
        }
        LargeTitle(tr("recents"))
        if (shown.isEmpty()) Empty(tr("no_recent"))
        LazyColumn {
            items(shown) { r ->
                val missed = r.type == CallLog.Calls.MISSED_TYPE || r.type == CallLog.Calls.REJECTED_TYPE
                val icon = when (r.type) {
                    CallLog.Calls.OUTGOING_TYPE -> Icons.AutoMirrored.Filled.CallMade
                    CallLog.Calls.INCOMING_TYPE -> Icons.AutoMirrored.Filled.CallReceived
                    else -> Icons.AutoMirrored.Filled.CallMissed
                }
                ContactRow(
                    name = r.name?.takeIf { it.isNotBlank() } ?: r.number.ifEmpty { tr("unknown") },
                    sub = if (r.name.isNullOrBlank()) tr("phone") else r.number,
                    subColor = if (missed) IosRed else Color.Gray,
                    trailing = DateUtils.getRelativeTimeSpanString(r.date).toString(),
                    icon = { Icon(icon, null, tint = Color.Gray, modifier = Modifier.size(14.dp).padding(end = 2.dp)) },
                    badge = if (remember(r.number, Prefs.mediaVersion) { Spam.isReported(ctx, r.number) }) tr("spam") else "",
                    number = r.number,
                    onLong = {
                        val now = !Spam.isReported(ctx, r.number)
                        Spam.setReported(ctx, r.number, now)
                        android.widget.Toast.makeText(ctx, trNow(if (now) "reported" else "unreported"), android.widget.Toast.LENGTH_SHORT).show()
                    },
                ) {
                    Repo.open = Contact(r.name?.takeIf { it.isNotBlank() } ?: r.number, r.number, false)
                }
                HorizontalDivider(Modifier.padding(start = 72.dp), color = Color.Gray.copy(alpha = 0.2f))
            }
        }
    }
}

@Composable
fun ContactsScreen(refresh: Int) {
    val ctx = LocalContext.current
    val list = Repo.contacts
    var query by remember { mutableStateOf("") }
    val digits = query.filter { it.isDigit() }
    val shown = list.filter {
        query.isBlank() || nameMatches(it.name, query) ||
            (digits.isNotEmpty() && it.number.filter { d -> d.isDigit() }.contains(digits))
    }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { LargeTitle(tr("contacts")) }
            IconButton(onClick = { newContact(ctx, null) }, modifier = Modifier.padding(end = 8.dp)) {
                Icon(Icons.Filled.Add, tr("new_contact"), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
            }
        }
        TextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text(tr("search")) },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).glass(RoundedCornerShape(12.dp))
        )
        if (shown.isEmpty()) Empty(tr("no_contacts"))
        if (Prefs.contactStyle == 1) ContactGrid(shown) { Repo.open = it }
        else LazyColumn {
            var last = ""
            shown.forEach { c ->
                val letter = c.name.first().uppercase().let { if (it[0].isLetter()) it else "#" }
                if (letter != last) {
                    last = letter
                    item {
                        Text(letter, fontWeight = FontWeight.Bold, color = Color.Gray,
                            modifier = Modifier.fillMaxWidth()
                                .background(if (Prefs.glass) Color.White.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 16.dp, vertical = 2.dp))
                    }
                }
                item { ContactRow(c.name, c.number, number = c.number) { Repo.open = c } }
            }
        }
    }
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.glass(RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(2.dp)
    ) {
        options.forEachIndexed { i, s ->
            val sel = i == selected
            Box(
                Modifier.clip(RoundedCornerShape(7.dp))
                    .background(if (sel) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { onSelect(i) }.padding(horizontal = if (options.size > 3) 10.dp else 18.dp, vertical = 6.dp)
            ) {
                Text(s, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    color = if (sel) Color.White else MaterialTheme.colorScheme.onBackground)
            }
        }
    }
}

fun formatNumber(n: String): String {
    val d = n
    return when {
        d.startsWith("+") || d.any { !it.isDigit() } -> d
        d.length == 11 -> "${d.substring(0, 4)} ${d.substring(4, 7)} ${d.substring(7)}"
        d.length > 7 -> "${d.substring(0, 3)} ${d.substring(3, 6)} ${d.substring(6)}"
        else -> d
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun KeypadScreen(initial: String, trigger: Int) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var number by remember(initial, trigger) { mutableStateOf(initial) }
    val dark = isDark()
    val tap = { keyBuzz(ctx) }
    val say: (String) -> Unit = { d -> if (Prefs.speakKeys) Speech.say(when (d) { "*" -> "star"; "#" -> "hash"; else -> d }) }
    LaunchedEffect(Unit) { if (Prefs.speakKeys) Speech.init(ctx) }
    val name = remember(number) { if (number.length >= 3) lookupName(ctx, number) else null }
    var assignSlot by remember { mutableStateOf<Int?>(null) }
    // smaller keys when the screen is zoomed / short, so the bottom row (0) always fits
    val keySize = ((androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp - 330) / 6f).coerceIn(48f, 78f).dp
    val keyGap = if (keySize < 70.dp) 3.dp else 7.dp
    assignSlot?.let { s -> SpeedDialPicker(s) { assignSlot = null } }

    Column(
        Modifier.fillMaxSize().padding(bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom
    ) {
        val clip = remember { ctx.getSystemService(android.content.ClipboardManager::class.java) }
        var pasteMenu by remember { mutableStateOf(false) }
        val doPaste = {
            val t = clip?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString() ?: ""
            val clean = t.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
            if (clean.isNotEmpty()) number = clean
            else android.widget.Toast.makeText(ctx, trNow("no_number_clip"), android.widget.Toast.LENGTH_SHORT).show()
        }
        Box {
            Text(formatNumber(number), fontSize = if (number.length > 13) 28.sp else 38.sp,
                color = MaterialTheme.colorScheme.onBackground, maxLines = 1,
                modifier = Modifier.padding(horizontal = 24.dp).heightIn(min = 46.dp)
                    .combinedClickable(onClick = {}, onLongClick = { pasteMenu = true }))
            androidx.compose.material3.DropdownMenu(pasteMenu, { pasteMenu = false }) {
                androidx.compose.material3.DropdownMenuItem({ Text(tr("paste")) }, { pasteMenu = false; doPaste() })
                if (number.isNotEmpty()) androidx.compose.material3.DropdownMenuItem({ Text(tr("copy")) }, {
                    pasteMenu = false
                    clip?.setPrimaryClip(android.content.ClipData.newPlainText("number", number))
                })
            }
        }
        if (number.isEmpty() && clip?.hasPrimaryClip() == true) Text("📋 " + tr("paste"),
            color = MaterialTheme.colorScheme.primary, fontSize = 15.sp,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                .clickable { doPaste() }.padding(horizontal = 16.dp, vertical = 6.dp))
        if (name == null && number.count { it.isDigit() } >= 3) Text("+ " + tr("add_to_contacts"),
            color = MaterialTheme.colorScheme.primary, fontSize = 16.sp,
            modifier = Modifier.height(24.dp).clickable { newContact(ctx, number) })
        else Text(name ?: "", color = MaterialTheme.colorScheme.primary, fontSize = 16.sp,
            modifier = Modifier.height(24.dp))
        // T9 smart search: matches contact names (letters on the keys) and numbers as you type.
        val digitsTyped = number.filter { it.isDigit() }
        val matches = remember(digitsTyped, Repo.contacts.size) {
            if (digitsTyped.length < 2 || name != null) emptyList()
            else Repo.contacts.asSequence().filter { c ->
                t9(c.name).contains(digitsTyped) || c.number.filter { it.isDigit() }.contains(digitsTyped)
            }.distinctBy { Spam.normalize(it.number) }.take(3).toList()
        }
        Row(Modifier.height(40.dp).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            matches.forEach { c ->
                Text(c.name, color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp, maxLines = 1,
                    modifier = Modifier.weight(1f, fill = false).clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                        .clickable { tap(); number = c.number }.padding(horizontal = 12.dp, vertical = 6.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Keys.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(26.dp), modifier = Modifier.padding(vertical = keyGap)) {
                    row.forEach { (d, l) ->
                        KeyButton(d, l, dark, size = keySize,
                            onLong = when {
                                d == "0" -> ({ tap(); number += "+" })
                                d.toIntOrNull() in SpeedDial.slots -> ({
                                    tap()
                                    val slot = d.toInt()
                                    val c = SpeedDial.get(ctx, slot)
                                    if (c != null) {
                                        android.widget.Toast.makeText(ctx, "${trNow("calling")} ${c.name}", android.widget.Toast.LENGTH_SHORT).show()
                                        placeCall(ctx, c.number)
                                    } else assignSlot = slot
                                })
                                else -> null
                            }
                        ) { tap(); say(d); number += d }
                    }
                }
            }
          }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(26.dp)) {
            Spacer(Modifier.size(keySize))
            Box(
                Modifier.size(keySize).clip(CircleShape).background(IosGreen)
                    .clickable { tap(); placeCall(ctx, number) },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Phone, "Call", tint = Color.White, modifier = Modifier.size(36.dp)) }
            Box(Modifier.size(keySize), contentAlignment = Alignment.Center) {
                if (number.isNotEmpty()) Box(
                    Modifier.size(56.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.16f))
                        .border(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.25f), CircleShape)
                        .combinedClickable(
                        onClick = { tap(); number = number.dropLast(1) },
                        onLongClick = { keyBuzz(ctx, long = true); number = "" }
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.Backspace, "Delete", tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}

/** Grid of big avatars (contactStyle 1). */
@Composable
fun ContactGrid(list: List<Contact>, onClick: (Contact) -> Unit) {
    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(list.size) { i ->
            val c = list[i]
            Column(
                Modifier.glass(RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onClick(c) }.padding(vertical = 14.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Avatar(c.name, 64.dp, c.number)
                Text(c.name, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

/** Pick contacts to add to the app's favorites. */
@Composable
fun FavPicker(onDone: () -> Unit) {
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    val shown = Repo.contacts.filter { q.isBlank() || nameMatches(it.name, q) || it.number.contains(q) }.take(80)
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDone,
        title = { Text(tr("favorites")) },
        text = {
            Column {
                androidx.compose.material3.OutlinedTextField(q, { q = it }, singleLine = true,
                    placeholder = { Text(tr("search")) }, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(shown) { c ->
                        val on = Favs.has(c.number)
                        Row(Modifier.fillMaxWidth().clickable { Favs.toggle(ctx, c) }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Avatar(c.name, 36.dp, c.number)
                            Text(c.name, modifier = Modifier.weight(1f).padding(horizontal = 10.dp), maxLines = 1)
                            Text(if (on) "★" else "☆", fontSize = 22.sp, color = if (on) Color(0xFFFFCC00) else Color.Gray)
                        }
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDone) { Text("OK") } }
    )
}

fun newContact(ctx: android.content.Context, number: String?) {
    val i = android.content.Intent(android.content.Intent.ACTION_INSERT, android.provider.ContactsContract.Contacts.CONTENT_URI)
    if (number != null) i.putExtra(android.provider.ContactsContract.Intents.Insert.PHONE, number)
    i.putExtra("finishActivityOnSaveCompleted", true)
    try { ctx.startActivity(i) } catch (e: Exception) {
        android.widget.Toast.makeText(ctx, "No contacts app", android.widget.Toast.LENGTH_SHORT).show()
    }
}

private val T9Map = mapOf(
    'a' to '2', 'b' to '2', 'c' to '2', 'd' to '3', 'e' to '3', 'f' to '3', 'g' to '4', 'h' to '4', 'i' to '4',
    'j' to '5', 'k' to '5', 'l' to '5', 'm' to '6', 'n' to '6', 'o' to '6', 'p' to '7', 'q' to '7', 'r' to '7', 's' to '7',
    't' to '8', 'u' to '8', 'v' to '8', 'w' to '9', 'x' to '9', 'y' to '9', 'z' to '9')

/** Name as keypad digits ("Sara" -> "7272"); each word starts fresh so "Sara Ali" also matches "254". */
fun t9(name: String): String = name.lowercase().split(' ').joinToString(" ") { w -> w.mapNotNull { T9Map[it] ?: it.takeIf { c -> c.isDigit() } }.joinToString("") }

private val CardColors = listOf(0xFFF29E9E, 0xFF86E3B9, 0xFF9EC5F2, 0xFFF2C98E, 0xFFC4A6F2, 0xFF8ED8E8).map { Color(it) }

/** Favorites as big rounded photo cards: photo fills the card, name at the bottom; no photo = soft color + initial. */
@Composable
fun FavCards(list: List<Contact>, onLong: (Contact) -> Unit = {}, onClick: (Contact) -> Unit) {
    val ctx = LocalContext.current
    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(list.size) { i ->
            val c = list[i]
            val photo by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, c.number, Prefs.mediaVersion) {
                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Photos.best(ctx, c.number) }
            }
            val bg = CardColors[Math.floorMod(c.name.hashCode(), CardColors.size)]
            Box(
                Modifier.fillMaxWidth().aspectRatio(0.85f).clip(RoundedCornerShape(20.dp)).background(bg)
                    .combinedClickable(onClick = { onClick(c) }, onLongClick = { onLong(c) })
            ) {
                val p = photo
                if (p != null) androidx.compose.foundation.Image(p, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.matchParentSize())
                else Box(Modifier.align(Alignment.Center).padding(bottom = 18.dp).size(64.dp).clip(CircleShape)
                    .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape), contentAlignment = Alignment.Center) {
                    Text(initials(c.name).take(1), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                }
                Box(Modifier.matchParentSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(
                    0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = if (p != null) 0.6f else 0.15f))))
                Text(c.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.BottomStart).padding(10.dp))
            }
        }
    }
}
