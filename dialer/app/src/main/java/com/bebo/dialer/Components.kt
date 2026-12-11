package com.bebo.dialer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Avatar(name: String, size: Dp = 44.dp) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.55f), accent))),
        contentAlignment = Alignment.Center
    ) {
        Text(initials(name), color = Color.White, fontWeight = FontWeight.SemiBold,
            fontSize = (size.value * 0.38f).sp)
    }
}

/** iOS-style round keypad key. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeyButton(
    digit: String, letters: String, dark: Boolean, onDark: Boolean = false,
    size: Dp = 78.dp, onLong: (() -> Unit)? = null, onClick: () -> Unit,
) {
    val fill = when {
        onDark -> Color.White.copy(alpha = 0.18f)
        dark -> Color(0xFF333333)
        else -> Color(0xFFE5E5EA)
    }
    val text = if (dark || onDark) Color.White else Color.Black
    var m = Modifier.size(size).clip(CircleShape)
    m = if (Prefs.outlinedKeys && !onDark)
        m.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
    else m.background(fill)
    Box(m.combinedClickable(onClick = onClick, onLongClick = onLong), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(digit, color = text, fontSize = 34.sp, fontWeight = FontWeight.Normal)
            if (Prefs.showLetters && letters.isNotEmpty())
                Text(letters, color = text, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        }
    }
}

val Keys = listOf(
    "1" to "", "2" to "ABC", "3" to "DEF",
    "4" to "GHI", "5" to "JKL", "6" to "MNO",
    "7" to "PQRS", "8" to "TUV", "9" to "WXYZ",
    "*" to "", "0" to "+", "#" to "",
)
