package com.bebo.dialer

import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.animateFloat

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize

val IosGreen = Color(0xFF34C759)
val IosRed = Color(0xFFFF3B30)

/** Last entry = colour taken from your wallpaper ("From wallpaper"). */
val Accents = androidx.compose.runtime.mutableStateListOf(
    Color(0xFF007AFF), Color(0xFF34C759), Color(0xFFFF9500), Color(0xFFAF52DE),
    Color(0xFFFF2D55), Color(0xFF5AC8FA), Color(0xFFFF3B30), Color(0xFF5856D6),
    Color(0xFF6E8BFF),
)
const val WALL_ACCENT = 8

/** Picks the most common lively colour of a picture. */
fun wallpaperColor(bmp: android.graphics.Bitmap): Color? {
    val small = android.graphics.Bitmap.createScaledBitmap(bmp, 48, 48, true)
    val bins = FloatArray(36); val hsv = FloatArray(3)
    for (x in 0 until 48) for (y in 0 until 48) {
        android.graphics.Color.colorToHSV(small.getPixel(x, y), hsv)
        if (hsv[1] < 0.25f || hsv[2] < 0.25f) continue
        bins[(hsv[0] / 10f).toInt().coerceIn(0, 35)] += hsv[1] * hsv[2]
    }
    val best = bins.indices.maxByOrNull { bins[it] } ?: return null
    if (bins[best] < 3f) return null // almost no colour (black & white picture)
    return Color.hsv(best * 10f + 5f, 0.75f, 0.95f)
}

fun updateWallAccent(ctx: Context) {
    val c = Media.cached(ctx, Media.MAIN)?.asAndroidBitmap()?.let { wallpaperColor(it) } ?: Color(0xFF6E8BFF)
    Accents[WALL_ACCENT] = c
}

