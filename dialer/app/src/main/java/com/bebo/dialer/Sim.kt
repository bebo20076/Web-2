package com.bebo.dialer

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.telecom.Call
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager

data class Sim(val handle: PhoneAccountHandle, val label: String)

object Sims {
    /** SIM cards (phone accounts) that can place calls. Needs READ_PHONE_STATE. */
    @SuppressLint("MissingPermission")
    fun list(ctx: Context): List<Sim> = try {
        val tm = ctx.getSystemService(TelecomManager::class.java)
        tm.callCapablePhoneAccounts.mapIndexed { i, h ->
            val label = tm.getPhoneAccount(h)?.label?.toString()?.takeIf { it.isNotBlank() } ?: "SIM ${i + 1}"
            Sim(h, label)
        }
    } catch (_: Exception) { emptyList() }

    /** Accounts Telecom offers for a call that is waiting for a SIM choice. */
    fun forCall(ctx: Context, call: Call?): List<Sim> {
        val all = list(ctx)
        val offered: List<PhoneAccountHandle>? = try {
            val ex = call?.details?.intentExtras
            if (Build.VERSION.SDK_INT >= 33) ex?.getParcelableArrayList(Call.AVAILABLE_PHONE_ACCOUNTS, PhoneAccountHandle::class.java)
            else @Suppress("DEPRECATION") ex?.getParcelableArrayList(Call.AVAILABLE_PHONE_ACCOUNTS)
        } catch (_: Exception) { null }
        if (offered.isNullOrEmpty()) return all
        return offered.mapIndexed { i, h -> all.firstOrNull { it.handle == h } ?: Sim(h, "SIM ${i + 1}") }
    }
}
