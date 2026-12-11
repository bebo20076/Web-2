package com.bebo.dialer

import android.content.Context
import android.os.Build
import android.telecom.Call
import android.telecom.Connection
import android.telephony.TelephonyManager

enum class SpamLevel { OK, SUSPICIOUS, SPAM }

/**
 * Offline spam check. No online database: it combines numbers the user reported,
 * the network's caller-ID verification (where the carrier supports it) and simple rules.
 */
object Spam {
    private const val KEY = "spam_numbers"

    fun normalize(n: String) = n.filter { it.isDigit() }.takeLast(9)

    private fun set(ctx: Context): Set<String> =
        ctx.getSharedPreferences("custom", Context.MODE_PRIVATE).getStringSet(KEY, emptySet()) ?: emptySet()

    fun isReported(ctx: Context, number: String) = number.isNotBlank() && normalize(number) in set(ctx)

    fun setReported(ctx: Context, number: String, spam: Boolean) {
        if (number.isBlank()) return
        val s = set(ctx).toMutableSet()
        if (spam) s += normalize(number) else s -= normalize(number)
        ctx.getSharedPreferences("custom", Context.MODE_PRIVATE).edit().putStringSet(KEY, s).apply()
        Prefs.mediaVersion++ // nudge UIs to refresh
    }

    fun check(ctx: Context, number: String, call: Call?): SpamLevel {
        if (!Prefs.spamCheck) return SpamLevel.OK
        if (isReported(ctx, number)) return SpamLevel.SPAM
        if (Build.VERSION.SDK_INT >= 30 && call != null) {
            try {
                if (call.details.callerNumberVerificationStatus == Connection.VERIFICATION_STATUS_FAILED)
                    return SpamLevel.SPAM
            } catch (_: Exception) {}
        }
        if (number.isBlank()) return SpamLevel.SUSPICIOUS          // hidden number
        if (lookupName(ctx, number) != null) return SpamLevel.OK     // saved contact
        val digits = number.filter { it.isDigit() }
        if (digits.length < 6) return SpamLevel.SUSPICIOUS           // short / premium-style
        if (number.startsWith("+") || number.startsWith("00")) {     // foreign number
            val iso = (ctx.getSystemService(TelephonyManager::class.java)?.simCountryIso ?: "").uppercase()
            val own = CountryCodes[iso]
            if (own != null && !digits.removePrefix("00").startsWith(own)) return SpamLevel.SUSPICIOUS
        }
        return SpamLevel.OK
    }

    fun countryCode(iso: String): String? = CountryCodes[iso]

    private val CountryCodes = mapOf(
        "EG" to "20", "SA" to "966", "AE" to "971", "KW" to "965", "QA" to "974", "JO" to "962",
        "FR" to "33", "US" to "1", "GB" to "44", "DE" to "49", "MA" to "212", "DZ" to "213", "TN" to "216",
    )
}
