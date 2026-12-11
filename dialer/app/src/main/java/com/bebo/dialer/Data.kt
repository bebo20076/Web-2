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

data class Contact(val name: String, val number: String, val starred: Boolean)
data class RecentCall(val name: String?, val number: String, val type: Int, val date: Long)

fun Context.has(perm: String) =
    ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED

fun loadContacts(ctx: Context): List<Contact> {
    if (!ctx.has(Manifest.permission.READ_CONTACTS)) return emptyList()
    val out = LinkedHashMap<String, Contact>()

    try {
        ctx.contentResolver.query(
            P.CONTENT_URI, arrayOf(P.DISPLAY_NAME, P.NUMBER, P.STARRED),
            null, null, "${P.DISPLAY_NAME} COLLATE NOCASE ASC"
        )?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(0) ?: continue
                val num = c.getString(1) ?: continue
                val key = name + num.filter { it.isDigit() }.takeLast(9)
                if (key !in out) out[key] = Contact(name, num, c.getInt(2) == 1)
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
            arrayOf(CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE),
            null, null, "${CallLog.Calls.DATE} DESC"
        )?.use { c ->
            while (c.moveToNext() && out.size < 300) {
                out += RecentCall(c.getString(0), c.getString(1) ?: "", c.getInt(2), c.getLong(3))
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
fun placeCall(ctx: Context, number: String, sim: android.telecom.PhoneAccountHandle? = null) {
    if (number.isBlank()) return
    if (!ctx.has(Manifest.permission.CALL_PHONE)) {
        Toast.makeText(ctx, trNow("allow_phone"), Toast.LENGTH_SHORT).show()
        return
    }
    val tm = ctx.getSystemService(TelecomManager::class.java)
    val extras = Bundle()
    if (sim != null) extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, sim)
    else if (Prefs.simChoice > 0) {
        Sims.list(ctx).getOrNull(Prefs.simChoice - 1)?.let {
            extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, it.handle)
        }
    }
    tm.placeCall(Uri.fromParts("tel", number, null), extras)
}

fun initials(name: String): String {
    val parts = name.trim().split(" ").filter { it.isNotEmpty() }
    return parts.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "#" }
}
