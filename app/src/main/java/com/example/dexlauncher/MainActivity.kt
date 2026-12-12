package com.example.dexlauncher

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.dexlauncher.ui.*
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_OPEN_SETTINGS = "extra_open_settings"
    }

    private lateinit var vm: DexViewModel
    private var openSettingsSignal by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        vm = DexApp.vm(this)
        ShizukuBridge.refreshStatus(this)
        OverlayTaskbarService.syncServiceState(this, vm)

        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        handleLaunchIntent(intent)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                DexRoot(
                    vm = vm,
                    openSettingsSignal = openSettingsSignal,
                    onSystemBarsRehide = ::hideSystemBars
                )
            }
        }

        hideSystemBars()
        window.decorView.post { hideSystemBars() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_SETTINGS, false) == true) {
            intent.removeExtra(EXTRA_OPEN_SETTINGS)
            vm.pendingLockOnResume = false
            vm.screen = Screen.DESKTOP
            openSettingsSignal++
            vm.overlayEventSignal++
        }
    }

    private fun hideSystemBars() {
        runCatching {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            WindowInsetsControllerCompat(window, window.decorView).apply {
                hide(WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onStart() {
        super.onStart()
        runCatching { vm.appWidgetHost.startListening() }
    }

    override fun onResume() {
        super.onResume()
        vm.isLauncherForeground = true
        vm.isScreenActive = true
        ShizukuBridge.refreshStatus(this)
        OverlayTaskbarService.syncServiceState(this, vm)
        if (vm.pendingLockOnResume) {
            vm.pendingLockOnResume = false
            vm.screen = Screen.LOCK
        }
        vm.overlayEventSignal++
        hideSystemBars()
        window.decorView.post { hideSystemBars() }
    }

    override fun onPause() {
        super.onPause()
        vm.isLauncherForeground = false
        vm.flushSave()
        vm.overlayEventSignal++
    }

    override fun onStop() {
        super.onStop()
        runCatching { vm.appWidgetHost.stopListening() }
    }

    @Deprecated("Required by AppWidgetHost.startAppWidgetConfigureActivityForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        hideSystemBars()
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
fun DexRoot(
    vm: DexViewModel,
    openSettingsSignal: Int = 0,
    onSystemBarsRehide: () -> Unit = {}
) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when (vm.screen) {
            Screen.LOCK -> LockScreen(vm)
            Screen.EDIT -> LockEdit(vm, onSystemBarsRehide = onSystemBarsRehide)
            Screen.DESKTOP -> DesktopScreen(
                vm = vm,
                openSettingsSignal = openSettingsSignal,
                onSystemBarsRehide = onSystemBarsRehide
            )
        }
    }
}

@Composable
fun DesktopScreen(
    vm: DexViewModel,
    openSettingsSignal: Int = 0,
    onSystemBarsRehide: () -> Unit = {}
) {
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
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var pendingCustomIconPkg by remember { mutableStateOf<String?>(null) }
    var iconPickerApp by remember { mutableStateOf<AppInfo?>(null) }

    LaunchedEffect(openSettingsSignal) {
        if (openSettingsSignal > 0) {
            drawer = false
            qp = false
            settingsPage = "main"
            settings = true
            onSystemBarsRehide()
        }
    }

    val customIconPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        onSystemBarsRehide()
        val pkg = pendingCustomIconPkg
        pendingCustomIconPkg = null
        if (uri != null && !pkg.isNullOrBlank()) {
            val ok = vm.setCustomIconFromUri(pkg, uri)
            Toast.makeText(
                ctx,
                if (ok) "Đã đổi biểu tượng ứng dụng" else "Không đọc được ảnh đã chọn",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun requestCustomIcon(app: AppInfo) {
        if (app.pkg == InstalledApps.SETTINGS_ID) return
        iconPickerApp = app
    }

    // Hẹn giờ tự khoá màn hình khi không thao tác theo cài đặt `to`
    LaunchedEffect(vm.str("to"), vm.screen, vm.isLauncherForeground) {
        val timeoutMs = when (vm.str("to")) {
            "1 minute" -> 60_000L
            "5 minutes" -> 300_000L
            "10 minutes" -> 600_000L
            "30 minutes" -> 1_800_000L
            else -> 0L
        }
        if (timeoutMs <= 0L) return@LaunchedEffect
        lastInteractionMs = System.currentTimeMillis()
        while (vm.screen == Screen.DESKTOP && vm.isLauncherForeground) {
            delay(5_000L)
            if (System.currentTimeMillis() - lastInteractionMs >= timeoutMs) {
                drawer = false
                qp = false
                settings = false
                vm.screen = Screen.LOCK
                break
            }
        }
    }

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
        onSystemBarsRehide()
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
        onSystemBarsRehide()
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

    BackHandler(drawer || qp || settings || iconPickerApp != null) {
        when {
            iconPickerApp != null -> {
                iconPickerApp = null
                onSystemBarsRehide()
            }
            settings -> {
                settings = false
                onSystemBarsRehide()
            }
            else -> closeAll()
        }
    }
    LaunchedEffect(ghost?.released) { if (ghost?.released == true) drawer = false }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    lastInteractionMs = System.currentTimeMillis()
                }
            }
            .pointerInput(autoHideTaskbar) { detectTapGestures { closeAll() } }
    ) {
        DesktopWallpaper(
            wallpaperPath = vm.str("desk_wp_uri"),
            wallpaperType = vm.str("desk_wp_type"),
            preset = vm.int("wallpaper_preset"),
            isActive = vm.isScreenActive && vm.isLauncherForeground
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
            onRequestCustomIcon = ::requestCustomIcon,
            onSystemBarsRehide = onSystemBarsRehide,
            modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = bottomBar + 8.dp)
        )

        // Vùng vuốt xuống từ cạnh trên để mở Quick Panel (hoạt động cả khi ẩn status bar ở DeX & Tablet)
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
                    onDrawer = { drawer = !drawer; qp = false; onSystemBarsRehide() },
                    onTray = {
                        qpFromTop = false
                        qp = !qp
                        drawer = false
                        onSystemBarsRehide()
                    },
                    onBack = {
                        if (iconPickerApp != null) {
                            iconPickerApp = null
                            onSystemBarsRehide()
                        } else if (settings) {
                            settings = false
                            onSystemBarsRehide()
                        } else if (drawer || qp) {
                            closeAll()
                        } else {
                            DexAccessibilityService.performBack(ctx)
                        }
                    },
                    onHome = { closeAll(); settings = false; iconPickerApp = null },
                    onRecents = { DexAccessibilityService.performRecents(ctx) },
                    onOpen = ::open,
                    onOpenWithMode = { pkg, mode -> openWithMode(pkg, mode) },
                    onRequestCustomIcon = ::requestCustomIcon,
                    onSystemBarsRehide = onSystemBarsRehide,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            } else {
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
        }

        if (drawer) {
            AppDrawer(
                vm = vm,
                dimmed = ghost != null,
                onOpen = ::open,
                onGhost = { ghost = it },
                onOpenWithMode = { pkg, mode -> openWithMode(pkg, mode) },
                onCloseDrawer = { drawer = false; onSystemBarsRehide() },
                onRequestCustomIcon = ::requestCustomIcon,
                onSystemBarsRehide = onSystemBarsRehide,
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
                onClose = { qp = false; onSystemBarsRehide() },
                onOpenSettings = { openSettingsWindow("main") },
                anchoredTop = anchoredTop,
                onSystemBarsRehide = onSystemBarsRehide,
                modifier = Modifier
                    .align(if (anchoredTop) Alignment.TopEnd else Alignment.BottomEnd)
                    .zIndex(32f)
                    .padding(end = 15.dp, bottom = bottomBar + 8.dp, top = if (anchoredTop) 36.dp else 12.dp)
            )
        }

        if (settings) {
            SettingsWindow(
                vm = vm,
                onClose = { settings = false; onSystemBarsRehide() },
                initialPage = settingsPage,
                onRequestCustomIcon = ::requestCustomIcon,
                onSystemBarsRehide = onSystemBarsRehide,
                modifier = Modifier
                    .align(Alignment.Center)
                    .zIndex(34f)
                    .heightIn(max = 688.dp)
                    .padding(vertical = 42.dp)
            )
        }

        iconPickerApp?.let { target ->
            CustomIconPickerDialog(
                vm = vm,
                targetApp = target,
                onPickGalleryImage = {
                    pendingCustomIconPkg = target.pkg
                    runCatching {
                        customIconPicker.launch(arrayOf("image/*"))
                    }.onFailure {
                        pendingCustomIconPkg = null
                        Toast.makeText(ctx, "Không mở được trình chọn ảnh", Toast.LENGTH_SHORT).show()
                    }
                },
                onDismiss = {
                    iconPickerApp = null
                    onSystemBarsRehide()
                }
            )
        }

        // Icon đang được kéo ra từ App drawer
        ghost?.takeIf { !it.released }?.let { g ->
            Box(
                Modifier
                    .zIndex(100f)
                    .offset {
                        androidx.compose.ui.unit.IntOffset(
                            (g.pos.x - 43.dp.toPx()).toInt(),
                            (g.pos.y - 40.dp.toPx()).toInt()
                        )
                    }
                    .width(86.dp)
            ) {
                AppIconCell(
                    app = g.app,
                    modifier = Modifier.fillMaxWidth(),
                    customIconPath = vm.customIcons[g.app.pkg],
                    packIcon = vm.packIcons[g.app.pkg]
                )
            }
        }
    }
}
