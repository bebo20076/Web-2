package com.bebo.dialer

import androidx.compose.ui.graphics.toArgb

import androidx.compose.foundation.gestures.detectDragGestures

import androidx.compose.foundation.gestures.detectTapGestures

import androidx.compose.ui.input.pointer.pointerInput

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BorderOuter
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.graphics.vector.ImageVector
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SimCardDownload
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun Section(title: String, help: String? = null, content: @Composable () -> Unit) {
    var showHelp by remember { mutableStateOf(false) }
    if (showHelp && help != null) AlertDialog(
        onDismissRequest = { showHelp = false },
        title = { Text(title) },
        text = { Text(tr(help), fontSize = 15.sp) },
        confirmButton = { TextButton(onClick = { showHelp = false }) { Text("OK") } }
    )
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp).themedCard(RoundedCornerShape(24.dp)).padding(18.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 4.dp, height = 18.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.primary))
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).padding(start = 10.dp))
            if (help != null) Box(Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                .clickable { showHelp = true }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Info, tr("help"), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
        }
        content()
    }
}

@Composable
private fun ToggleRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onBackground, fontSize = 17.sp)
        Switch(value, { onChange(it); Prefs.save() },
            colors = SwitchDefaults.colors(checkedTrackColor = IosGreen, checkedThumbColor = Color.White))
    }
}

/** Row with "choose" + "remove" for one media file. */
@Composable
private fun MediaPicker(name: String, video: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val has = remember(Prefs.mediaVersion) { Media.exists(ctx, name) }
    var editing by remember { mutableStateOf(false) }
    if (editing) MediaEditor(name, video) { editing = false }
    val launcher = rememberLauncherForActivityResult(PickFromGallery()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { Media.save(ctx, uri, name) }
            Prefs.mediaVersion++
            if (ok) { Prefs.setXf(name, Xf()); editing = true }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = {
            launcher.launch(video)
        }) { Text(tr(if (video) "choose_video" else "choose_image")) }
        if (has) {
            OutlinedButton(onClick = { editing = true }) { Text(tr("adjust")) }
            TextButton(onClick = { Media.delete(ctx, name); Prefs.mediaVersion++ }) {
                Text(tr("remove"), color = IosRed)
            }
        }
    }
}

class Category(val key: String, val icon: ImageVector, val sumKey: String)

private val CatColors = listOf(
    0xFFFF5F6D to 0xFFFFC371, 0xFF4776E6 to 0xFF8E54E9, 0xFF11998E to 0xFF38EF7D, 0xFFFC466B to 0xFF3F5EFB,
    0xFFF7971E to 0xFFFFD200, 0xFF00C6FF to 0xFF0072FF, 0xFFEE0979 to 0xFFFF6A00, 0xFF8E2DE2 to 0xFF4A00E0,
    0xFF56AB2F to 0xFFA8E063, 0xFF614385 to 0xFF516395, 0xFF232526 to 0xFF616161, 0xFFDA22FF to 0xFF9733EE,
).map { (a, b) -> Brush.linearGradient(listOf(Color(a), Color(b))) }

private fun catBrush(key: String) = CatColors[Categories.indexOfFirst { it.key == key }.coerceAtLeast(0) % CatColors.size]

val Categories = listOf(
    Category("cat_health", Icons.Filled.HealthAndSafety, "sum_health"),
    Category("cat_lines", Icons.Filled.SimCardDownload, "sum_lines"),
    Category("cat_look", Icons.Filled.Palette, "sum_look"),
    Category("cat_keypad", Icons.Filled.Dialpad, "sum_keypad"),
    Category("cat_incoming", Icons.Filled.PhoneInTalk, "sum_incoming"),
    Category("cat_media", Icons.Filled.Image, "sum_media"),
    Category("cat_card", Icons.Filled.Person, "sum_card"),
    Category("cat_edge", Icons.Filled.BorderOuter, "sum_edge"),
    Category("cat_sound", Icons.Filled.MusicNote, "sum_sound"),
    Category("cat_sim", Icons.Filled.SimCard, "sum_sim"),
    Category("cat_spam", Icons.Filled.Shield, "sum_spam"),
    Category("cat_access", Icons.Filled.RecordVoiceOver, "sum_access"),
    Category("cat_system", Icons.Filled.Settings, "sum_system"),
)