/** Short click you can feel on every key (works even when the phone's touch vibration is off). */
fun keyBuzz(ctx: Context, long: Boolean = false) {
    if (!Prefs.haptics) return
    val v = ctx.getSystemService(android.os.Vibrator::class.java) ?: return
    try {
        v.vibrate(if (long) android.os.VibrationEffect.createPredefined(android.os.VibrationEffect.EFFECT_HEAVY_CLICK)
                  else android.os.VibrationEffect.createOneShot(18, 200))
    } catch (_: Exception) {}
}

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
    var lang by mutableIntStateOf(0)          // 0 en, 1 ar, 2 fr, 3 franco
    var dim by mutableFloatStateOf(0.35f)     // darkness over wallpapers
    var blur by mutableIntStateOf(0)
    var incomingStyle by mutableIntStateOf(0) // 0 buttons, 1 slide, 2 pulse
    var videoSound by mutableStateOf(false)
    var themeStyle by mutableIntStateOf(1)    // 0 classic, 1 glass, 2 neon, 3 amoled, 4 gradient
    var keyShape by mutableIntStateOf(0)      // 0 circle, 1 rounded, 2 square, 3 minimal
    var favTapCall by mutableStateOf(false)  // tap a favorite = call right away
    var font by mutableIntStateOf(0)
    var photoFirst by mutableStateOf(false)  // person's photo beats the app-wide background
    var endScreen by mutableStateOf(true)    // summary screen after a call
    var openAnim by mutableIntStateOf(1)      // 0 none 1 slide 2 zoom 3 circle 4 flip
    var endAnim by mutableIntStateOf(1)       // 0 none 1 shrink 2 slide down 3 spin
    var headsUp by mutableStateOf(true)      // small banner for calls while using the phone
    var favCards by mutableStateOf(true)     // favorites as big photo cards
    var favPhone by mutableStateOf(true)     // also show phone's starred contacts in Favorites
    var lite by mutableStateOf(false)         // low-end mode: no animations/effects/video
    var fullscreen by mutableStateOf(false)
    var pip by mutableStateOf(true)           // shrink call to a small window when leaving it
    var spamCheck by mutableStateOf(true)
    var autoBlockSpam by mutableStateOf(false)
    var keyEffectRaw by mutableIntStateOf(4)  // 0 none, 1 bounce, 2 glow, 3 wave, 4 all
    val glass: Boolean get() = themeStyle == 1 && !lite
    val neon: Boolean get() = themeStyle == 2
    val keyEffect: Int get() = if (lite) 0 else keyEffectRaw
    var glassCall by mutableStateOf(true)      // glass buttons on the call screen
    var announceCaller by mutableStateOf(false)
    var flashAlert by mutableStateOf(false)
    var screenFlash by mutableStateOf(false)
    var strongVibe by mutableStateOf(false)
    var speakKeys by mutableStateOf(false)
    var largeText by mutableStateOf(false)
    var navStyle by mutableIntStateOf(0)      // 0 bar, 1 floating pill, 2 minimal icons
    var contactStyle by mutableIntStateOf(0)  // 0 list, 1 grid, 2 compact
    private val xfs = androidx.compose.runtime.mutableStateMapOf<String, Xf>()
    fun xf(name: String): Xf = xfs[name] ?: Xf()
    fun setXf(name: String, v: Xf) {
        xfs[name] = v
        sp?.edit()?.putFloat(name + "_s", v.scale)?.putFloat(name + "_x", v.x)?.putFloat(name + "_y", v.y)?.apply()
    }
    var edgeStyle by mutableIntStateOf(1)     // 0 off, 1 rainbow, 2 pulse, 3 comet, 4 neon
    var edgeCustom by mutableIntStateOf(0xFF00E5FF.toInt())  // color from the wheel (edgeColor = -1)
    var edgeColor by mutableIntStateOf(0)     // index in EdgeColors (0 = accent)
    var edgeWidth by mutableFloatStateOf(5f)  // dp
    var edgeRadius by mutableFloatStateOf(40f) // dp, match your screen corners
    var edgeSpeed by mutableFloatStateOf(1f)
    var ringback by mutableIntStateOf(0)      // 0 off, 1 bird, 2 cat, 3 duck, 4 8-bit, 5 laser, 6 bubbles, 7 custom
    var vibeAnswer by mutableIntStateOf(2)    // 0 off, else pattern+1
    var vibeEnd by mutableIntStateOf(3)
    var simChoice by mutableIntStateOf(0)     // 0 ask every time, 1 = SIM 1, 2 = SIM 2
    var announceTimes by mutableIntStateOf(1)  // 0 = until answered
    var announceSilent by mutableStateOf(false) // speak the name even when the phone is on silent/vibrate
    var ringbackVol by mutableFloatStateOf(0.25f) // fun ringback loudness (earpiece is loud)
    var vibeMine by mutableIntStateOf(0)      // vibrate when I answer an incoming call
    var cardStyle by mutableIntStateOf(0)     // 0 follow theme, 1 glass, 2 solid, 3 clear, 4 accent gradient
    var cardAlpha by mutableFloatStateOf(1f)
    var frame by mutableIntStateOf(0)         // avatar frame style (FrameKeys)
    var missedTab by mutableStateOf(true)     // show All / Missed switch in Recents
    var hideBefore by mutableLongStateOf(0L)  // recents older than this are hidden in the app
    var hideMissedBefore by mutableLongStateOf(0L)
    var edgeT by mutableFloatStateOf(0f); var edgeB by mutableFloatStateOf(0f)
    var edgeL by mutableFloatStateOf(0f); var edgeRt by mutableFloatStateOf(0f)
    var mediaVersion by mutableIntStateOf(0)  // bumped when a wallpaper/video changes

    fun init(ctx: Context) {
        if (sp != null) return
        val p = ctx.getSharedPreferences("custom", Context.MODE_PRIVATE)
        sp = p
        I18n.app = ctx.applicationContext
        accent = p.getInt("accent", 0).coerceIn(Accents.indices)
        darkMode = p.getInt("dark", 0)
        callBg = p.getInt("callBg", 0).coerceIn(CallBackgrounds.indices)
        outlinedKeys = p.getBoolean("outlined", false)
        haptics = p.getBoolean("haptics", true)
        showLetters = p.getBoolean("letters", true)
        lang = if (p.contains("lang")) p.getInt("lang", 0).coerceIn(Languages.indices)
               else phoneLanguage() // follow the phone at first
        dim = p.getFloat("dim", 0.35f)
        blur = p.getInt("blur", 0)
        incomingStyle = p.getInt("inStyle", 0)
        videoSound = p.getBoolean("vSound", false)
        themeStyle = p.getInt("theme", if (p.getBoolean("glass", true)) 1 else 0)
        keyShape = p.getInt("keyShape", 0)
        lite = p.getBoolean("lite", false)
        favCards = p.getBoolean("favCards", true)
        headsUp = p.getBoolean("headsUp", true)
        endScreen = p.getBoolean("endScreen", true); openAnim = p.getInt("openAnim", 1); endAnim = p.getInt("endAnim", 1)
        photoFirst = p.getBoolean("photoFirst", false)
        favTapCall = p.getBoolean("favTapCall", false)
        font = p.getInt("font", 0)
        favPhone = p.getBoolean("favPhone2", true)  // on by default: show the phone app's favorites too
        fullscreen = p.getBoolean("full", false)
        pip = p.getBoolean("pip", true)
        spamCheck = p.getBoolean("spam", true)
        autoBlockSpam = p.getBoolean("autoBlock", false)
        keyEffectRaw = p.getInt("keyFx", 4)
        navStyle = p.getInt("nav", 0)
        simChoice = p.getInt("sim", 0)
        ringback = p.getInt("rb", 0); vibeAnswer = p.getInt("vbA", 2); vibeEnd = p.getInt("vbE", 3)
        edgeStyle = p.getInt("edge", 1); edgeColor = p.getInt("edgeC", 0); edgeCustom = p.getInt("edgeCu", 0xFF00E5FF.toInt())
        edgeWidth = p.getFloat("edgeW", 5f); edgeRadius = p.getFloat("edgeR", 40f); edgeSpeed = p.getFloat("edgeS", 1f)
        contactStyle = p.getInt("cStyle", 0)
        announceTimes = p.getInt("annT", 1); announceSilent = p.getBoolean("annS", false)
        ringbackVol = p.getFloat("rbVol", 0.25f); vibeMine = p.getInt("vbM", 0); cardStyle = p.getInt("cardSt", 0); cardAlpha = p.getFloat("cardA", 1f); frame = p.getInt("frame", 0)
        missedTab = p.getBoolean("missedTab", true); hideBefore = p.getLong("hideB", 0L); hideMissedBefore = p.getLong("hideMB", 0L)
        edgeT = p.getFloat("edgeT", 0f); edgeB = p.getFloat("edgeB", 0f); edgeL = p.getFloat("edgeL", 0f); edgeRt = p.getFloat("edgeRt", 0f)
        listOf(Media.MAIN, Media.CALL, Media.VIDEO).forEach {
            xfs[it] = Xf(p.getFloat(it + "_s", 1f), p.getFloat(it + "_x", 0f), p.getFloat(it + "_y", 0f))
        }
        glassCall = p.getBoolean("glassCall", true)
        announceCaller = p.getBoolean("announce", false)
        flashAlert = p.getBoolean("flash", false)
        screenFlash = p.getBoolean("sFlash", false)
        strongVibe = p.getBoolean("vibe", false)
        speakKeys = p.getBoolean("speakKeys", false)
        largeText = p.getBoolean("large", false)
    }

    fun save() {
        sp?.edit()
            ?.putInt("accent", accent)?.putInt("dark", darkMode)?.putInt("callBg", callBg)
            ?.putBoolean("outlined", outlinedKeys)?.putBoolean("haptics", haptics)
            ?.putBoolean("letters", showLetters)
            ?.putInt("lang", lang)?.putFloat("dim", dim)?.putInt("blur", blur)
            ?.putInt("inStyle", incomingStyle)?.putBoolean("vSound", videoSound)
            ?.putInt("theme", themeStyle)?.putInt("keyFx", keyEffectRaw)
            ?.putInt("keyShape", keyShape)?.putInt("nav", navStyle)?.putInt("sim", simChoice)?.putInt("rb", ringback)?.putInt("vbA", vibeAnswer)?.putInt("vbE", vibeEnd)?.putInt("edge", edgeStyle)?.putInt("edgeC", edgeColor)?.putInt("edgeCu", edgeCustom)
            ?.putFloat("edgeW", edgeWidth)?.putFloat("edgeR", edgeRadius)?.putFloat("edgeS", edgeSpeed)?.putInt("cStyle", contactStyle)?.putBoolean("lite", lite)?.putBoolean("favPhone2", favPhone)?.putBoolean("favCards", favCards)?.putBoolean("headsUp", headsUp)?.putBoolean("endScreen", endScreen)?.putInt("openAnim", openAnim)?.putInt("endAnim", endAnim)?.putBoolean("photoFirst", photoFirst)?.putBoolean("favTapCall", favTapCall)?.putInt("font", font)?.putBoolean("full", fullscreen)
            ?.putBoolean("pip", pip)?.putBoolean("spam", spamCheck)?.putBoolean("autoBlock", autoBlockSpam)
            ?.putBoolean("glassCall", glassCall)?.putBoolean("announce", announceCaller)
            ?.putBoolean("flash", flashAlert)?.putBoolean("sFlash", screenFlash)?.putBoolean("vibe", strongVibe)
            ?.putBoolean("speakKeys", speakKeys)?.putBoolean("large", largeText)
            ?.putInt("vbM", vibeMine)?.putFloat("rbVol", ringbackVol)?.putInt("annT", announceTimes)?.putBoolean("annS", announceSilent)?.putInt("cardSt", cardStyle)?.putFloat("cardA", cardAlpha)?.putInt("frame", frame)
            ?.putBoolean("missedTab", missedTab)?.putLong("hideB", hideBefore)?.putLong("hideMB", hideMissedBefore)
            ?.putFloat("edgeT", edgeT)?.putFloat("edgeB", edgeB)?.putFloat("edgeL", edgeL)?.putFloat("edgeRt", edgeRt)?.apply()
    }

    /** Put the given settings back to their defaults. */
    fun reset(ctx: Context, keys: List<String>) {
        val p = sp ?: return
        save()
        p.edit().apply { keys.forEach { remove(it) } }.commit()
        sp = null
        init(ctx)
        mediaVersion++
    }
}

