package com.bebo.dialer

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

val IosGreen = Color(0xFF34C759)
val IosRed = Color(0xFFFF3B30)

val Accents = listOf(
    Color(0xFF007AFF), Color(0xFF34C759), Color(0xFFFF9500), Color(0xFFAF52DE),
    Color(0xFFFF2D55), Color(0xFF5AC8FA), Color(0xFFFF3B30), Color(0xFF5856D6),
)

class CallBackground(val name: String, val colors: List<Color>)

val CallBackgrounds = listOf(
    CallBackground("Graphite", listOf(Color(0xFF1C1C1E), Color(0xFF48484A))),
    CallBackground("Ocean", listOf(Color(0xFF0F2027), Color(0xFF2C5364))),
    CallBackground("Sunset", listOf(Color(0xFF8E2DE2), Color(0xFFFF6A00))),
    CallBackground("Forest", listOf(Color(0xFF134E5E), Color(0xFF71B280))),
    CallBackground("Rose", listOf(Color(0xFF42275A), Color(0xFFE94E77))),
    CallBackground("Midnight", listOf(Color(0xFF000000), Color(0xFF1A237E))),
)

/** All user customization, persisted in SharedPreferences. */
object Prefs {
    private var sp: SharedPreferences? = null
    var accent by mutableIntStateOf(0)
    var darkMode by mutableIntStateOf(0) // 0 = system, 1 = light, 2 = dark
    var callBg by mutableIntStateOf(0)
    var outlinedKeys by mutableStateOf(false)
    var haptics by mutableStateOf(true)
    var showLetters by mutableStateOf(true)

    fun init(ctx: Context) {
        if (sp != null) return
        val p = ctx.getSharedPreferences("custom", Context.MODE_PRIVATE)
        sp = p
        accent = p.getInt("accent", 0).coerceIn(Accents.indices)
        darkMode = p.getInt("dark", 0)
        callBg = p.getInt("callBg", 0).coerceIn(CallBackgrounds.indices)
        outlinedKeys = p.getBoolean("outlined", false)
        haptics = p.getBoolean("haptics", true)
        showLetters = p.getBoolean("letters", true)
    }

    fun save() {
        sp?.edit()
            ?.putInt("accent", accent)?.putInt("dark", darkMode)?.putInt("callBg", callBg)
            ?.putBoolean("outlined", outlinedKeys)?.putBoolean("haptics", haptics)
            ?.putBoolean("letters", showLetters)?.apply()
    }
}

@Composable
fun isDark(): Boolean = when (Prefs.darkMode) {
    1 -> false
    2 -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun DialerTheme(content: @Composable () -> Unit) {
    val accent = Accents[Prefs.accent]
    val scheme = if (isDark()) darkColorScheme(
        primary = accent, background = Color.Black, surface = Color.Black,
        surfaceVariant = Color(0xFF1C1C1E), onBackground = Color.White, onSurface = Color.White,
    ) else lightColorScheme(
        primary = accent, background = Color.White, surface = Color.White,
        surfaceVariant = Color(0xFFF2F2F7), onBackground = Color.Black, onSurface = Color.Black,
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