/** Settings home: a list of categories; tapping one opens its page. */
@Composable
fun SettingsScreen(isDefault: Boolean, requestDefault: () -> Unit, onClose: () -> Unit) {
    var open by remember { mutableStateOf<Category?>(null) }
    BackHandler { if (open != null) open = null else onClose() }
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 30.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { if (open != null) open = null else onClose() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                Text(" " + if (open != null) tr("settings") else tr("back"))
            }
        }
        val cat = open
        if (cat == null) {
            val accent = MaterialTheme.colorScheme.primary
            // hero card
            Column(
                Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.55f), Color(0xFF1A1A2E))))
                    .padding(22.dp)
            ) {
                Text(tr("settings"), fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(tr("settings_sub"), fontSize = 14.sp, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.padding(top = 2.dp))
                Row(
                    Modifier.padding(top = 16.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.22f))
                        .clickable { ctx.startActivity(Intent(ctx, InCallActivity::class.java).putExtra("preview", true)) }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.PhoneInTalk, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text("  " + tr("preview"), color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
            // search
            var q by remember { mutableStateOf("") }
            androidx.compose.material3.OutlinedTextField(q, { q = it }, singleLine = true,
                placeholder = { Text(tr("search")) }, shape = RoundedCornerShape(50),
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            val shown = Categories.filter { q.isBlank() || tr(it.key).contains(q, true) || tr(it.sumKey).contains(q, true) }
            // grid of tiles
            Column(Modifier.padding(12.dp)) {
                shown.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { c ->
                            Column(
                                Modifier.weight(1f).padding(5.dp).height(128.dp).themedCard(RoundedCornerShape(24.dp))
                                    .clickable { open = c }.padding(14.dp)
                            ) {
                                Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(catBrush(c.key)),
                                    contentAlignment = Alignment.Center) {
                                    Icon(c.icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                                Spacer(Modifier.weight(1f))
                                Text(tr(c.key), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground, maxLines = 1)
                                Text(tr(c.sumKey), fontSize = 11.sp, color = Color.Gray, maxLines = 2, lineHeight = 13.sp)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            // quiet rate / share links at the very bottom of settings (never pops up by itself)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp), horizontalArrangement = Arrangement.Center) {
                TextButton(onClick = {
                    val pkg = ctx.packageName
                    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))) }
                    catch (_: Exception) {
                        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))) } catch (_: Exception) {}
                    }
                }) { Text("⭐ " + tr("rate_app"), color = Color.Gray, fontSize = 14.sp) }
                Text("·", color = Color.Gray, modifier = Modifier.align(Alignment.CenterVertically))
                TextButton(onClick = {
                    val link = "https://play.google.com/store/apps/details?id=${ctx.packageName}"
                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, trNow("share_text") + "\n" + link), null))
                }) { Text("📤 " + tr("share_app"), color = Color.Gray, fontSize = 14.sp) }
            }
            TextButton(onClick = {
                try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://bebo20076.github.io/Web-2/privacy.html"))) } catch (_: Exception) {}
            }, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp)) {
                Text(tr("privacy"), color = Color.Gray, fontSize = 13.sp)
            }
        } else {
            // category header
            Row(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(catBrush(cat.key)).padding(20.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center) { Icon(cat.icon, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
                Column(Modifier.padding(start = 14.dp)) {
                    Text(tr(cat.key), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(tr(cat.sumKey), fontSize = 13.sp, color = Color.White.copy(alpha = 0.85f))
                }
            }
            when (cat.key) {
                "cat_look" -> LookPage()
                "cat_keypad" -> KeypadPage()
                "cat_incoming" -> IncomingPage()
                "cat_media" -> MediaPage()
                "cat_edge" -> EdgePage()
                "cat_sound" -> SoundPage()
                "cat_sim" -> SimPage()
                "cat_spam" -> SpamPage()
                "cat_health" -> HealthPage(isDefault, requestDefault)
                "cat_lines" -> LinesPage()
                "cat_access" -> AccessPage()
                "cat_system" -> SystemPage(isDefault, requestDefault)
                "cat_card" -> CardPage()
            }
            val resetCtx = LocalContext.current
            var askReset by remember { mutableStateOf(false) }
            OutlinedButton(onClick = { askReset = true }, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text(tr("reset_page"), color = IosRed)
            }
            if (askReset) androidx.compose.material3.AlertDialog(onDismissRequest = { askReset = false },
                text = { Text(tr("reset_q")) },
                confirmButton = { TextButton(onClick = {
                    Prefs.reset(resetCtx, ResetKeys[cat.key].orEmpty())
                    if (cat.key == "cat_media") listOf(Media.MAIN, Media.CALL, Media.VIDEO).forEach { Prefs.setXf(it, Xf()) }
                    askReset = false
                }) { Text(tr("reset"), color = IosRed) } },
                dismissButton = { TextButton(onClick = { askReset = false }) { Text(tr("cancel")) } })
        }
    }
}

@Composable
private fun Label(key: String) = Text(tr(key), color = MaterialTheme.colorScheme.onBackground,
    modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))