@Composable
fun isDark(): Boolean = when (Prefs.darkMode) {
    1 -> false
    2 -> true
    else -> Prefs.themeStyle != 0 || isSystemInDarkTheme()
}

@Composable
fun DialerTheme(content: @Composable () -> Unit) {
    val accent = Accents[Prefs.accent]
    val scheme = if (Prefs.glass) darkColorScheme(
        primary = accent, onPrimary = Color.White, background = Color(0xFF0B0B14), surface = Color.Transparent,
        surfaceVariant = Color.White.copy(alpha = 0.13f), onBackground = Color.White, onSurface = Color.White,
    ) else if (Prefs.themeStyle == 2 || Prefs.themeStyle == 3) darkColorScheme(
        primary = accent, onPrimary = Color.White, background = Color.Black, surface = Color.Black,
        surfaceVariant = if (Prefs.themeStyle == 2) Color(0xFF07070C) else Color(0xFF0E0E0E),
        onBackground = Color.White, onSurface = Color.White,
    ) else if (Prefs.themeStyle >= 4) darkColorScheme(
        primary = accent, onPrimary = Color.White, background = ThemePalettes(accent)[Prefs.themeStyle.coerceIn(4, 10) - 4].last(), surface = Color.Transparent,
        surfaceVariant = Color.Black.copy(alpha = 0.35f), onBackground = Color.White, onSurface = Color.White,
    ) else if (isDark()) darkColorScheme(
        primary = accent, onPrimary = Color.White, background = Color.Black, surface = Color.Black,
        surfaceVariant = Color(0xFF1C1C1E), onBackground = Color.White, onSurface = Color.White,
    ) else lightColorScheme(
        primary = accent, onPrimary = Color.White, background = Color.White, surface = Color.White,
        surfaceVariant = Color(0xFFF2F2F7), onBackground = Color.Black, onSurface = Color.Black,
    )
    val dir = if (Prefs.lang == 1) LayoutDirection.Rtl else LayoutDirection.Ltr
    val d = LocalDensity.current
    val density = if (Prefs.largeText) Density(d.density, d.fontScale * 1.3f) else d
    CompositionLocalProvider(LocalLayoutDirection provides dir, LocalDensity provides density) {
        val fam = AppFonts[Prefs.font.coerceIn(0, AppFonts.size - 1)]
        val t = androidx.compose.material3.Typography()
        fun androidx.compose.ui.text.TextStyle.f() = copy(fontFamily = fam)
        val typo = androidx.compose.material3.Typography(
            t.displayLarge.f(), t.displayMedium.f(), t.displaySmall.f(), t.headlineLarge.f(), t.headlineMedium.f(), t.headlineSmall.f(),
            t.titleLarge.f(), t.titleMedium.f(), t.titleSmall.f(), t.bodyLarge.f(), t.bodyMedium.f(), t.bodySmall.f(),
            t.labelLarge.f(), t.labelMedium.f(), t.labelSmall.f())
        // rounded, modern popups (the ⋮ menus use extraSmall)
        val shapes = androidx.compose.material3.Shapes(
            extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
            small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
            medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
            large = androidx.compose.foundation.shape.RoundedCornerShape(26.dp),
            extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(30.dp))
        MaterialTheme(colorScheme = scheme, typography = typo, shapes = shapes) {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalTextStyle provides typo.bodyLarge, content = content)
        }
    }
}

