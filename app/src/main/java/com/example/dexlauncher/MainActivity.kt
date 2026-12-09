package com.example.dexlauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.dexlauncher.ui.*
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private val vm: DexViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Toàn màn hình (ẩn thanh trạng thái/điều hướng, vuốt mép để hiện)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { DexRoot(vm) } }
    }
}

@Composable
fun DexRoot(vm: DexViewModel) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when (vm.screen) {
            Screen.LOCK -> LockScreen(vm)
            Screen.EDIT -> LockEdit(vm)
            Screen.DESKTOP -> DesktopScreen(vm)
        }
    }
}

@Composable
fun DesktopScreen(vm: DexViewModel) {
    val ctx = LocalContext.current
    var drawer by remember { mutableStateOf(false) }
    var qp by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var ghost by remember { mutableStateOf<Ghost?>(null) }

    fun closeAll() { drawer = false; qp = false }
    fun open(id: String) {
        closeAll()
        if (id == InstalledApps.SETTINGS_ID) settings = true
        else vm.app(id)?.launch?.let { runCatching { ctx.startActivity(it) } }
    }
    BackHandler(drawer || qp || settings) { if (settings) settings = false else closeAll() }
    LaunchedEffect(ghost?.released) { if (ghost?.released == true) drawer = false }

    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { closeAll() } }) {
        DesktopWallpaper()
        val bottomBar = if (vm.dexOn) 42.dp else 0.dp
        DesktopGrid(
            vm, ghost, onGhostDone = { ghost = null }, onOpen = ::open,
            modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 28.dp, bottom = bottomBar + 8.dp)
        )
        if (vm.dexOn) {
            Taskbar(vm, onDrawer = { drawer = !drawer; qp = false }, onTray = { qp = !qp; drawer = false }, onBack = { closeAll(); settings = false },
                modifier = Modifier.align(Alignment.BottomCenter))
        } else {
            TabletStatusBar(onClick = { qp = !qp; drawer = false }, modifier = Modifier.align(Alignment.TopCenter))
        }
        if (drawer) AppDrawer(vm, dimmed = ghost != null, onOpen = ::open, onGhost = { ghost = it },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomBar + 13.dp).width(567.dp).height(507.dp))
        if (qp) QuickPanel(vm, onClose = { qp = false },
            modifier = Modifier.align(if (vm.dexOn) Alignment.BottomEnd else Alignment.TopEnd).padding(end = 15.dp, bottom = bottomBar + 8.dp, top = 40.dp))
        if (settings) SettingsWindow(vm, onClose = { settings = false },
            modifier = Modifier.align(Alignment.Center).heightIn(max = 688.dp).padding(vertical = 42.dp))
        // icon đang được kéo ra từ App drawer
        ghost?.takeIf { !it.released }?.let { g ->
            Box(Modifier.zIndex(100f).offset { IntOffset((g.pos.x - 43.dp.toPx()).roundToInt(), (g.pos.y - 40.dp.toPx()).roundToInt()) }.width(86.dp)) {
                g.app.let { AppIconCell(it, Modifier.fillMaxWidth()) }
            }
        }
    }
}