@Composable
private fun Hint(key: String) = Text(tr(key), color = Color.Gray, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))

@Composable
private fun LookPage() {
    Section(tr("packs"), null) {
        // full theme packs: one tap changes background, keys, font, lists, edge light and animations together
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(ThemePacks) { _, p ->
                Column(Modifier.width(110.dp).clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(p.preview))
                    .clickable { p.apply(); Prefs.save() }.padding(12.dp)) {
                    Text(p.emoji, fontSize = 26.sp)
                    Text(p.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = AppFonts[p.font])
                }
            }
        }
    }
    Section(tr("style"), "help_style") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(listOf("th_classic", "th_glass", "th_neon", "th_amoled", "th_gradient", "th_ocean", "th_sunset", "th_forest", "th_aurora", "th_candy", "th_gold")) { i, k ->
                val a = Accents[Prefs.accent]
                val bg = when (i) {
                    0 -> Brush.verticalGradient(listOf(Color(0xFFF2F2F7), Color(0xFFD1D1D6)))
                    1 -> Brush.linearGradient(listOf(a.copy(alpha = 0.7f), Color(0xFF151530), Color(0xFFFF2D55).copy(alpha = 0.5f)))
                    2 -> Brush.verticalGradient(listOf(Color.Black, Color(0xFF07070C)))
                    3 -> Brush.verticalGradient(listOf(Color.Black, Color.Black))
                    else -> Brush.linearGradient(ThemePalettes(a)[i - 4])
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.width(70.dp).height(96.dp).clip(RoundedCornerShape(14.dp)).background(bg)
                            .border(if (Prefs.themeStyle == i) 3.dp else 1.dp,
                                if (Prefs.themeStyle == i) a else Color.Gray.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .clickable { Prefs.themeStyle = i; Prefs.save() },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.size(26.dp).clip(CircleShape)
                            .background(if (i == 0) Color(0xFFE5E5EA) else Color.White.copy(alpha = 0.18f))
                            .then(if (i == 2) Modifier.border(1.5.dp, a, CircleShape) else Modifier))
                    }
                    Text(tr(k), fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
    Section(tr("accent"), "help_accent") {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Accents.forEachIndexed { i, c ->
                Box(Modifier.size(32.dp).clip(CircleShape).background(c).clickable { Prefs.accent = i; Prefs.save() },
                    contentAlignment = Alignment.Center) {
                    if (Prefs.accent == i) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    else if (i == WALL_ACCENT) Icon(Icons.Filled.Image, null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        }
        Hint("wall_accent_hint")
    }
    Section(tr("appearance"), "help_appearance") {
        Segmented(listOf(tr("system"), tr("light"), tr("dark")), Prefs.darkMode) { Prefs.darkMode = it; Prefs.save() }
        Text(tr("font"), fontSize = 15.sp, color = Color.Gray, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FontNames.forEachIndexed { i, n ->
                androidx.compose.material3.FilterChip(Prefs.font == i, { Prefs.font = i; Prefs.save() },
                    label = { Text(n, fontFamily = AppFonts[i]) })
            }
        }
        if (Prefs.themeStyle != 0) Hint("appearance_note")
    }
    Section(tr("nav_style"), "help_nav") {
        Chips(listOf(tr("nav_bar"), tr("nav_float"), tr("nav_min")), Prefs.navStyle) { Prefs.navStyle = it; Prefs.save() }
    }
    Section(tr("contact_style"), "help_contacts") {
        Chips(listOf(tr("cs_list"), tr("cs_grid"), tr("cs_compact"), tr("cs_cards"), tr("cs_big"), tr("cs_pills")), Prefs.contactStyle) { Prefs.contactStyle = it; Prefs.save() }
    }
}

@Composable
private fun KeypadPage() {
    Section(tr("key_shape"), "help_shape") {
        Chips(listOf(tr("sh_circle"), tr("sh_rounded"), tr("sh_square"), tr("sh_minimal"), tr("sh_pill"), tr("sh_neon"), tr("sh_gradient"), tr("sh_hex")), Prefs.keyShape) {
            Prefs.keyShape = it; Prefs.save()
        }
    }
    Section(tr("key_fx"), "help_fx") {
        Chips(listOf(tr("fx_none"), tr("fx_bounce"), tr("fx_glow"), tr("fx_wave"), tr("fx_all"),
            tr("fx_ripple"), tr("fx_rainbow"), tr("fx_sparkle"), tr("fx_jelly")), Prefs.keyEffectRaw) {
            Prefs.keyEffectRaw = it; Prefs.save()
        }
        Row(Modifier.padding(top = 14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally)) {
            KeyButton("1", "", isDark()) {}
            KeyButton("2", "ABC", isDark()) {}
            KeyButton("3", "DEF", isDark()) {}
        }
        if (Prefs.lite) Hint("lite_on_note")
    }
    Section(tr("keypad_sec"), "help_keypad") {
        ToggleRow(tr("outlined"), Prefs.outlinedKeys) { Prefs.outlinedKeys = it }
        ToggleRow(tr("letters"), Prefs.showLetters) { Prefs.showLetters = it }
        ToggleRow(tr("haptics"), Prefs.haptics) { Prefs.haptics = it }
    }
}

@Composable
private fun IncomingPage() {
    Section(tr("incoming_style"), "help_incoming") {
        Chips(listOf(tr("st_buttons"), tr("st_slide"), tr("st_pulse"), tr("st_swipe_up"), tr("st_hold"), tr("st_big")), Prefs.incomingStyle) {
            Prefs.incomingStyle = it; Prefs.save()
        }
        Text(tr("anim_open"), fontSize = 15.sp, color = Color.Gray, modifier = Modifier.padding(top = 12.dp))
        Chips(listOf(tr("none"), tr("an_slide"), tr("an_zoom"), tr("an_circle"), tr("an_flip")), Prefs.openAnim) { Prefs.openAnim = it; Prefs.save() }
        Text(tr("anim_close"), fontSize = 15.sp, color = Color.Gray, modifier = Modifier.padding(top = 12.dp))
        Chips(listOf(tr("none"), tr("an_shrink"), tr("an_slide_down"), tr("an_spin")), Prefs.endAnim) { Prefs.endAnim = it; Prefs.save() }
        ToggleRow(tr("end_screen"), Prefs.endScreen) { Prefs.endScreen = it; Prefs.save() }
        ToggleRow(tr("glass_call"), Prefs.glassCall) { Prefs.glassCall = it }
    }
    Section(tr("call_bg"), "help_call_bg") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(CallBackgrounds) { i, bg ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.width(64.dp).height(110.dp).clip(RoundedCornerShape(14.dp))
                            .background(Brush.verticalGradient(bg.colors))
                            .then(if (Prefs.callBg == i) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)) else Modifier)
                            .clickable { Prefs.callBg = i; Prefs.save() }
                    )
                    Text(bg.name, fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun MediaPage() {
    Section(tr("video_call"), "help_video") {
        MediaPicker(Media.VIDEO, video = true)
        ToggleRow(tr("video_sound"), Prefs.videoSound) { Prefs.videoSound = it }
    }
    Section(tr("wall_call"), "help_wall_call") { MediaPicker(Media.CALL, video = false) }
    Section(tr("wall_app"), "help_wall_app") { MediaPicker(Media.MAIN, video = false) }
    Section(tr("dim") + " / " + tr("blur"), "help_dim") {
        Text(tr("dim"), color = MaterialTheme.colorScheme.onBackground)
        Slider(Prefs.dim, { Prefs.dim = it }, valueRange = 0f..0.85f, onValueChangeFinished = { Prefs.save() })
        Text(tr("blur"), color = MaterialTheme.colorScheme.onBackground)
        Slider(Prefs.blur.toFloat(), { Prefs.blur = it.toInt() }, valueRange = 0f..30f, onValueChangeFinished = { Prefs.save() })
    }
}

@Composable
private fun EdgePage() {
    val ctx = LocalContext.current
    Section(tr("edge"), "help_edge") {
        Chips(listOf(tr("off"), tr("edge_rainbow"), tr("edge_pulse"), tr("edge_comet"), tr("edge_neon"), tr("edge_fire"), tr("edge_ocean"), tr("edge_heart"), tr("edge_sparkle"), tr("edge_party")), Prefs.edgeStyle) {
            Prefs.edgeStyle = it; Prefs.save()
        }
        if (Prefs.edgeStyle != 0) {
            Button(onClick = { ctx.startActivity(Intent(ctx, EdgePreviewActivity::class.java)) },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) { Text(tr("edge_full_preview")) }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.Center) {
                Box(Modifier.width(150.dp).height(300.dp).clip(RoundedCornerShape((Prefs.edgeRadius * 0.4f).dp))
                    .background(Color.Black)) {
                    EdgeLight(Modifier.fillMaxSize(), scale = 0.4f)
                }
            }
            Label("edge_color")
            var wheel by remember { mutableStateOf(false) }
            if (wheel) ColorWheelDialog(Color(Prefs.edgeCustom), { wheel = false }) {
                Prefs.edgeCustom = it.toArgb(); Prefs.edgeColor = -1; Prefs.save(); wheel = false
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                // the wheel = pick any color you want
                Box(Modifier.size(34.dp).clip(CircleShape).background(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                    .border(if (Prefs.edgeColor == -1) 3.dp else 0.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                    .clickable { wheel = true }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(14.dp).clip(CircleShape).background(if (Prefs.edgeColor == -1) Color(Prefs.edgeCustom) else Color.White))
                }
                EdgeColors.forEachIndexed { i, c ->
                    if (c == Color.Unspecified) return@forEachIndexed
                    Box(Modifier.size(28.dp).clip(CircleShape).background(c)
                        .border(if (Prefs.edgeColor == i) 3.dp else 0.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                        .clickable { Prefs.edgeColor = i; Prefs.save() })
                }
            }
            if (Prefs.edgeStyle in listOf(1, 5, 6, 9)) Text(tr("edge_color_note"), fontSize = 12.sp, color = Color.Gray)
            Label("edge_width")
            Slider(Prefs.edgeWidth, { Prefs.edgeWidth = it }, valueRange = 2f..16f, onValueChangeFinished = { Prefs.save() })
            Text(tr("edge_radius"), color = MaterialTheme.colorScheme.onBackground)
            Slider(Prefs.edgeRadius, { Prefs.edgeRadius = it }, valueRange = 0f..70f, onValueChangeFinished = { Prefs.save() })
            Text(tr("edge_speed"), color = MaterialTheme.colorScheme.onBackground)
            Slider(Prefs.edgeSpeed, { Prefs.edgeSpeed = it }, valueRange = 0.3f..3f, onValueChangeFinished = { Prefs.save() })
            Label("edge_sides")
            EdgeSides(MaterialTheme.colorScheme.onBackground)
            Hint("edge_sides_hint")
            if (Prefs.lite) Hint("lite_on_note")
        }
    }
}

@Composable
private fun SoundPage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { Media.save(ctx, uri, Ringback.CUSTOM_FILE) }
            if (ok) { Prefs.ringback = 7; Prefs.save(); Toast.makeText(ctx, trNow("saved"), Toast.LENGTH_SHORT).show() }
        }
    }
    Section(tr("ringback"), "help_ringback") {
        Chips(listOf(tr("rb_off"), "🐦 " + tr("rb_bird"), "🐱 " + tr("rb_cat"), "🦆 " + tr("rb_duck"),
            "👾 " + tr("rb_8bit"), "🔫 " + tr("rb_laser"), "🫧 " + tr("rb_bubbles"), "📁 " + tr("rb_custom")), Prefs.ringback) {
            if (it == 7) pickAudio.launch(arrayOf("audio/*"))
            else { Prefs.ringback = it; Prefs.save(); Ringback.start(ctx, it, preview = true) }
        }
        if (Prefs.ringback != 0) {
            Label("rb_volume")
            Slider(Prefs.ringbackVol, { Prefs.ringbackVol = it }, valueRange = 0.05f..1f,
                onValueChangeFinished = { Prefs.save(); Ringback.start(ctx, Prefs.ringback, preview = true) })
        }
        if (Prefs.ringback != 0) OutlinedButton(onClick = { Ringback.start(ctx, Prefs.ringback, preview = true) },
            modifier = Modifier.padding(top = 10.dp)) { Text("▶ " + tr("listen")) }
        Hint("rb_note")
    }
    val vibes = listOf(tr("vb_off"), tr("vb_tap"), tr("vb_double"), tr("vb_long"), "💓 " + tr("vb_heart"), tr("vb_triple"), "🆘 SOS",
        "🌊 " + tr("vb_wave"), "⚡ " + tr("vb_rapid"), "🚪 " + tr("vb_knock"), "💓💓 " + tr("vb_heart2"), "💃 Cha-cha")
    Section(tr("vibe_answer"), "help_vibes") {
        Chips(vibes, Prefs.vibeAnswer) { Prefs.vibeAnswer = it; Prefs.save(); if (it > 0) CallVibes.play(ctx, it - 1) }
    }
    Section(tr("vibe_end")) {
        Chips(vibes, Prefs.vibeEnd) { Prefs.vibeEnd = it; Prefs.save(); if (it > 0) CallVibes.play(ctx, it - 1) }
    }
    Section(tr("vibe_mine")) {
        Chips(vibes, Prefs.vibeMine) { Prefs.vibeMine = it; Prefs.save(); if (it > 0) CallVibes.play(ctx, it - 1) }
    }
    Section(tr("ringtone"), "help_ringtone") {
        OutlinedButton(onClick = {
            try { ctx.startActivity(Intent(android.provider.Settings.ACTION_SOUND_SETTINGS)) } catch (_: Exception) {}
        }) { Text(tr("phone_ringtone")) }
        Hint("ringtone_hint")
    }
}

private val ResetKeys = mapOf(
    "cat_look" to listOf("accent", "dark", "theme", "nav", "cStyle"),
    "cat_keypad" to listOf("keyShape", "keyFx", "outlined", "haptics", "letters"),
    "cat_incoming" to listOf("inStyle", "glassCall", "callBg"),
    "cat_media" to listOf("dim", "blur", "vSound"),
    "cat_card" to listOf("cardSt", "cardA", "frame"),
    "cat_edge" to listOf("edge", "edgeC", "edgeW", "edgeR", "edgeS", "edgeT", "edgeB", "edgeL", "edgeRt"),
    "cat_sound" to listOf("rbVol", "rb", "vbA", "vbE", "vbM"),
    "cat_sim" to listOf("sim"),
    "cat_spam" to listOf("spam", "autoBlock"),
    "cat_access" to listOf("annT", "annS", "announce", "flash", "sFlash", "vibe", "speakKeys", "large"),
    "cat_system" to listOf("lite", "full", "pip", "favPhone", "missedTab"),
)

@Composable
private fun CardPage() {
    val accent = MaterialTheme.colorScheme.primary
    Section(tr("card_style"), "help_card") {
        Chips(listOf(tr("card_auto"), tr("th_glass"), tr("card_solid"), tr("card_clear"), tr("card_accent")), Prefs.cardStyle) {
            Prefs.cardStyle = it; Prefs.save()
        }
        Label("card_alpha")
        Slider(Prefs.cardAlpha, { Prefs.cardAlpha = it }, valueRange = 0.2f..1.6f, onValueChangeFinished = { Prefs.save() })
        // live preview
        Column(Modifier.fillMaxWidth().padding(top = 8.dp).themedCard().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Bebo", fontSize = 22.sp, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                Avatar("Bebo", 56.dp)
            }
        }
    }
    Section(tr("card_bg"), "help_card_bg") { MediaPicker(CARD_BG, video = false) }
    Section(tr("frame"), "help_frame") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(FrameKeys) { i, k ->
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { Prefs.frame = i; Prefs.save() }
                        .border(if (Prefs.frame == i) 2.dp else 0.dp, if (Prefs.frame == i) accent else Color.Transparent, RoundedCornerShape(12.dp))
                        .padding(6.dp)) {
                    Box(Modifier.size(58.dp).avatarFrame(i, accent), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(if (i == 0) 58.dp else 58.dp * FRAME_INNER).clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.55f), accent))))
                    }
                    Text(tr(k), fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        Hint("frame_hint")
    }
}