/** Frosted-glass look: translucent fill + light-catching gradient border. No-op when glass is off. */
fun Modifier.glass(shape: Shape, on: Boolean = Prefs.glass): Modifier =
    if (Prefs.neon && on) this.border(1.2.dp, Accents[Prefs.accent].copy(alpha = 0.85f), shape)
    else if (!on) this else this
        .border(
            1.dp,
            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.25f))),
            shape
        )

/** Colorful backdrop so the glass has something to show through. */
@Composable
fun GlassBackdrop() {
    val accent = Accents[Prefs.accent]
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0B0B14), Color(0xFF151530))))
            .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.55f), Color.Transparent), center = Offset(100f, 350f), radius = 900f))
            .background(Brush.radialGradient(listOf(Color(0xFFFF2D55).copy(alpha = 0.35f), Color.Transparent), center = Offset(1100f, 1500f), radius = 900f))
            .background(Brush.radialGradient(listOf(Color(0xFF5AC8FA).copy(alpha = 0.30f), Color.Transparent), center = Offset(200f, 2300f), radius = 800f))
    )
}

/** Vivid backdrop for the "Gradient" style. */
@Composable
fun GradientBackdrop() {
    val accent = Accents[Prefs.accent]
    val cols = ThemePalettes(accent)[Prefs.themeStyle.coerceIn(4, 10) - 4]
    if (Prefs.themeStyle == 8 && !Prefs.lite) {
        // Aurora: slowly drifting light
        val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "aurora")
        val k by t.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(14000), androidx.compose.animation.core.RepeatMode.Reverse), label = "k")
        Box(Modifier.fillMaxSize().drawBehind {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF020814), Color(0xFF06121F))))
            val w = size.width; val h = size.height
            drawCircle(Brush.radialGradient(listOf(Color(0xFF2DFFB3).copy(alpha = 0.45f), Color.Transparent),
                center = androidx.compose.ui.geometry.Offset(w * (0.2f + 0.5f * k), h * 0.25f), radius = w * 0.9f),
                radius = w * 0.9f, center = androidx.compose.ui.geometry.Offset(w * (0.2f + 0.5f * k), h * 0.25f))
            drawCircle(Brush.radialGradient(listOf(Color(0xFF8A5CFF).copy(alpha = 0.40f), Color.Transparent),
                center = androidx.compose.ui.geometry.Offset(w * (0.9f - 0.6f * k), h * 0.45f), radius = w),
                radius = w, center = androidx.compose.ui.geometry.Offset(w * (0.9f - 0.6f * k), h * 0.45f))
        })
    } else Box(Modifier.fillMaxSize().background(Brush.linearGradient(cols)))
}

