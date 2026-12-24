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

    private val callback = object : Call.Callback() {
        override fun onStateChanged(c: Call, newState: Int) {
            if (c == call.value) state.value = newState
        }
    }

    @Suppress("DEPRECATION")
    fun add(c: Call) {
        call.value?.unregisterCallback(callback)
        c.registerCallback(callback)
        call.value = c
        state.value = c.state
    }

    fun remove(c: Call) {
        c.unregisterCallback(callback)
        if (call.value == c) {
            state.value = Call.STATE_DISCONNECTED
            call.value = null
        }
    }

    fun selectSim(h: android.telecom.PhoneAccountHandle) = call.value?.phoneAccountSelected(h, false)
    fun rejectWithMessage(text: String) { call.value?.reject(true, text) }
    fun answer() = call.value?.answer(VideoProfile.STATE_AUDIO_ONLY)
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
