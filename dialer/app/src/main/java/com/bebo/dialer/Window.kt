package com.bebo.dialer

import android.app.Activity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/** Hide/show status + navigation bars. Swiping from the edge shows them briefly. */
fun Activity.applyFullscreen(on: Boolean) {
    val c = WindowCompat.getInsetsController(window, window.decorView)
    if (on) {
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(WindowInsetsCompat.Type.systemBars())
    } else c.show(WindowInsetsCompat.Type.systemBars())
}
