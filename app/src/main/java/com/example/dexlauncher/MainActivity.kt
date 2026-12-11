package com.example.dexlauncher

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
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

    override fun onStart() {
        super.onStart()
        runCatching { vm.appWidgetHost.startListening() }
    }

    override fun onStop() {
        super.onStop()
        runCatching { vm.appWidgetHost.stopListening() }
    }

    @Deprecated("Required by AppWidgetHost.startAppWidgetConfigureActivityForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == WidgetHostHelper.REQUEST_CONFIGURE_WIDGET) {
            val pending = vm.pendingWidgetPlacement ?: return
            vm.pendingWidgetPlacement = null
            if (resultCode == Activity.RESULT_OK) {
                val added = vm.addAndroidWidget(
                    appWidgetId = pending.appWidgetId,
                    targetC = pending.targetC,
                    targetR = pending.targetR,
                    w = pending.spanW,
                    h = pending.spanH
                )
                if (!added) {
                    runCatching { vm.appWidgetHost.deleteAppWidgetId(pending.appWidgetId) }
                    Toast.makeText(this, "Desktop đã hết ô trống cho widget này", Toast.LENGTH_SHORT).show()
                }
            } else {
                runCatching { vm.appWidgetHost.deleteAppWidgetId(pending.appWidgetId) }
            }
        }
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
    val density = LocalDensity.current
    var drawer by remember { mutableStateOf(false) }
    var qp by remember { mutableStateOf(false) }
    var qpFromTop by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var settingsPage by remember { mutableStateOf("main") }
    var ghost by remember { mutableStateOf<Ghost?>(null) }
    var cascadeCount by remember { mutableIntStateOf(0) }
    var taskbarRevealed by remember { mutableStateOf(false) }

    fun finalizeBoundWidget(pending: PendingWidgetPlacement) {
        if (WidgetHostHelper.needsConfigureActivity(pending.info) && ctx is Activity) {
            vm.pendingWidgetPlacement = pending
            val started = runCatching {
                vm.appWidgetHost.startAppWidgetConfigureActivityForResult(
                    ctx,
                    pending.appWidgetId,
                    0,
                    WidgetHostHelper.REQUEST_CONFIGURE_WIDGET,
                    null
                )
                true
            }.getOrDefault(false)
            if (started) return
            vm.pendingWidgetPlacement = null
        }

        val added = vm.addAndroidWidget(
            appWidgetId = pending.appWidgetId,
            targetC = pending.targetC,
            targetR = pending.targetR,
            w = pending.spanW,
            h = pending.spanH
        )
        if (!added) {
            runCatching { vm.appWidgetHost.deleteAppWidgetId(pending.appWidgetId) }
            Toast.makeText(ctx, "Desktop đã hết ô trống cho widget này", Toast.LENGTH_SHORT).show()
        }
    }

    val bindWidgetLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pending = vm.pendingWidgetPlacement ?: return@rememberLauncherForActivityResult
        vm.pendingWidgetPlacement = null
        if (result.resultCode == Activity.RESULT_OK) {
            finalizeBoundWidget(pending)
        } else {
            runCatching { vm.appWidgetHost.deleteAppWidgetId(pending.appWidgetId) }
        }
    }

    fun requestAddPhoneWidget(pw: PhoneWidgetInfo, targetC: Int, targetR: Int) {
        val appWidgetId = runCatching { vm.appWidgetHost.allocateAppWidgetId() }.getOrNull()
        if (appWidgetId == null) {
            Toast.makeText(ctx, "Không thể khởi tạo Widget Host", Toast.LENGTH_SHORT).show()
            return
        }
        val pending = PendingWidgetPlacement(
            appWidgetId = appWidgetId,
            info = pw.info,
            targetC = targetC,
            targetR = targetR,
            spanW = pw.spanW,
            spanH = pw.spanH
        )
        val allowed = runCatching {
            vm.appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, pw.info.provider)
        }.getOrDefault(false)

        if (allowed) {
            finalizeBoundWidget(pending)
        } else {
            vm.pendingWidgetPlacement = pending
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, pw.info.provider)
            }
            runCatching { bindWidgetLauncher.launch(bindIntent) }.onFailure {
                vm.pendingWidgetPlacement = null
                runCatching { vm.appWidgetHost.deleteAppWidgetId(appWidgetId) }
                Toast.makeText(ctx, "Không thể cấp quyền gắn widget trên thiết bị này", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val autoHideTaskbar = vm.dexOn && vm.flag("autohide")

    fun closeAll() {
        drawer = false
        qp = false
        if (autoHideTaskbar) taskbarRevealed = false
    }

    fun openSettingsWindow(page: String = "main") {
        closeAll()
        settingsPage = page
        settings = true
    }

    fun openWithMode(id: String, explicitMode: LaunchMode?) {
        closeAll()
        if (id == InstalledApps.SETTINGS_ID) {
            openSettingsWindow("main")
            return
        }
        val mode = explicitMode ?: if (vm.flag("launch_freeform")) LaunchMode.FREEFORM else LaunchMode.FULLSCREEN
        cascadeCount += 1
        FreeformLauncher.launchApp(
            context = ctx,
            packageName = id,
            mode = mode,
            targetDisplayId = vm.int("target_display"),
            cascadeIndex = cascadeCount
        )
    }

    fun open(id: String) = openWithMode(id, null)

    BackHandler(drawer || qp || settings) {
        if (settings) settings = false else closeAll()
    }
    LaunchedEffect(ghost?.released) { if (ghost?.released == true) drawer = false }

    Box(Modifier.fillMaxSize().pointerInput(autoHideTaskbar) { detectTapGestures { closeAll() } }) {
        DesktopWallpaper(
            wallpaperPath = vm.str("desk_wp_uri"),
            wallpaperType = vm.str("desk_wp_type"),
            preset = vm.int("wallpaper_preset")
        )
        val showBar = vm.dexOn && (!autoHideTaskbar || taskbarRevealed || drawer || qp)
        val bottomBar = if (showBar) 42.dp else 0.dp

        DesktopGrid(
            vm = vm,
            ghost = ghost,
            onGhostDone = { ghost = null },
            onOpen = ::open,
            onOpenWithMode = { pkg, mode -> openWithMode(pkg, mode) },
            onOpenWallpaper = { openSettingsWindow("wallpaper") },
            onOpenSettings = { openSettingsWindow("main") },
            onRequestAddPhoneWidget = ::requestAddPhoneWidget,
            modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 28.dp, bottom = bottomBar + 8.dp)
        )

        // Vùng vuốt xuống từ cạnh trên để mở Quick Panel (hoạt động cả trong DeX và Tablet)
        val pullTriggerPx = with(density) { 18.dp.toPx() }
        var pullDownY by remember { mutableFloatStateOf(0f) }
        var triggeredInGesture by remember { mutableStateOf(false) }
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(44.dp)
                .zIndex(25f)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            pullDownY = 0f
                            triggeredInGesture = false
                        },
                        onVerticalDrag = { _, dy ->
                            pullDownY += dy
                            if (!triggeredInGesture && pullDownY > pullTriggerPx) {
                                triggeredInGesture = true
                                qpFromTop = true
                                qp = true
                                drawer = false
                            }
                        },
                        onDragEnd = {
                            pullDownY = 0f
                            triggeredInGesture = false
                        },
                        onDragCancel = {
                            pullDownY = 0f
                            triggeredInGesture = false
                        }
                    )
                }
        )

        if (vm.dexOn) {
            if (showBar) {
                Taskbar(
                    vm = vm,
                    onDrawer = { drawer = !drawer; qp = false },
                    onTray = {
                        qpFromTop = false
                        qp = !qp
                        drawer = false
                    },
                    onBack = { closeAll(); settings = false },
                    onHome = { closeAll(); settings = false },
                    onOpen = ::open,
                    onOpenWithMode = { pkg, mode -> openWithMode(pkg, mode) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            } else {
                // Nút nhỏ ở đáy màn hình khi bật Auto-hide taskbar
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp)
                        .clip(CircleShape)
                        .background(Color(0x8817184A))
                        .clickable { taskbarRevealed = true }
                        .padding(horizontal = 24.dp, vertical = 4.dp)
                ) {
                    Text("Thanh tác vụ", color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp)
                }
            }
        } else {
            TabletStatusBar(
                onClick = {
                    qpFromTop = true
                    qp = !qp
                    drawer = false
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(26f)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                pullDownY = 0f
                                triggeredInGesture = false
                            },
                            onVerticalDrag = { _, dy ->
                                pullDownY += dy
                                if (!triggeredInGesture && pullDownY > pullTriggerPx) {
                                    triggeredInGesture = true
                                    qpFromTop = true
                                    qp = true
                                    drawer = false
                                }
                            },
                            onDragEnd = {
                                pullDownY = 0f
                                triggeredInGesture = false
                            },
                            onDragCancel = {
                                pullDownY = 0f
                                triggeredInGesture = false
                            }
                        )
                    }
            )
        }

        if (drawer) {
            AppDrawer(
                vm = vm,
                dimmed = ghost != null,
                onOpen = ::open,
                onGhost = { ghost = it },
                onOpenWithMode = { pkg, mode -> openWithMode(pkg, mode) },
                onCloseDrawer = { drawer = false },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomBar + 13.dp)
                    .width(567.dp)
                    .height(507.dp)
            )
        }

        if (qp) {
            val anchoredTop = qpFromTop || !vm.dexOn
            QuickPanel(
                vm = vm,
                onClose = { qp = false },
                onOpenSettings = { openSettingsWindow("main") },
                anchoredTop = anchoredTop,
                modifier = Modifier
                    .align(if (anchoredTop) Alignment.TopEnd else Alignment.BottomEnd)
                    .zIndex(32f)
                    .padding(end = 15.dp, bottom = bottomBar + 8.dp, top = if (anchoredTop) 36.dp else 12.dp)
            )
        }

        if (settings) {
            SettingsWindow(
                vm = vm,
                onClose = { settings = false },
                initialPage = settingsPage,
                modifier = Modifier
                    .align(Alignment.Center)
                    .zIndex(34f)
                    .heightIn(max = 688.dp)
                    .padding(vertical = 42.dp)
            )
        }

        // Icon đang được kéo ra từ App drawer
        ghost?.takeIf { !it.released }?.let { g ->
            Box(
                Modifier
                    .zIndex(100f)
                    .offset {
                        IntOffset(
                            (g.pos.x - 43.dp.toPx()).roundToInt(),
                            (g.pos.y - 40.dp.toPx()).roundToInt()
                        )
                    }
                    .width(86.dp)
            ) {
                AppIconCell(g.app, Modifier.fillMaxWidth())
            }
        }
    }
}
