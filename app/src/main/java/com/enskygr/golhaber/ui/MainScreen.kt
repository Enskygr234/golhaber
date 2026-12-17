package com.enskygr.golhaber.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.enskygr.golhaber.R
import com.enskygr.golhaber.ui.theme.GH

private data class Tab(val label: String, @DrawableRes val icon: Int)

private val tabs = listOf(
    Tab("Maçlar", R.drawable.ic_pitch),
    Tab("Takımım", R.drawable.ic_shield),
    Tab("Puan", R.drawable.ic_table),
    Tab("Transfer", R.drawable.ic_news),
)

const val TAB_NEWS = 3

@Composable
fun MainScreen(vm: MainViewModel, onAskPermission: () -> Unit) {
    Box(Modifier.fillMaxSize().background(GH.Bg)) {
        Tabs(vm)
        Page(vm.settingsOpen) { SettingsScreen(vm, onAskPermission) }
        Page(vm.pickerOpen) { TeamPickerScreen(vm) }
        Page(vm.openMatchId != null) { MatchDetailScreen(vm) }
    }
}

@Composable
private fun Page(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally { it / 3 } + fadeIn(),
        exit = slideOutHorizontally { it / 3 } + fadeOut(),
    ) {
        // Alttaki sekmeye dokunma geçmesin
        Box(Modifier.fillMaxSize().background(GH.Bg).pointerInput(Unit) { detectTapGestures { } }) { content() }
    }
}

@Composable
private fun Tabs(vm: MainViewModel) {
    Scaffold(
        containerColor = GH.Bg,
        topBar = { TopBar(onSettings = { vm.settingsOpen = true }) },
        bottomBar = {
            NavigationBar(containerColor = GH.Surface, tonalElevation = 0.dp) {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = vm.tab == i,
                        onClick = { vm.tab = i },
                        icon = { Icon(painterResource(t.icon), contentDescription = null) },
                        label = {
                            Text(t.label, fontSize = 13.sp, fontWeight = if (vm.tab == i) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = GH.OnGreen,
                            selectedTextColor = GH.Green,
                            indicatorColor = GH.Green,
                            unselectedIconColor = GH.Muted,
                            unselectedTextColor = GH.Muted,
                        ),
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (vm.tab) {
                0 -> ScoresScreen(vm)
                1 -> TeamScreen(vm)
                2 -> TableScreen(vm)
                else -> NewsScreen(vm)
            }
        }
    }
}

@Composable
private fun TopBar(onSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(GH.Bg).statusBarsPadding().padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Gol", color = GH.Text, fontFamily = GH.Display, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text("Haber", color = GH.Green, fontFamily = GH.Display, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onSettings) {
            Icon(Icons.Filled.Settings, contentDescription = "Ayarlar", tint = GH.Muted)
        }
    }
}
