package com.bebo.dialer

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Speed dial slots 1–5: long-press the digit on the keypad to call. */
object SpeedDial {
    val slots = 1..5

    fun get(ctx: Context, slot: Int): Contact? {
        val v = ctx.getSharedPreferences("custom", Context.MODE_PRIVATE).getString("sd_$slot", null) ?: return null
        val i = v.indexOf('|')
        if (i < 0) return null
        return Contact(v.substring(0, i), v.substring(i + 1), false)
    }

    fun set(ctx: Context, slot: Int, c: Contact?) {
        val e = ctx.getSharedPreferences("custom", Context.MODE_PRIVATE).edit()
        if (c == null) e.remove("sd_$slot") else e.putString("sd_$slot", c.name.replace("|", " ") + "|" + c.number)
        e.apply()
        Prefs.mediaVersion++ // refresh UIs
    }
}

/** Pick a contact (with search) or type a number for a speed-dial slot. */
@Composable
fun SpeedDialPicker(slot: Int, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var contacts by remember { mutableStateOf<List<Contact>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { contacts = withContext(Dispatchers.IO) { loadContacts(ctx) } }
    val digits = query.filter { it.isDigit() || it == '+' }
    val shown = contacts.filter {
        query.isBlank() || it.name.contains(query, true) || (digits.length >= 2 && it.number.filter { d -> d.isDigit() }.contains(digits.filter { d -> d.isDigit() }))
    }.take(60)

    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("${tr("speed_dial")} $slot") },
        text = {
            Column {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text(tr("sd_search")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth()
                )
                if (digits.length >= 3 && digits.length == query.trim().length) {
                    Text("📞 ${tr("sd_use_number")} $digits", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth().clickable {
                            SpeedDial.set(ctx, slot, Contact(digits, digits, false)); onDone()
                        }.padding(vertical = 12.dp))
                }
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    items(shown) { c ->
                        Row(
                            Modifier.fillMaxWidth().clickable { SpeedDial.set(ctx, slot, c); onDone() }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(c.name, 36.dp, c.number)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(c.name, fontSize = 16.sp)
                                Text(c.number, fontSize = 13.sp, color = Color.Gray)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text(tr("cancel")) } }
    )
}

/** Settings block listing slots 1–5. */
@Composable
fun SpeedDialSettings() {
    val ctx = LocalContext.current
    var editing by remember { mutableStateOf<Int?>(null) }
    editing?.let { s -> SpeedDialPicker(s) { editing = null } }
    Text(tr("sd_hint"), color = Color.Gray, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
    SpeedDial.slots.forEach { slot ->
        val c = remember(Prefs.mediaVersion) { SpeedDial.get(ctx, slot) }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { editing = slot }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                Text("$slot", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c?.name ?: tr("sd_empty"), color = if (c == null) Color.Gray else MaterialTheme.colorScheme.onBackground, fontSize = 16.sp)
                if (c != null && c.name != c.number) Text(c.number, color = Color.Gray, fontSize = 13.sp)
            }
            if (c != null) Icon(Icons.Filled.Close, null, tint = Color.Gray,
                modifier = Modifier.size(22.dp).clickable { SpeedDial.set(ctx, slot, null) })
        }
    }
}