@Composable
private fun SimPage() {
    val ctx = LocalContext.current
    Section(tr("sim_sec"), "help_sim") {
        val sims = remember { Sims.list(ctx) }
        Chips(listOf(tr("sim_ask")) + sims.map { it.label }, Prefs.simChoice.coerceAtMost(sims.size)) {
            Prefs.simChoice = it; Prefs.save()
        }
        if (sims.isEmpty()) Hint("no_sim")
    }
    Section(tr("speed_dial"), "help_speed") { SpeedDialSettings() }
}

@Composable
private fun SpamPage() {
    Section(tr("spam_sec"), "help_spam") {
        ToggleRow(tr("spam_check"), Prefs.spamCheck) { Prefs.spamCheck = it }
        ToggleRow(tr("auto_block"), Prefs.autoBlockSpam) { Prefs.autoBlockSpam = it }
        Hint("spam_hint")
    }
}

@Composable
private fun AccessPage() {
    val ctx = LocalContext.current
    Section(tr("access"), "help_access") {
        ToggleRow(tr("announce"), Prefs.announceCaller) { Prefs.announceCaller = it; if (it) Speech.init(ctx) }
        if (Prefs.announceCaller) {
            Label("announce_times")
            Chips(listOf("1×", "2×", "3×", "∞ " + tr("until_answer")), if (Prefs.announceTimes == 0) 3 else Prefs.announceTimes - 1) {
                Prefs.announceTimes = if (it == 3) 0 else it + 1; Prefs.save()
            }
            ToggleRow(tr("announce_silent"), Prefs.announceSilent) { Prefs.announceSilent = it }
            Hint("announce_note")
        }
        ToggleRow(tr("speak_keys"), Prefs.speakKeys) { Prefs.speakKeys = it; if (it) Speech.init(ctx) }
        ToggleRow(tr("large_text"), Prefs.largeText) { Prefs.largeText = it }
        ToggleRow(tr("flash"), Prefs.flashAlert) { Prefs.flashAlert = it }
        ToggleRow(tr("screen_flash"), Prefs.screenFlash) { Prefs.screenFlash = it }
        ToggleRow(tr("vibe"), Prefs.strongVibe) { Prefs.strongVibe = it }
        OutlinedButton(onClick = { Speech.init(ctx); Speech.say("Bebo ${trNow("is_calling")}") },
            modifier = Modifier.padding(top = 6.dp)) { Text(tr("test_voice")) }
    }
}