/** Background colours for the gradient family of themes (style 4 and up). Last colour = base. */
fun ThemePalettes(accent: Color) = listOf(
    listOf(accent, Color(0xFF2A0845), Color(0xFF000000)),                 // 4 Gradient (your accent)
    listOf(Color(0xFF00B4DB), Color(0xFF0B3D91), Color(0xFF020B1F)),      // 5 Ocean
    listOf(Color(0xFFFF7E5F), Color(0xFFB0306A), Color(0xFF1E0A1E)),      // 6 Sunset
    listOf(Color(0xFF56AB2F), Color(0xFF134E2A), Color(0xFF041208)),      // 7 Forest
    listOf(Color(0xFF2DFFB3), Color(0xFF8A5CFF), Color(0xFF020814)),      // 8 Aurora (animated)
    listOf(Color(0xFFFF8AD8), Color(0xFF8E54E9), Color(0xFF1A0B2E)),      // 9 Candy
    listOf(Color(0xFFD4AF37), Color(0xFF3A2C0A), Color(0xFF0A0804)),      // 10 Gold
)

val KeyShapes = listOf("●", "▢", "■", "∅")

val FontNames = listOf("Default", "Sans", "Serif", "Mono", "Cursive", "Light", "Bold")
val AppFonts = listOf(
    androidx.compose.ui.text.font.FontFamily.Default,
    androidx.compose.ui.text.font.FontFamily.SansSerif,
    androidx.compose.ui.text.font.FontFamily.Serif,
    androidx.compose.ui.text.font.FontFamily.Monospace,
    androidx.compose.ui.text.font.FontFamily.Cursive,
    androidx.compose.ui.text.font.FontFamily(android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL)),
    androidx.compose.ui.text.font.FontFamily(android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.NORMAL)),
)
