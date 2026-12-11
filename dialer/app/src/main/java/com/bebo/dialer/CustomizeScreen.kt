package com.bebo.dialer

import android.content.Intent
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
private fun Section(title: String, content: @Composable () -> Unit) {
    Text(title.uppercase(), fontSize = 13.sp, color = Color.Gray,
        modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 22.dp, bottom = 6.dp))
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).glass(RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
            .background(if (Prefs.themeStyle != 0) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f)).padding(14.dp)
    ) { content() }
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
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { Media.save(ctx, uri, name) }
            Prefs.mediaVersion++
            if (ok) { Prefs.setXf(name, Xf()); editing = true }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = {
            launcher.launch(PickVisualMediaRequest(
                if (video) ActivityResultContracts.PickVisualMedia.VideoOnly
                else ActivityResultContracts.PickVisualMedia.ImageOnly))
        }) { Text(tr(if (video) "choose_video" else "choose_image")) }
        if (has) {
            OutlinedButton(onClick = { editing = true }) { Text(tr("adjust")) }
            TextButton(onClick = { Media.delete(ctx, name); Prefs.mediaVersion++ }) {
                Text(tr("remove"), color = IosRed)
            }
        }
    }
}

@Composable
fun CustomizeScreen(isDefault: Boolean, requestDefault: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        LargeTitle(tr("customize"))

        Button(
            onClick = { ctx.startActivity(Intent(ctx, InCallActivity::class.java).putExtra("preview", true)) },
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = IosGreen),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(50.dp)
        ) { Text(tr("preview"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }

        Section(tr("style")) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(listOf("th_classic", "th_glass", "th_neon", "th_amoled", "th_gradient")) { i, k ->
                    val a = Accents[Prefs.accent]
                    val bg = when (i) {
                        0 -> Brush.verticalGradient(listOf(Color(0xFFF2F2F7), Color(0xFFD1D1D6)))
                        1 -> Brush.linearGradient(listOf(a.copy(alpha = 0.7f), Color(0xFF151530), Color(0xFFFF2D55).copy(alpha = 0.5f)))
                        2 -> Brush.verticalGradient(listOf(Color.Black, Color(0xFF07070C)))
                        3 -> Brush.verticalGradient(listOf(Color.Black, Color.Black))
                        else -> Brush.linearGradient(listOf(a, Color(0xFF2A0845), Color.Black))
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
            ToggleRow(tr("glass_call"), Prefs.glassCall) { Prefs.glassCall = it }
            Text(tr("nav_style"), color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
            Chips(listOf(tr("nav_bar"), tr("nav_float"), tr("nav_min")), Prefs.navStyle) { Prefs.navStyle = it; Prefs.save() }
            Text(tr("contact_style"), color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
            Chips(listOf(tr("cs_list"), tr("cs_grid"), tr("cs_compact")), Prefs.contactStyle) { Prefs.contactStyle = it; Prefs.save() }
            Text(tr("key_shape"), color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
            Segmented(listOf(tr("sh_circle"), tr("sh_rounded"), tr("sh_square"), tr("sh_minimal")), Prefs.keyShape) {
                Prefs.keyShape = it; Prefs.save()
            }
            Text(tr("key_fx"), color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
            Chips(listOf(tr("fx_none"), tr("fx_bounce"), tr("fx_glow"), tr("fx_wave"), tr("fx_all"),
                tr("fx_ripple"), tr("fx_rainbow"), tr("fx_sparkle"), tr("fx_jelly")), Prefs.keyEffectRaw) {
                Prefs.keyEffectRaw = it; Prefs.save()
            }
            Row(Modifier.padding(top = 14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally)) {
                KeyButton("1", "", isDark()) {}
                KeyButton("2", "ABC", isDark()) {}
                KeyButton("3", "DEF", isDark()) {}
            }
        }

        Section(tr("edge")) {
            Chips(listOf(tr("off"), tr("edge_rainbow"), tr("edge_pulse"), tr("edge_comet"), tr("edge_neon")), Prefs.edgeStyle) {
                Prefs.edgeStyle = it; Prefs.save()
            }
            if (Prefs.edgeStyle != 0) {
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.Center) {
                    // phone-shaped preview at 40% scale
                    Box(Modifier.width(150.dp).height(300.dp).clip(RoundedCornerShape((Prefs.edgeRadius * 0.4f).dp))
                        .background(Color.Black)) {
                        EdgeLight(Modifier.fillMaxSize(), scale = 0.4f)
                        Text(if (Prefs.lite) tr("lite") else "", color = Color.Gray, fontSize = 11.sp,
                            modifier = Modifier.align(Alignment.Center).padding(8.dp))
                    }
                }
                Text(tr("edge_color"), color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EdgeColors.forEachIndexed { i, c ->
                        val fill = if (c == Color.Unspecified) Brush.sweepGradient(Accents) else Brush.linearGradient(listOf(c, c))
                        Box(Modifier.size(28.dp).clip(CircleShape).background(fill)
                            .border(if (Prefs.edgeColor == i) 3.dp else 0.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                            .clickable { Prefs.edgeColor = i; Prefs.save() })
                    }
                }
                Text(tr("edge_width"), color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 10.dp))
                Slider(Prefs.edgeWidth, { Prefs.edgeWidth = it }, valueRange = 2f..16f, onValueChangeFinished = { Prefs.save() })
                Text(tr("edge_radius"), color = MaterialTheme.colorScheme.onBackground)
                Slider(Prefs.edgeRadius, { Prefs.edgeRadius = it }, valueRange = 0f..70f, onValueChangeFinished = { Prefs.save() })
                Text(tr("edge_speed"), color = MaterialTheme.colorScheme.onBackground)
                Slider(Prefs.edgeSpeed, { Prefs.edgeSpeed = it }, valueRange = 0.3f..3f, onValueChangeFinished = { Prefs.save() })
                Text(tr("edge_hint"), color = Color.Gray, fontSize = 13.sp)
            }
        }

        Section(tr("sim_sec")) {
            val sims = remember { Sims.list(ctx) }
            Chips(listOf(tr("sim_ask")) + sims.map { it.label }, Prefs.simChoice.coerceAtMost(sims.size)) {
                Prefs.simChoice = it; Prefs.save()
            }
            if (sims.isEmpty()) Text(tr("no_sim"), color = Color.Gray, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        }

        Section(tr("speed_dial")) { SpeedDialSettings() }

        Section(tr("perf")) {
            ToggleRow(tr("lite"), Prefs.lite) { Prefs.lite = it }
            Text(tr("lite_hint"), color = Color.Gray, fontSize = 13.sp)
        }

        Section(tr("screen")) {
            ToggleRow(tr("fullscreen"), Prefs.fullscreen) { Prefs.fullscreen = it }
            ToggleRow(tr("pip"), Prefs.pip) { Prefs.pip = it }
            Text(tr("pip_hint"), color = Color.Gray, fontSize = 13.sp)
        }

        Section(tr("spam_sec")) {
            ToggleRow(tr("spam_check"), Prefs.spamCheck) { Prefs.spamCheck = it }
            ToggleRow(tr("auto_block"), Prefs.autoBlockSpam) { Prefs.autoBlockSpam = it }
            Text(tr("spam_hint"), color = Color.Gray, fontSize = 13.sp)
        }

        Section(tr("access")) {
            Text(tr("access_hint"), color = Color.Gray, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
            ToggleRow(tr("announce"), Prefs.announceCaller) { Prefs.announceCaller = it; if (it) Speech.init(ctx) }
            ToggleRow(tr("speak_keys"), Prefs.speakKeys) { Prefs.speakKeys = it; if (it) Speech.init(ctx) }
            ToggleRow(tr("large_text"), Prefs.largeText) { Prefs.largeText = it }
            ToggleRow(tr("flash"), Prefs.flashAlert) { Prefs.flashAlert = it }
            ToggleRow(tr("screen_flash"), Prefs.screenFlash) { Prefs.screenFlash = it }
            ToggleRow(tr("vibe"), Prefs.strongVibe) { Prefs.strongVibe = it }
            OutlinedButton(onClick = { Speech.init(ctx); Speech.say("Bebo ${trNow("is_calling")}") },
                modifier = Modifier.padding(top = 6.dp)) { Text(tr("test_voice")) }
        }

        Section(tr("language")) {
            Segmented(Languages, Prefs.lang) { Prefs.lang = it; Prefs.save() }
        }

        Section(tr("incoming_style")) {
            Segmented(listOf(tr("st_buttons"), tr("st_slide"), tr("st_pulse")), Prefs.incomingStyle) {
                Prefs.incomingStyle = it; Prefs.save()
            }
        }

        Section(tr("video_call")) {
            MediaPicker(Media.VIDEO, video = true)
            ToggleRow(tr("video_sound"), Prefs.videoSound) { Prefs.videoSound = it }
        }

        Section(tr("wall_call")) { MediaPicker(Media.CALL, video = false) }
        Section(tr("wall_app")) { MediaPicker(Media.MAIN, video = false) }

        Section(tr("dim") + " / " + tr("blur")) {
            Text(tr("dim"), color = MaterialTheme.colorScheme.onBackground)
            Slider(Prefs.dim, { Prefs.dim = it }, valueRange = 0f..0.85f, onValueChangeFinished = { Prefs.save() })
            Text(tr("blur"), color = MaterialTheme.colorScheme.onBackground)
            Slider(Prefs.blur.toFloat(), { Prefs.blur = it.toInt() }, valueRange = 0f..30f, onValueChangeFinished = { Prefs.save() })
        }

        Section(tr("accent")) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Accents.forEachIndexed { i, c ->
                    Box(
                        Modifier.size(32.dp).clip(CircleShape).background(c)
                            .clickable { Prefs.accent = i; Prefs.save() },
                        contentAlignment = Alignment.Center
                    ) { if (Prefs.accent == i) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                }
            }
        }

        Section(tr("appearance")) {
            Segmented(listOf(tr("system"), tr("light"), tr("dark")), Prefs.darkMode) { Prefs.darkMode = it; Prefs.save() }
        }

        Section(tr("call_bg")) {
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

        Section(tr("keypad_sec")) {
            ToggleRow(tr("outlined"), Prefs.outlinedKeys) { Prefs.outlinedKeys = it }
            ToggleRow(tr("letters"), Prefs.showLetters) { Prefs.showLetters = it }
            ToggleRow(tr("haptics"), Prefs.haptics) { Prefs.haptics = it }
            Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                KeyButton("5", "JKL", isDark()) {}
            }
        }

        Section(tr("default_app")) {
            if (isDefault) Text(tr("is_default"), color = IosGreen, fontWeight = FontWeight.SemiBold)
            else OutlinedButton(onClick = requestDefault) { Text(tr("set_default")) }
        }
    }
}