@Composable
private fun SystemPage(isDefault: Boolean, requestDefault: () -> Unit) {
    Section(tr("language"), "help_language") {
        Chips(Languages, Prefs.lang) { Prefs.lang = it; Prefs.save() }
        TextButton(onClick = { Prefs.lang = phoneLanguage(); Prefs.save() }) { Text("📱 " + tr("lang_phone")) }
    }
    Section(tr("favorites"), "help_favphone") {
        ToggleRow(tr("fav_phone"), Prefs.favPhone) { Prefs.favPhone = it; Prefs.save() }
        ToggleRow(tr("fav_cards"), Prefs.favCards) { Prefs.favCards = it; Prefs.save() }
        ToggleRow(tr("heads_up"), Prefs.headsUp) { Prefs.headsUp = it; Prefs.save() }
        ToggleRow(tr("photo_first"), Prefs.photoFirst) { Prefs.photoFirst = it; Prefs.save() }
        ToggleRow(tr("fav_tap_call"), Prefs.favTapCall) { Prefs.favTapCall = it; Prefs.save() }
    }
    Section(tr("recents"), "help_missed_tab") {
        ToggleRow(tr("missed_tab"), Prefs.missedTab) { Prefs.missedTab = it; Prefs.save() }
    }
    Section(tr("perf"), "help_lite") {
        ToggleRow(tr("lite"), Prefs.lite) { Prefs.lite = it }
        Hint("lite_hint")
    }
    Section(tr("screen"), "help_screen") {
        ToggleRow(tr("fullscreen"), Prefs.fullscreen) { Prefs.fullscreen = it }
        ToggleRow(tr("pip"), Prefs.pip) { Prefs.pip = it }
        Hint("pip_hint")
    }
    Section(tr("default_app"), "help_default") {
        if (isDefault) Text(tr("is_default"), color = IosGreen, fontWeight = FontWeight.SemiBold)
        else OutlinedButton(onClick = requestDefault) { Text(tr("set_default")) }
    }
}

