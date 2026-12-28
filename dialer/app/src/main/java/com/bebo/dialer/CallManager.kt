package com.bebo.dialer

import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.VideoProfile
import kotlinx.coroutines.flow.MutableStateFlow

/** Holds the current call so the UI can observe it. */
object CallManager {
    val call = MutableStateFlow<Call?>(null)
    val state = MutableStateFlow(Call.STATE_NEW)
    val muted = MutableStateFlow(false)
    val speaker = MutableStateFlow(false)
    var service: CallService? = null
    val audio = MutableStateFlow<CallAudioState?>(null)
    val recording = MutableStateFlow(false)
    /** Every live call (two or more when you add someone). [call] is the one on screen. */
    val calls = MutableStateFlow<List<Call>>(emptyList())

    private val callback = object : Call.Callback() {
        override fun onStateChanged(c: Call, newState: Int) {
            if (c == call.value) state.value = newState
            calls.value = calls.value.toList()
        }
    }

    @Suppress("DEPRECATION")
    fun add(c: Call) {
        // listen to every live call (not only the one on screen), so a call put on hold keeps updating
        c.registerCallback(callback)
        calls.value = calls.value.filter { it != c } + c
        call.value = c
        state.value = c.state
    }

    fun remove(c: Call) {
        c.unregisterCallback(callback)
        calls.value = calls.value.filter { it != c }
        if (call.value == c) {
            // another call still live (e.g. the one on hold): show it instead of ending the screen
            val next = calls.value.lastOrNull { it.parent == null }
            if (next != null) { call.value = next; state.value = next.state }
            else { state.value = Call.STATE_DISCONNECTED; call.value = null }
        }
    }

    /** Joins the calls into one conference (needs carrier support). */
    fun merge(): Boolean {
        val c = call.value ?: return false
        return try {
            val other = c.conferenceableCalls.firstOrNull()
            when {
                other != null -> { c.conference(other); true }
                c.details.can(Call.Details.CAPABILITY_MERGE_CONFERENCE) -> { c.mergeConference(); true }
                else -> { calls.value.firstOrNull { it != c && it.parent == null }?.let { c.conference(it) } != null }
            }
        } catch (_: Exception) { false }
    }

    /** Switches to the call on hold (the current one goes on hold). */
    fun swap() {
        val c = call.value ?: return
        val other = calls.value.lastOrNull { it != c && it.parent == null } ?: return
        try { if (c.details.can(Call.Details.CAPABILITY_SWAP_CONFERENCE)) c.swapConference() else other.unhold() } catch (_: Exception) {}
        call.value = other; state.value = other.state
    }

    fun selectSim(h: android.telecom.PhoneAccountHandle) = call.value?.phoneAccountSelected(h, false)
    fun rejectWithMessage(text: String) { call.value?.reject(true, text) }
    /** Answer the ringing call. If you're already talking to someone, put them on hold first
     *  (some phones/carriers don't do this by themselves). */
    fun answer() {
        val ringing = calls.value.lastOrNull { it.state == Call.STATE_RINGING } ?: call.value ?: return
        calls.value.filter { it != ringing && it.parent == null && it.state == Call.STATE_ACTIVE }
            .forEach { try { it.hold() } catch (_: Exception) {} }
        if (call.value != ringing) { call.value = ringing; state.value = ringing.state }
        ringing.answer(VideoProfile.STATE_AUDIO_ONLY)
    }
    fun hangup() {
        val c = call.value ?: return
        @Suppress("DEPRECATION")
        if (c.state == Call.STATE_RINGING) c.reject(false, null) else c.disconnect()
    }
    fun toggleHold() {
        val c = call.value ?: return
        if (state.value == Call.STATE_HOLDING) c.unhold() else c.hold()
    }
    fun dtmf(ch: Char) {
        call.value?.playDtmfTone(ch)
        call.value?.stopDtmfTone()
    }
    fun setMuted(m: Boolean) = service?.setMuted(m)

    @Suppress("DEPRECATION")
    fun route(r: Int) = service?.setAudioRoute(r)

    fun bluetooth(d: android.bluetooth.BluetoothDevice) = service?.requestBluetoothAudio(d)

    @Suppress("DEPRECATION")
    fun setSpeaker(on: Boolean) = service?.setAudioRoute(
        if (on) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_WIRED_OR_EARPIECE
    )
}
