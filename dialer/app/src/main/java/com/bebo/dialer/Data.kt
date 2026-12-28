package com.bebo.dialer

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone as P
import android.telecom.TelecomManager
import android.widget.Toast
import androidx.core.content.ContextCompat

data class Contact(val name: String, val number: String, val starred: Boolean, val id: Long = 0)
data class RecentCall(val name: String?, val number: String, val type: Int, val date: Long, val duration: Long = 0)

fun Context.has(perm: String) =
    ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED

fun loadContacts(ctx: Context): List<Contact> {
    if (!ctx.has(Manifest.permission.READ_CONTACTS)) return emptyList()
    val out = LinkedHashMap<String, Contact>()

    try {
        ctx.contentResolver.query(
            P.CONTENT_URI, arrayOf(P.DISPLAY_NAME, P.NUMBER, P.STARRED, P.CONTACT_ID),
            null, null, "${P.DISPLAY_NAME} COLLATE NOCASE ASC"
        )?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(0) ?: continue
                val num = c.getString(1) ?: continue
                val key = name + num.filter { it.isDigit() }.takeLast(9)
                if (key !in out) out[key] = Contact(name, num, c.getInt(2) == 1, c.getLong(3))
            }
        }
    } catch (_: Exception) {}
    return out.values.toList()
}

fun loadRecents(ctx: Context): List<RecentCall> {
    if (!ctx.has(Manifest.permission.READ_CALL_LOG)) return emptyList()
    val out = ArrayList<RecentCall>()
    try {
        ctx.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE, CallLog.Calls.DURATION),
            null, null, "${CallLog.Calls.DATE} DESC"
        )?.use { c ->
            while (c.moveToNext() && out.size < 300) {
                out += RecentCall(c.getString(0), c.getString(1) ?: "", c.getInt(2), c.getLong(3), c.getLong(4))
            }
        }
    } catch (_: Exception) {}
    return out
}

fun lookupName(ctx: Context, number: String): String? {
    if (number.isBlank() || !ctx.has(Manifest.permission.READ_CONTACTS)) return null
    return try {
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        ctx.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    } catch (_: Exception) { null }
}

@SuppressLint("MissingPermission")
fun placeCall(ctx: Context, number: String, sim: android.telecom.PhoneAccountHandle? = null, video: Boolean = false) {
    if (number.isBlank()) return
    if (!ctx.has(Manifest.permission.CALL_PHONE)) {
        Toast.makeText(ctx, trNow("allow_phone"), Toast.LENGTH_SHORT).show()
        return
    }
    val tm = ctx.getSystemService(TelecomManager::class.java)
    val extras = Bundle()
    val perContact = ContactSim.get(ctx, number)
    if (video) extras.putInt(TelecomManager.EXTRA_START_CALL_WITH_VIDEO_STATE, android.telecom.VideoProfile.STATE_BIDIRECTIONAL)
    if (sim != null) extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, sim)
    else if (perContact > 0 || Prefs.simChoice > 0) {
        Sims.list(ctx).getOrNull((if (perContact > 0) perContact else Prefs.simChoice) - 1)?.let {
            extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, it.handle)
        }
    }
    tm.placeCall(Uri.fromParts("tel", number, null), extras)
}

fun initials(name: String): String {
    val parts = name.trim().split(" ").filter { it.isNotEmpty() }
    return parts.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "#" }
}

/** Per-contact SIM: 0 = use the default setting, 1 = SIM 1, 2 = SIM 2. */
object ContactSim {
    private fun key(n: String) = "csim_" + Spam.normalize(n)
    fun get(ctx: Context, number: String) =
        if (number.isBlank()) 0 else ctx.getSharedPreferences("custom", Context.MODE_PRIVATE).getInt(key(number), 0)
    fun set(ctx: Context, number: String, v: Int) {
        ctx.getSharedPreferences("custom", Context.MODE_PRIVATE).edit().putInt(key(number), v).apply()
        Prefs.mediaVersion++
    }
}

/** Contact id for a number (0 if not saved). */
fun lookupContactId(ctx: Context, number: String): Long {
    if (number.isBlank() || !ctx.has(Manifest.permission.READ_CONTACTS)) return 0
    return try {
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        ctx.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)
            ?.use { if (it.moveToFirst()) it.getLong(0) else 0L } ?: 0L
    } catch (_: Exception) { 0L }
}

/** Mark/unmark a contact as favorite (needs WRITE_CONTACTS). */
fun setStarred(ctx: Context, id: Long, starred: Boolean): Boolean {
    if (id == 0L || !ctx.has(Manifest.permission.WRITE_CONTACTS)) return false
    return try {
        val v = android.content.ContentValues().apply { put(ContactsContract.Contacts.STARRED, if (starred) 1 else 0) }
        ctx.contentResolver.update(
            android.content.ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id), v, null, null) > 0
    } catch (_: Exception) { false }
}

/** Number in international form for links like wa.me (uses the SIM country). */
fun intlNumber(ctx: Context, number: String): String {
    val d = number.filter { it.isDigit() || it == '+' }
    if (d.startsWith("+")) return d.drop(1)
    if (d.startsWith("00")) return d.drop(2)
    val tm = ctx.getSystemService(android.telephony.TelephonyManager::class.java)
    val iso = (tm?.simCountryIso?.takeIf { it.isNotBlank() } ?: tm?.networkCountryIso?.takeIf { it.isNotBlank() }
        ?: java.util.Locale.getDefault().country).uppercase()
    val cc = Spam.countryCode(iso) ?: return d
    return cc + d.removePrefix("0")
}

fun formatDuration(sec: Long): String = if (sec < 60) "${sec}s" else "${sec / 60}m ${sec % 60}s"

/** Every phone number saved for a contact, with its label (Mobile, Work...). */
fun allNumbers(ctx: Context, contactId: Long): List<Pair<String, String>> {
    if (contactId == 0L) return emptyList()
    val out = LinkedHashMap<String, Pair<String, String>>()
    try {
                ctx.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.LABEL), "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID}=?", arrayOf(contactId.toString()), null)?.use { c ->
            while (c.moveToNext()) {
                val n = c.getString(0) ?: continue
                val label = ContactsContract.CommonDataKinds.Phone.getTypeLabel(ctx.resources, c.getInt(1), c.getString(2)).toString()
                out.getOrPut(n.filter { it.isDigit() }.takeLast(9)) { label to n }
            }
        }
    } catch (_: Exception) {}
    return out.values.toList()
}

/** Long-press on a number: copy it. */
fun copyNumber(ctx: Context, number: String) {
    if (number.isBlank()) return
    try {
        ctx.getSystemService(android.content.ClipboardManager::class.java)
            ?.setPrimaryClip(android.content.ClipData.newPlainText("number", number))
        android.widget.Toast.makeText(ctx, trNow("copied"), android.widget.Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {}
}