/** Real color wheel: drag on the wheel for the hue/strength, slider for brightness. */
@Composable
fun ColorWheelDialog(initial: Color, onDismiss: () -> Unit, onPick: (Color) -> Unit) {
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toArgb(), it) } }
    var h by remember { mutableStateOf(hsv[0]) }
    var s by remember { mutableStateOf(hsv[1]) }
    var v by remember { mutableStateOf(hsv[2].coerceAtLeast(0.3f)) }
    val color = Color.hsv(h, s, v)
    androidx.compose.material3.AlertDialog(onDismissRequest = onDismiss,
        confirmButton = { androidx.compose.material3.TextButton(onClick = { onPick(color) }) { Text(tr("save")) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(tr("cancel")) } },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                fun pick(o: androidx.compose.ui.geometry.Offset, size: androidx.compose.ui.unit.IntSize) {
                    val cx = size.width / 2f; val cy = size.height / 2f
                    val dx = o.x - cx; val dy = o.y - cy
                    h = ((Math.toDegrees(kotlin.math.atan2(dy, dx).toDouble()) + 360) % 360).toFloat()
                    s = (kotlin.math.sqrt(dx * dx + dy * dy) / cx).coerceIn(0f, 1f)
                }
                androidx.compose.foundation.Canvas(Modifier.size(230.dp)
                    .pointerInput(Unit) { detectTapGestures { pick(it, size) } }
                    .pointerInput(Unit) { detectDragGestures { ch, _ -> pick(ch.position, size) } }) {
                    val r = size.minDimension / 2
                    drawCircle(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)), r)
                    drawCircle(Brush.radialGradient(listOf(Color.White, Color.Transparent), radius = r), r)
                    drawCircle(Color.Black.copy(alpha = 1f - v), r)
                    val a = Math.toRadians(h.toDouble())
                    val p = center + androidx.compose.ui.geometry.Offset((kotlin.math.cos(a) * r * s).toFloat(), (kotlin.math.sin(a) * r * s).toFloat())
                    drawCircle(Color.White, 14.dp.toPx(), p)
                    drawCircle(color, 10.dp.toPx(), p)
                }
                Slider(v, { v = it }, valueRange = 0.3f..1f, modifier = Modifier.padding(top = 12.dp))
                Box(Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(18.dp)).background(color))
            }
        })
}

