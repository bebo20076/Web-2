package com.bebo.dialer

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Full-screen edge-lighting preview with live sliders, so you can match your screen's corners. */
class EdgePreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 30) window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        applyFullscreen(true)
        setContent {
            DialerTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    EdgeLight(style = if (Prefs.edgeStyle == 0) 1 else Prefs.edgeStyle)
                    Column(
                        Modifier.align(Alignment.Center).padding(28.dp).clip(RoundedCornerShape(20.dp))
                            .background(Color.White.copy(alpha = 0.08f)).padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(tr("edge_hint_full"), color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
                        Chips(listOf(tr("edge_rainbow"), tr("edge_pulse"), tr("edge_comet"), tr("edge_neon")),
                            (Prefs.edgeStyle - 1).coerceAtLeast(0)) { Prefs.edgeStyle = it + 1 }
                        Text(tr("edge_radius"), color = Color.White, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
                        Slider(Prefs.edgeRadius, { Prefs.edgeRadius = it }, valueRange = 0f..70f)
                        Text(tr("edge_width"), color = Color.White, modifier = Modifier.fillMaxWidth())
                        Slider(Prefs.edgeWidth, { Prefs.edgeWidth = it }, valueRange = 2f..16f)
                        Text(tr("edge_speed"), color = Color.White, modifier = Modifier.fillMaxWidth())
                        Slider(Prefs.edgeSpeed, { Prefs.edgeSpeed = it }, valueRange = 0.3f..3f)
                        Button(onClick = { Prefs.save(); finish() }, modifier = Modifier.padding(top = 8.dp)) { Text(tr("save")) }
                    }
                }
            }
        }
    }
}
