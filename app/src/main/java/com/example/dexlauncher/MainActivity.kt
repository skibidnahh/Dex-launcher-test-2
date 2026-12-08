package com.example.dexlauncher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.dexlauncher.data.model.AppInfo
import com.example.dexlauncher.data.repository.LauncherSettings
import com.example.dexlauncher.service.StandbyStateManager
import com.example.dexlauncher.ui.desktop.DesktopScreen
import com.example.dexlauncher.ui.drawer.AppDrawerOverlay
import com.example.dexlauncher.ui.quickpanel.QuickPanelOverlay
import com.example.dexlauncher.ui.settings.SettingsPage
import com.example.dexlauncher.ui.settings.SettingsScreen
import com.example.dexlauncher.ui.standby.StandbyScreen
import com.example.dexlauncher.ui.taskbar.TaskbarView
import com.example.dexlauncher.ui.theme.DeXLauncherTheme
import com.example.dexlauncher.ui.wallpaper.WallpaperBackground
import com.example.dexlauncher.util.DesktopLaunchMode
import com.example.dexlauncher.util.DesktopWindowHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private var externalActionTrigger by mutableStateOf<Pair<String, Long>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        updateFullscreenMode()
        handleIncomingIntent(intent)
        DeXApplication.instance.setLauncherForeground(true)
        DeXApplication.instance.syncTaskbarOverlayService()

        setContent {
            DeXLauncherTheme {
                DeXLauncherApp(
                    externalActionTrigger = externalActionTrigger,
                    onConsumeExternalAction = { externalActionTrigger = null },
                    onLaunchApp = { packageName, mode, displayId, cascadeIdx ->
                        launchApp(packageName, mode, displayId, cascadeIdx)
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val now = System.currentTimeMillis()
        when {
            intent.getBooleanExtra("GO_HOME", false) -> {
                intent.removeExtra("GO_HOME")
                externalActionTrigger = "GO_HOME" to now
            }
            intent.getBooleanExtra("OPEN_RECENTS", false) -> {
                intent.removeExtra("OPEN_RECENTS")
                externalActionTrigger = "OPEN_RECENTS" to now
            }
            intent.getBooleanExtra("OPEN_DRAWER", false) -> {
                intent.removeExtra("OPEN_DRAWER")
                externalActionTrigger = "OPEN_DRAWER" to now
            }
            intent.getBooleanExtra("OPEN_QUICK_PANEL", false) -> {
                intent.removeExtra("OPEN_QUICK_PANEL")
                externalActionTrigger = "OPEN_QUICK_PANEL" to now
            }
            intent.getBooleanExtra("OPEN_SETTINGS", false) -> {
                intent.removeExtra("OPEN_SETTINGS")
                externalActionTrigger = "OPEN_SETTINGS" to now
            }
            intent.getBooleanExtra("OPEN_PERMISSIONS", false) -> {
                intent.removeExtra("OPEN_PERMISSIONS")
                externalActionTrigger = "OPEN_PERMISSIONS" to now
            }
            intent.getBooleanExtra("OPEN_STANDBY", false) -> {
                intent.removeExtra("OPEN_STANDBY")
                externalActionTrigger = "OPEN_STANDBY" to now
            }
        }
    }

    override fun onResume() {
        super.onResume()
        DeXApplication.instance.setLauncherForeground(true)
        DeXApplication.instance.syncTaskbarOverlayService()
        updateFullscreenMode()
    }

    override fun onPause() {
        super.onPause()
        DeXApplication.instance.setLauncherForeground(false)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            updateFullscreenMode()
        }
    }

    private fun updateFullscreenMode() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    fun launchApp(
        packageName: String,
        mode: DesktopLaunchMode = DesktopLaunchMode.FREEFORM,
        targetDisplayId: Int = android.view.Display.DEFAULT_DISPLAY,
        cascadeIndex: Int = 0
    ) {
        DesktopWindowHelper.launchApp(
            context = this,
            packageName = packageName,
            mode = mode,
            targetDisplayId = targetDisplayId,
            shizukuManager = DeXApplication.instance.shizukuManager,
            cascadeIndex = cascadeIndex
        )
    }
}

@Composable
fun DeXLauncherApp(
    externalActionTrigger: Pair<String, Long>? = null,
    onConsumeExternalAction: () -> Unit = {},
    onLaunchApp: (String, DesktopLaunchMode, Int, Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appCtx = DeXApplication.instance
    val appRepository = appCtx.appRepository
    val settingsRepository = appCtx.settingsRepository
    val shizukuManager = appCtx.shizukuManager

    val settingsFlow by settingsRepository.settingsFlow.collectAsState(
        initial = LauncherSettings(
            desktopWallpaperUri = "",
            desktopWallpaperType = "preset",
            standbyWallpaperUri = "",
            standbyWallpaperType = "preset",
            wallpaperDim = 0.2f,
            wallpaperBlur = 0f,
            clockFont = "Default",
            clockFontPath = "",
            clockColor = android.graphics.Color.WHITE,
            clockScale = 1.0f,
            clockOffsetX = 0.5f,
            clockOffsetY = 0.4f,
            clockOpacity = 1.0f,
            clockBlur = 0f,
            clockWeight = 400,
            clockLetterSpacing = 0f,
            clockShadow = true,
            clockIs24H = true,
            clockShowDate = true,
            clockShowSwipeUp = true,
            clockAlignment = "center",
            iconSize = 64,
            iconLabelSize = 12,
            iconCornerRadius = 16,
            showLabels = true,
            showShadow = true,
            desktopLayoutMode = "grid",
            fullscreenEnabled = true,
            taskbarAutoHide = false,
            animationSpeed = 1.0f,
            hiddenApps = emptySet(),
            launchInFreeform = true,
            targetDisplayId = 0
        )
    )

    var isAppDrawerOpen by remember { mutableStateOf(false) }
    var isQuickPanelOpen by remember { mutableStateOf(false) }
    var isSettingsOpen by remember { mutableStateOf(false) }
    var isAppSwitcherOpen by remember { mutableStateOf(false) }
    var settingsInitialPage by remember { mutableStateOf<SettingsPage>(SettingsPage.Main) }
    var launchCascadeCount by remember { mutableIntStateOf(0) }
    val isInStandby by StandbyStateManager.isStandbyActive.collectAsState()

    val launchWithDefaultMode: (String) -> Unit = { pkg ->
        val mode = if (settingsFlow.launchInFreeform) DesktopLaunchMode.FREEFORM else DesktopLaunchMode.FULLSCREEN
        launchCascadeCount += 1
        onLaunchApp(pkg, mode, settingsFlow.targetDisplayId, launchCascadeCount)
    }

    val launchWithExplicitMode: (String, DesktopLaunchMode) -> Unit = { pkg, mode ->
        launchCascadeCount += 1
        onLaunchApp(pkg, mode, settingsFlow.targetDisplayId, launchCascadeCount)
    }

    LaunchedEffect(externalActionTrigger) {
        when (externalActionTrigger?.first) {
            "GO_HOME" -> {
                StandbyStateManager.isInStandby = false
                isAppDrawerOpen = false
                isQuickPanelOpen = false
                isSettingsOpen = false
                isAppSwitcherOpen = false
                onConsumeExternalAction()
            }
            "OPEN_RECENTS" -> {
                StandbyStateManager.isInStandby = false
                isAppSwitcherOpen = true
                isAppDrawerOpen = false
                isQuickPanelOpen = false
                isSettingsOpen = false
                onConsumeExternalAction()
            }
            "OPEN_DRAWER" -> {
                StandbyStateManager.isInStandby = false
                isAppDrawerOpen = true
                isQuickPanelOpen = false
                isAppSwitcherOpen = false
                onConsumeExternalAction()
            }
            "OPEN_QUICK_PANEL" -> {
                StandbyStateManager.isInStandby = false
                isQuickPanelOpen = true
                isAppDrawerOpen = false
                isAppSwitcherOpen = false
                onConsumeExternalAction()
            }
            "OPEN_SETTINGS" -> {
                StandbyStateManager.isInStandby = false
                settingsInitialPage = SettingsPage.Main
                isSettingsOpen = true
                isAppDrawerOpen = false
                isQuickPanelOpen = false
                isAppSwitcherOpen = false
                onConsumeExternalAction()
            }
            "OPEN_PERMISSIONS" -> {
                StandbyStateManager.isInStandby = false
                settingsInitialPage = SettingsPage.Permissions
                isSettingsOpen = true
                isAppDrawerOpen = false
                isQuickPanelOpen = false
                isAppSwitcherOpen = false
                onConsumeExternalAction()
            }
            "OPEN_STANDBY" -> {
                isAppDrawerOpen = false
                isQuickPanelOpen = false
                isSettingsOpen = false
                isAppSwitcherOpen = false
                StandbyStateManager.isInStandby = true
                onConsumeExternalAction()
            }
        }
    }

    LaunchedEffect(Unit) {
        appRepository.refreshApps()
    }

    LaunchedEffect(isInStandby, isSettingsOpen) {
        if (!isInStandby && !isSettingsOpen) {
            while (true) {
                withContext(Dispatchers.Default) {
                    appRepository.syncRunningTasksWithUsageStats()
                    if (shizukuManager.isConnected()) {
                        appRepository.syncRunningTasksWithShizuku(shizukuManager)
                    }
                }
                delay(2500L)
            }
        }
    }

    BackHandler(enabled = isSettingsOpen || isAppSwitcherOpen || isAppDrawerOpen || isQuickPanelOpen || isInStandby) {
        if (isSettingsOpen) isSettingsOpen = false
        else if (isAppSwitcherOpen) isAppSwitcherOpen = false
        else if (isAppDrawerOpen) isAppDrawerOpen = false
        else if (isQuickPanelOpen) isQuickPanelOpen = false
        else if (isInStandby) StandbyStateManager.isInStandby = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when {
                    // Alt + Tab -> Mở trình chuyển đổi ứng dụng nhanh
                    keyEvent.isAltPressed && keyEvent.key == Key.Tab -> {
                        if (!isInStandby) {
                            isAppSwitcherOpen = !isAppSwitcherOpen
                            isAppDrawerOpen = false
                            isQuickPanelOpen = false
                        }
                        true
                    }
                    // Win/Meta + D -> Hiện Màn hình chính (đóng các lớp phủ)
                    keyEvent.isMetaPressed && keyEvent.key == Key.D -> {
                        isAppDrawerOpen = false
                        isQuickPanelOpen = false
                        isSettingsOpen = false
                        isAppSwitcherOpen = false
                        StandbyStateManager.isInStandby = false
                        true
                    }
                    // Win/Meta + L -> Khóa vào Màn hình chờ
                    keyEvent.isMetaPressed && keyEvent.key == Key.L -> {
                        isAppDrawerOpen = false
                        isQuickPanelOpen = false
                        isSettingsOpen = false
                        isAppSwitcherOpen = false
                        StandbyStateManager.isInStandby = true
                        true
                    }
                    // Ctrl + Space -> Bật/tắt Ngăn ứng dụng (Start Menu)
                    keyEvent.isCtrlPressed && keyEvent.key == Key.Spacebar -> {
                        if (!isInStandby) {
                            isAppDrawerOpen = !isAppDrawerOpen
                        }
                        true
                    }
                    // Escape -> Đóng lớp phủ trên cùng
                    keyEvent.key == Key.Escape -> {
                        when {
                            isSettingsOpen -> { isSettingsOpen = false; true }
                            isAppSwitcherOpen -> { isAppSwitcherOpen = false; true }
                            isAppDrawerOpen -> { isAppDrawerOpen = false; true }
                            isQuickPanelOpen -> { isQuickPanelOpen = false; true }
                            else -> false
                        }
                    }
                    else -> false
                }
            }
    ) {
        if (isInStandby) {
            StandbyScreen(
                settings = settingsFlow,
                settingsRepository = settingsRepository,
                onOpenSettings = {
                    settingsInitialPage = SettingsPage.Standby
                    isSettingsOpen = true
                }
            )
        } else {
            WallpaperBackground(
                wallpaperUri = settingsFlow.desktopWallpaperUri,
                wallpaperType = settingsFlow.desktopWallpaperType,
                dim = settingsFlow.wallpaperDim,
                blur = settingsFlow.wallpaperBlur
            )

            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f)) {
                    DesktopScreen(
                        appRepository = appRepository,
                        iconSize = settingsFlow.iconSize,
                        iconLabelSize = settingsFlow.iconLabelSize,
                        iconCornerRadius = settingsFlow.iconCornerRadius,
                        showLabels = settingsFlow.showLabels,
                        showShadow = settingsFlow.showShadow,
                        layoutMode = settingsFlow.desktopLayoutMode,
                        onLaunchApp = launchWithDefaultMode,
                        onLaunchAppWithMode = launchWithExplicitMode
                    )
                }

                TaskbarView(
                    appRepository = appRepository,
                    onToggleAppDrawer = { isAppDrawerOpen = !isAppDrawerOpen },
                    onToggleQuickPanel = { isQuickPanelOpen = !isQuickPanelOpen },
                    onOpenSettings = {
                        settingsInitialPage = SettingsPage.Main
                        isSettingsOpen = true
                    },
                    onToggleStandby = { StandbyStateManager.isInStandby = true },
                    onLaunchApp = launchWithDefaultMode,
                    onGoHome = {
                        isAppDrawerOpen = false
                        isQuickPanelOpen = false
                        isSettingsOpen = false
                        isAppSwitcherOpen = false
                        StandbyStateManager.isInStandby = false
                        try {
                            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                                addCategory(Intent.CATEGORY_HOME)
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            context.startActivity(homeIntent)
                        } catch (_: Exception) {}
                    },
                    onBack = {
                        if (isSettingsOpen) isSettingsOpen = false
                        else if (isAppSwitcherOpen) isAppSwitcherOpen = false
                        else if (isAppDrawerOpen) isAppDrawerOpen = false
                        else if (isQuickPanelOpen) isQuickPanelOpen = false
                    },
                    onRecents = {
                        isAppSwitcherOpen = !isAppSwitcherOpen
                        isAppDrawerOpen = false
                    },
                    isFreeformLaunchMode = settingsFlow.launchInFreeform,
                    onToggleFreeformLaunchMode = {
                        scope.launch {
                            settingsRepository.updateLaunchInFreeform(!settingsFlow.launchInFreeform)
                        }
                    },
                    onLaunchAppWithMode = launchWithExplicitMode,
                    shizukuManager = shizukuManager
                )
            }

            AppDrawerOverlay(
                visible = isAppDrawerOpen,
                appRepository = appRepository,
                onDismiss = { isAppDrawerOpen = false },
                onStartDragIcon = { _, _ -> },
                onLaunchApp = launchWithDefaultMode,
                isFreeformLaunchMode = settingsFlow.launchInFreeform,
                onOpenSettings = {
                    settingsInitialPage = SettingsPage.Main
                    isSettingsOpen = true
                },
                onToggleStandby = { StandbyStateManager.isInStandby = true },
                onLaunchAppWithMode = launchWithExplicitMode,
                iconSize = settingsFlow.iconSize,
                iconLabelSize = settingsFlow.iconLabelSize
            )

            if (isQuickPanelOpen) {
                QuickPanelOverlay(
                    onDismiss = { isQuickPanelOpen = false },
                    onOpenSettings = {
                        isQuickPanelOpen = false
                        settingsInitialPage = SettingsPage.Main
                        isSettingsOpen = true
                    },
                    onOpenPermissions = {
                        isQuickPanelOpen = false
                        settingsInitialPage = SettingsPage.Permissions
                        isSettingsOpen = true
                    },
                    isFreeformLaunchMode = settingsFlow.launchInFreeform,
                    onToggleFreeformLaunchMode = {
                        scope.launch {
                            settingsRepository.updateLaunchInFreeform(!settingsFlow.launchInFreeform)
                        }
                    },
                    targetDisplayId = settingsFlow.targetDisplayId,
                    onSelectDisplay = { displayId ->
                        scope.launch {
                            settingsRepository.updateTargetDisplayId(displayId)
                        }
                    },
                    shizukuManager = shizukuManager
                )
            }

            // Lớp phủ chuyển đổi ứng dụng nhanh (Alt + Tab / Nút Recents)
            AnimatedVisibility(
                visible = isAppSwitcherOpen,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.zIndex(70f)
            ) {
                AltTabAppSwitcherOverlay(
                    appRepository = appRepository,
                    onSelectApp = { pkg ->
                        isAppSwitcherOpen = false
                        launchWithDefaultMode(pkg)
                    },
                    onDismiss = { isAppSwitcherOpen = false }
                )
            }
        }

        if (isSettingsOpen) {
            SettingsScreen(
                settingsRepository = settingsRepository,
                settings = settingsFlow,
                initialPage = settingsInitialPage,
                onDismiss = { isSettingsOpen = false }
            )
        }
    }
}