class ThemePack(val name: String, val emoji: String, val preview: List<Color>, val theme: Int, val accent: Int, val key: Int,
                val font: Int, val list: Int, val edge: Int, val answer: Int, val open: Int, val dark: Int = 2) {
    fun apply() {
        Prefs.themeStyle = theme; Prefs.accent = accent; Prefs.keyShape = key; Prefs.font = font; Prefs.contactStyle = list
        Prefs.edgeStyle = edge; Prefs.incomingStyle = answer; Prefs.openAnim = open; Prefs.darkMode = dark
    }
}
val ThemePacks = listOf(
    ThemePack("Cyberpunk", "🌆", listOf(Color(0xFFFF2D95), Color(0xFF00E5FF)), 8, 4, 5, 3, 5, 4, 3, 3),
    ThemePack("Paper", "📄", listOf(Color(0xFFEDE6D6), Color(0xFFB9AE96)), 0, 2, 3, 2, 2, 2, 1, 1, 1),
    ThemePack("Ocean Glass", "🌊", listOf(Color(0xFF0A84FF), Color(0xFF64D2FF)), 5, 5, 4, 5, 3, 6, 5, 2),
    ThemePack("Sunset Pop", "🌅", listOf(Color(0xFFFF9500), Color(0xFFFF2D55)), 6, 2, 6, 6, 4, 5, 4, 1),
    ThemePack("Honeycomb", "🐝", listOf(Color(0xFFFFCC00), Color(0xFF8A6D00)), 10, 2, 7, 0, 3, 8, 0, 2),
    ThemePack("Terminal", "💻", listOf(Color(0xFF0B0B0B), Color(0xFF34C759)), 3, 1, 2, 3, 2, 3, 1, 4),
    ThemePack("Candy", "🍬", listOf(Color(0xFFFF77C8), Color(0xFFB088FF)), 9, 3, 1, 4, 5, 9, 2, 2),
    ThemePack("Midnight", "🌙", listOf(Color(0xFF14142B), Color(0xFF5856D6)), 2, 7, 0, 5, 3, 7, 5, 1),
)
