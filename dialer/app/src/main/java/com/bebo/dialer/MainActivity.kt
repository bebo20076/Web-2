package com.bebo.dialer

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class Tab(val key: String, val icon: ImageVector) {
    Favorites("favorites", Icons.Filled.Star),
    Recents("recents", Icons.Filled.AccessTime),
    Contacts("contacts", Icons.Filled.AccountCircle),
    Keypad("keypad", Icons.Filled.Dialpad),
    Customize("customize", Icons.Filled.Palette),
}

class MainActivity : ComponentActivity() {
    private var dialNumber by mutableStateOf("")
    private var openKeypad by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            LaunchedEffect(Prefs.fullscreen) { applyFullscreen(Prefs.fullscreen) }
            DialerTheme { App(dialNumber, openKeypad) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        val n = i?.data?.schemeSpecificPart ?: return
        dialNumber = n
        openKeypad++
    }
}

@Composable
fun App(dialNumber: String, openKeypad: Int) {
    val ctx = LocalContext.current
    var tab by remember { mutableStateOf(Tab.Keypad) }
    var refresh by remember { mutableIntStateOf(0) }
    val roleManager = remember { ctx.getSystemService(RoleManager::class.java) }
    var isDefault by remember { mutableStateOf(roleManager.isRoleHeld(RoleManager.ROLE_DIALER)) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refresh++ }
    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { isDefault = roleManager.isRoleHeld(RoleManager.ROLE_DIALER); refresh++ }

    LaunchedEffect(Unit) {
        val perms = mutableListOf(
            Manifest.permission.CALL_PHONE, Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.RECORD_AUDIO,
        )
        if (Build.VERSION.SDK_INT >= 31) perms += Manifest.permission.BLUETOOTH_CONNECT
        if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
        permLauncher.launch(perms.toTypedArray())
    }
    LaunchedEffect(openKeypad) { if (openKeypad > 0) tab = Tab.Keypad }

    val requestDefault = {
        roleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER))
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    if (Prefs.glass) GlassBackdrop()
    if (Prefs.themeStyle == 4) GradientBackdrop()
    PhotoBackground(Media.MAIN, MaterialTheme.colorScheme.background)
    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            if (Prefs.navStyle != 0) FancyNav(tab) { tab = it } else
            NavigationBar(
                containerColor = if (Prefs.glass) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                modifier = Modifier.glass(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
            ) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t, onClick = { tab = t },
                        icon = { Icon(t.icon, tr(t.key)) },
                        label = { Text(tr(t.key), fontSize = 10.sp, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = Color.Transparent,
                            unselectedIconColor = Color.Gray, unselectedTextColor = Color.Gray,
                        )
                    )
                }
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            if (!isDefault) {
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(12.dp).glass(RoundedCornerShape(14.dp))
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(tr("make_default"),
                            color = MaterialTheme.colorScheme.onBackground)
                        Button(onClick = requestDefault, modifier = Modifier.padding(top = 8.dp)) {
                            Text(tr("set_default"))
                        }
                    }
                }
            }
            Box(Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = tab, label = "tabs",
                    transitionSpec = {
                        if (Prefs.lite) EnterTransition.None togetherWith ExitTransition.None
                        else {
                            val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                            (fadeIn(tween(240)) + slideInHorizontally(tween(280)) { it / 6 * dir } + scaleIn(tween(280), 0.97f)) togetherWith
                                fadeOut(tween(160))
                        }
                    }
                ) { t ->
                    when (t) {
                        Tab.Favorites -> FavoritesScreen(refresh)
                        Tab.Recents -> RecentsScreen(refresh)
                        Tab.Contacts -> ContactsScreen(refresh)
                        Tab.Keypad -> KeypadScreen(dialNumber, openKeypad)
                        Tab.Customize -> CustomizeScreen(isDefault, requestDefault)
                    }
                }
            }
        }
    }
}
}

/** Floating pill (navStyle 1) or minimal icons (navStyle 2). */
@Composable
fun FancyNav(tab: Tab, onSelect: (Tab) -> Unit) {
    val floating = Prefs.navStyle == 1
    val shape = RoundedCornerShape(32.dp)
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = if (floating) 18.dp else 0.dp, vertical = if (floating) 10.dp else 4.dp)) {
        Row(
            (if (floating) Modifier.fillMaxWidth().glass(shape).clip(shape)
                .background(if (Prefs.glass) Color.White.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant)
            else Modifier.fillMaxWidth()).padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
        ) {
            Tab.entries.forEach { t ->
                val sel = t == tab
                Column(
                    Modifier.clip(RoundedCornerShape(20.dp))
                        .background(if (sel && floating) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable { onSelect(t) }.padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(t.icon, tr(t.key), tint = if (sel) MaterialTheme.colorScheme.primary else Color.Gray,
                        modifier = Modifier.size(if (floating) 24.dp else 27.dp))
                    if (!floating) Box(Modifier.padding(top = 4.dp).size(5.dp).clip(CircleShape)
                        .background(if (sel) MaterialTheme.colorScheme.primary else Color.Transparent))
                }
            }
        }
    }
}
