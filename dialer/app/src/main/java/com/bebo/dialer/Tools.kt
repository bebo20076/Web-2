package com.bebo.dialer

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ───────────────────────── Arabic + Franco search ─────────────────────────

/** Arabic spelling variants treated as one: أ/إ/آ→ا, ة→ه, ى→ي, ؤ→و, ئ→ي, no tashkeel/tatweel. */
fun normAr(s: String): String = buildString {
    for (ch in s.lowercase()) when (ch) {
        'أ', 'إ', 'آ', 'ٱ' -> append('ا'); 'ة' -> append('ه'); 'ى' -> append('ي')
        'ؤ' -> append('و'); 'ئ' -> append('ي'); 'ـ' -> {}
        in '\u064B'..'\u065F' -> {}
        else -> append(ch)
    }
}

private val ArLatin = mapOf(
    'ا' to "a", 'ب' to "b", 'ت' to "t", 'ث' to "s", 'ج' to "g", 'ح' to "h", 'خ' to "kh", 'د' to "d", 'ذ' to "z",
    'ر' to "r", 'ز' to "z", 'س' to "s", 'ش' to "sh", 'ص' to "s", 'ض' to "d", 'ط' to "t", 'ظ' to "z", 'ع' to "a",
    'غ' to "gh", 'ف' to "f", 'ق' to "k", 'ك' to "k", 'ل' to "l", 'م' to "m", 'ن' to "n", 'ه' to "h", 'و' to "o",
    'ي' to "y", 'ء' to "")

/** Loose Latin skeleton so "ahmed", "a7med" and "أحمد" meet: consonants only, digits as letters. */
private fun skeleton(s: String): String {
    val latin = buildString { for (ch in normAr(s)) append(ArLatin[ch] ?: ch.toString()) }
        .replace('7', 'h').replace('3', 'a').replace('2', 'a').replace('5', 'k').replace('8', 'g')
        .replace("kh", "k").replace("sh", "s").replace("gh", "g").replace("ph", "f").replace('q', 'k').replace('j', 'g').replace('c', 'k')
    return latin.filter { it.isLetter() && it !in "aeiouy" }
}

/** Contact name search that forgives Arabic spelling and matches Franco/English typing. */
fun nameMatches(name: String, query: String): Boolean {
    val q = query.trim(); if (q.isEmpty()) return true
    if (name.contains(q, true)) return true
    if (normAr(name).contains(normAr(q))) return true
    val qs = skeleton(q)
    return qs.length >= 2 && q.any { it.isLetter() } && name.split(' ').any { skeleton(it).startsWith(qs) } ||
        qs.length >= 3 && skeleton(name).contains(qs)
}

// ───────────────────────── Missed-call health check ─────────────────────────

private class Check(val ok: Boolean, val title: String, val desc: String, val fix: (() -> Unit)?)

@SuppressLint("BatteryLife")
@Composable
fun HealthPage(isDefault: Boolean, requestDefault: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(owner) {   // re-check when you come back from a settings screen
        val o = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(o); onDispose { owner.lifecycle.removeObserver(o) }
    }
    val checks = remember(tick, isDefault) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val pm = ctx.getSystemService(PowerManager::class.java)
        val am = ctx.getSystemService(AudioManager::class.java)
        fun open(i: Intent) { try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {
            ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        val pkg = Uri.parse("package:" + ctx.packageName)
        listOf(
            Check(isDefault, trNow("hc_default"), trNow("hc_default_d"), requestDefault),
            Check(nm.areNotificationsEnabled(), trNow("hc_notif"), trNow("hc_notif_d")) {
                open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) },
            Check(Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent(), trNow("hc_full"), trNow("hc_full_d")) {
                if (Build.VERSION.SDK_INT >= 34) open(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg)) },
            Check(nm.currentInterruptionFilter <= NotificationManager.INTERRUPTION_FILTER_ALL, trNow("hc_dnd"), trNow("hc_dnd_d")) {
                open(Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS)) },
            Check(am.ringerMode == AudioManager.RINGER_MODE_NORMAL && am.getStreamVolume(AudioManager.STREAM_RING) > 0, trNow("hc_ring"), trNow("hc_ring_d")) {
                try { am.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI) } catch (_: Exception) { open(Intent(Settings.ACTION_SOUND_SETTINGS)) } },
            Check(pm.isIgnoringBatteryOptimizations(ctx.packageName), trNow("hc_battery"), trNow("hc_battery_d")) {
                // Samsung: App info -> Battery -> Unrestricted
                Toast.makeText(ctx, trNow("hc_battery_how"), Toast.LENGTH_LONG).show()
                open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)) },
        )
    }
    val bad = checks.count { !it.ok }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(if (bad == 0) Color(0xFF1E8E3E) else Color(0xFFD93025)).padding(20.dp)) {
            Column {
                Text(if (bad == 0) "✓ " + tr("hc_all_ok") else tr("hc_problems").replace("%d", bad.toString()),
                    color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(tr("hc_sub"), color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        checks.sortedBy { it.ok }.forEach { c ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (c.ok) "✅" else "⚠️", fontSize = 22.sp)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(c.title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    Text(c.desc, fontSize = 12.sp, color = Color.Gray)
                }
                if (!c.ok && c.fix != null) Button(onClick = c.fix, contentPadding = PaddingValues(horizontal = 14.dp)) { Text(tr("hc_fix")) }
            }
        }
    }
}

// ───────────────────────── Egyptian lines (USSD) ─────────────────────────

