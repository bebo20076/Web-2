package com.bebo.dialer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Text(title.uppercase(), fontSize = 13.sp, color = Color.Gray,
        modifier = Modifier.padding(start = 32.dp, top = 22.dp, bottom = 6.dp))
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(14.dp)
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

@Composable
fun CustomizeScreen(isDefault: Boolean, requestDefault: () -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        LargeTitle("Customize")

        Section("Accent color") {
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

        Section("Appearance") {
            Segmented(listOf("System", "Light", "Dark"), Prefs.darkMode) { Prefs.darkMode = it; Prefs.save() }
        }

        Section("Call screen background") {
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

        Section("Keypad") {
            ToggleRow("Outlined keys", Prefs.outlinedKeys) { Prefs.outlinedKeys = it }
            ToggleRow("Show letters (ABC)", Prefs.showLetters) { Prefs.showLetters = it }
            ToggleRow("Haptic feedback", Prefs.haptics) { Prefs.haptics = it }
            Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                KeyButton("5", "JKL", isDark()) {}
            }
        }

        Section("Default phone app") {
            if (isDefault) Text("✓ This is your default Phone app", color = IosGreen, fontWeight = FontWeight.SemiBold)
            else Button(onClick = requestDefault) { Text("Set as default") }
        }
    }
}