@Composable
fun AltTabAppSwitcherOverlay(
    appRepository: com.example.dexlauncher.data.repository.AppRepository,
    onSelectApp: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val installedApps by appRepository.installedApps.collectAsState()
    val runningPackages by appRepository.runningPackages.collectAsState()
    val pinnedTaskbarApps by appRepository.pinnedTaskbarApps.collectAsState()

    val switcherApps: List<AppInfo> = remember(installedApps, runningPackages, pinnedTaskbarApps) {
        val running = installedApps.filter { runningPackages.contains(it.packageName) }
        if (running.isNotEmpty()) running else pinnedTaskbarApps
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth(0.86f)
                .clickable(enabled = true, onClick = {}),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xF21A2030),
            border = BorderStroke(1.dp, Color(0x44FFFFFF)),
            tonalElevation = 16.dp
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (runningPackages.isNotEmpty()) "Ứng dụng đang mở (Alt + Tab)" else "Ứng dụng truy cập nhanh",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Đóng", tint = Color.LightGray)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (switcherApps.isEmpty()) {
                    Text(
                        text = "Chưa có ứng dụng nào đang mở gần đây.",
                        color = Color.Gray,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(switcherApps, key = { it.packageName }) { app ->
                            val iconBitmap = remember(app.packageName) {
                                appRepository.getAppIconBitmap(app.packageName)
                            }
                            Surface(
                                modifier = Modifier
                                    .width(108.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelectApp(app.packageName) },
                                color = Color(0xFF252D40),
                                border = BorderStroke(1.dp, Color(0x3300E5FF)),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (iconBitmap != null) {
                                        Image(bitmap = iconBitmap, contentDescription = app.label, modifier = Modifier.size(48.dp))
                                    } else {
                                        Box(modifier = Modifier.size(48.dp).background(Color.Gray, RoundedCornerShape(10.dp)))
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = app.label,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