/** Default codes per Egyptian network (MCC-MNC). Users can edit them, since carriers change codes. */
object Lines {
    data class Net(val name: String, val color: Color, val balance: String, val bundles: String, val myNumber: String, val recharge: String)
    val known = mapOf(
        "60202" to Net("Vodafone", Color(0xFFE60000), "*868*1#", "*2000#", "*878#", "*858*{}#"),
        "60201" to Net("Orange", Color(0xFFFF7900), "#100#", "#100*5#", "#119#", "#102*{}#"),
        "60203" to Net("e& / Etisalat", Color(0xFF00A651), "*566#", "*011#", "*947#", "*556*{}#"),
        "60204" to Net("WE", Color(0xFF5B2C83), "*550#", "*555#", "*688#", "*555*{}#"),
    )
    private fun p(ctx: Context) = ctx.getSharedPreferences("custom", 0)
    fun code(ctx: Context, mccmnc: String, key: String, def: String) = p(ctx).getString("ussd_${mccmnc}_$key", def) ?: def
    fun setCode(ctx: Context, mccmnc: String, key: String, v: String) = p(ctx).edit().putString("ussd_${mccmnc}_$key", v).apply()

    @SuppressLint("MissingPermission")
    fun dial(ctx: Context, code: String, sim: Sim?) {
        val i = Intent(Intent.ACTION_CALL, Uri.fromParts("tel", code, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (sim != null) i.putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, sim.handle)
        try { ctx.startActivity(i) } catch (_: Exception) { Toast.makeText(ctx, "✗", Toast.LENGTH_SHORT).show() }
    }
}

@SuppressLint("MissingPermission")
@Composable
fun LinesPage() {
    val ctx = LocalContext.current
    val sims = remember { Sims.list(ctx) }
    val subs = remember { try { ctx.getSystemService(SubscriptionManager::class.java).activeSubscriptionInfoList.orEmpty() } catch (_: Exception) { emptyList() } }
    Column(Modifier.padding(horizontal = 16.dp)) {
        if (subs.isEmpty()) Text(tr("lines_none"), color = Color.Gray)
        subs.forEachIndexed { i, s ->
            val mm = "${s.mccString ?: ""}${s.mncString ?: ""}"
            val net = Lines.known[mm]
            val sim = sims.getOrNull(i)
            var card by remember { mutableStateOf("") }
            var edit by remember { mutableStateOf(false) }
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(14.dp).clip(RoundedCornerShape(50)).background(net?.color ?: Color.Gray))
                    Text("  SIM ${s.simSlotIndex + 1} · " + (net?.name ?: s.carrierName?.toString() ?: "?"),
                        fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    if (net != null) TextButton(onClick = { edit = !edit }) { Text(tr("lines_edit")) }
                }
                if (net == null) { Text(tr("lines_unknown"), fontSize = 12.sp, color = Color.Gray); return@Column }
                val items = listOf("balance" to net.balance, "bundles" to net.bundles, "mynum" to net.myNumber)
                if (edit) {
                    (items + ("recharge" to net.recharge)).forEach { (k, d) ->
                        var v by remember { mutableStateOf(Lines.code(ctx, mm, k, d)) }
                        OutlinedTextField(v, { v = it; Lines.setCode(ctx, mm, k, it) }, label = { Text(tr("lines_$k")) },
                            singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                    }
                } else {
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items.forEach { (k, d) ->
                            FilledTonalButton(onClick = { Lines.dial(ctx, Lines.code(ctx, mm, k, d), sim) },
                                modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) { Text(tr("lines_$k"), fontSize = 13.sp) }
                        }
                    }
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(card, { card = it.filter { c -> c.isDigit() } }, placeholder = { Text(tr("lines_card")) },
                            singleLine = true, modifier = Modifier.weight(1f),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                        Button(onClick = { if (card.length >= 8) Lines.dial(ctx, Lines.code(ctx, mm, "recharge", net.recharge).replace("{}", card), sim) },
                            enabled = card.length >= 8, modifier = Modifier.padding(start = 8.dp)) { Text(tr("lines_recharge")) }
                    }
                }
            }
        }
        Text(tr("lines_note"), fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(top = 8.dp))
    }
}

// ───────────────────────── Call-back reminders ─────────────────────────

object Remind {
    fun schedule(ctx: Context, number: String, name: String, minutes: Int) {
        val i = Intent(ctx, RemindReceiver::class.java).putExtra("n", number).putExtra("name", name)
        val pi = PendingIntent.getBroadcast(ctx, number.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        ctx.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + minutes * 60_000L, pi)
        Toast.makeText(ctx, trNow("remind_set"), Toast.LENGTH_SHORT).show()
    }
}

class RemindReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val n = intent.getStringExtra("n") ?: return
        val who = intent.getStringExtra("name")?.takeIf { it.isNotBlank() } ?: n
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("remind", "Call-back reminders", NotificationManager.IMPORTANCE_HIGH))
        val call = PendingIntent.getActivity(ctx, n.hashCode(),
            Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_DIAL).setData(Uri.fromParts("tel", n, null)),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val nt = android.app.Notification.Builder(ctx, "remind")
            .setSmallIcon(android.R.drawable.sym_action_call)
            .setContentTitle(trNow("remind_title") + " " + who).setContentText(n)
            .setContentIntent(call).setAutoCancel(true).build()
        try { nm.notify(n.hashCode(), nt) } catch (_: SecurityException) {}
    }
}
