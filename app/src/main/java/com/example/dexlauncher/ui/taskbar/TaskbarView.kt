package com.example.dexlauncher.ui.taskbar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.Network
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dexlauncher.data.model.AppInfo
import com.example.dexlauncher.data.repository.AppRepository
import com.example.dexlauncher.shizuku.ShizukuManager
import com.example.dexlauncher.util.DesktopLaunchMode
import com.example.dexlauncher.util.DesktopWindowHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TaskbarView(
    appRepository: AppRepository,
    onToggleAppDrawer: () -> Unit,
    onToggleQuickPanel: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleStandby: () -> Unit,
    onLaunchApp: (String) -> Unit = {},
    onGoHome: () -> Unit = {},
    onBack: () -> Unit = {},
    onRecents: () -> Unit = {},
    isFreeformLaunchMode: Boolean = true,
    onToggleFreeformLaunchMode: () -> Unit = {},
    onLaunchAppWithMode: ((String, DesktopLaunchMode) -> Unit)? = null,
    shizukuManager: ShizukuManager? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pinnedTaskbarApps by appRepository.pinnedTaskbarApps.collectAsState()
    val installedApps by appRepository.installedApps.collectAsState()
    val runningPackages by appRepository.runningPackages.collectAsState()
    val focusedPackage by appRepository.focusedPackage.collectAsState()

    val runningUnpinnedApps = remember(runningPackages, pinnedTaskbarApps, installedApps) {
        installedApps.filter { app ->
            runningPackages.contains(app.packageName) &&
                pinnedTaskbarApps.none { it.packageName == app.packageName }
        }
    }

    var telemetry by remember { mutableStateOf(DesktopWindowHelper.readSystemTelemetry(context)) }
    var contextMenuApp by remember { mutableStateOf<AppInfo?>(null) }

    // Lắng nghe thay đổi Pin, Mạng, Màn hình ngoài theo thời gian thực
    DisposableEffect(context) {
        val batteryReceiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                telemetry = DesktopWindowHelper.readSystemTelemetry(context)
            }
        }
        try {
            context.registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Exception) {}

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                telemetry = DesktopWindowHelper.readSystemTelemetry(context)
            }
            override fun onLost(network: Network) {
                telemetry = DesktopWindowHelper.readSystemTelemetry(context)
            }
        }
        try {
            cm?.registerDefaultNetworkCallback(networkCallback)
        } catch (_: Exception) {}

        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val displayListener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {
                telemetry = DesktopWindowHelper.readSystemTelemetry(context)
            }
            override fun onDisplayRemoved(displayId: Int) {
                telemetry = DesktopWindowHelper.readSystemTelemetry(context)
            }
            override fun onDisplayChanged(displayId: Int) {
                telemetry = DesktopWindowHelper.readSystemTelemetry(context)
            }
        }
        try {
            dm?.registerDisplayListener(displayListener, null)
        } catch (_: Exception) {}

        onDispose {
            try { context.unregisterReceiver(batteryReceiver) } catch (_: Exception) {}
            try { cm?.unregisterNetworkCallback(networkCallback) } catch (_: Exception) {}
            try { dm?.unregisterDisplayListener(displayListener) } catch (_: Exception) {}
        }
    }

    var currentTime by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = System.currentTimeMillis()
            telemetry = DesktopWindowHelper.readSystemTelemetry(context)
            delayToNextMinute()
        }
    }

    val timeStr = remember(currentTime) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(currentTime))
    }
    val dateStr = remember(currentTime) {
        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(currentTime))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        color = Color(0xE6141926),
        tonalElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Nút Start / App Drawer
            IconButton(
                onClick = onToggleAppDrawer,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(Icons.Default.Apps, contentDescription = "Ngăn ứng dụng", tint = Color(0xFF00E5FF))
            }

            Spacer(modifier = Modifier.width(2.dp))

            // 3 phím điều hướng DeX
            IconButton(
                onClick = onRecents,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Default.Menu, contentDescription = "Ứng dụng gần đây", tint = Color.LightGray)
            }
            IconButton(
                onClick = onGoHome,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Default.Home, contentDescription = "Trang chủ", tint = Color.LightGray)
            }
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại", tint = Color.LightGray)
            }

            VerticalDivider(
                modifier = Modifier
                    .height(24.dp)
                    .padding(horizontal = 6.dp),
                color = Color.White.copy(alpha = 0.2f)
            )

            // Danh sách ứng dụng ghim & đang chạy
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(pinnedTaskbarApps, key = { it.packageName }) { app ->
                    val isRunning = runningPackages.contains(app.packageName)
                    val isFocused = focusedPackage == app.packageName
                    TaskbarAppItemWithMenu(
                        app = app,
                        appRepository = appRepository,
                        isRunning = isRunning,
                        isFocused = isFocused,
                        isPinned = true,
                        isMenuOpen = contextMenuApp?.packageName == app.packageName,
                        shizukuConnected = shizukuManager?.isConnected() == true,
                        onClick = { onLaunchApp(app.packageName) },
                        onOpenMenu = { contextMenuApp = app },
                        onDismissMenu = { contextMenuApp = null },
                        onLaunchWithMode = { mode ->
                            contextMenuApp = null
                            if (onLaunchAppWithMode != null) {
                                onLaunchAppWithMode(app.packageName, mode)
                            } else {
                                DesktopWindowHelper.launchApp(context, app.packageName, mode, shizukuManager = shizukuManager)
                            }
                        },
                        onTogglePin = {
                            contextMenuApp = null
                            scope.launch { appRepository.unpinFromTaskbar(app.packageName) }
                        },
                        onForceStop = {
                            contextMenuApp = null
                            if (shizukuManager?.forceStopApp(app.packageName) == true) {
                                appRepository.markAppStopped(app.packageName)
                                Toast.makeText(context, "Đã dừng ${app.label}", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onAppInfo = {
                            contextMenuApp = null
                            DesktopWindowHelper.openAppInfo(context, app.packageName)
                        }
                    )
                }

                if (runningUnpinnedApps.isNotEmpty()) {
                    item {
                        VerticalDivider(
                            modifier = Modifier
                                .height(20.dp)
                                .padding(horizontal = 4.dp),
                            color = Color.White.copy(alpha = 0.25f)
                        )
                    }
                    items(runningUnpinnedApps, key = { "run_${it.packageName}" }) { app ->
                        val isFocused = focusedPackage == app.packageName
                        TaskbarAppItemWithMenu(
                            app = app,
                            appRepository = appRepository,
                            isRunning = true,
                            isFocused = isFocused,
                            isPinned = false,
                            isMenuOpen = contextMenuApp?.packageName == app.packageName,
                            shizukuConnected = shizukuManager?.isConnected() == true,
                            onClick = { onLaunchApp(app.packageName) },
                            onOpenMenu = { contextMenuApp = app },
                            onDismissMenu = { contextMenuApp = null },
                            onLaunchWithMode = { mode ->
                                contextMenuApp = null
                                if (onLaunchAppWithMode != null) {
                                    onLaunchAppWithMode(app.packageName, mode)
                                } else {
                                    DesktopWindowHelper.launchApp(context, app.packageName, mode, shizukuManager = shizukuManager)
                                }
                            },
                            onTogglePin = {
                                contextMenuApp = null
                                scope.launch { appRepository.pinToTaskbar(app.packageName) }
                            },
                            onForceStop = {
                                contextMenuApp = null
                                if (shizukuManager?.forceStopApp(app.packageName) == true) {
                                    appRepository.markAppStopped(app.packageName)
                                    Toast.makeText(context, "Đã dừng ${app.label}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onAppInfo = {
                                contextMenuApp = null
                                DesktopWindowHelper.openAppInfo(context, app.packageName)
                            }
                        )
                    }
                }
            }

            // Nút chuyển nhanh chế độ mở cửa sổ (Open Android DeX style)
            Surface(
                modifier = Modifier
                    .padding(end = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onToggleFreeformLaunchMode() },
                color = if (isFreeformLaunchMode) Color(0x3300E5FF) else Color(0x22FFFFFF),
                border = BorderStroke(
                    1.dp,
                    if (isFreeformLaunchMode) Color(0xFF00E5FF) else Color(0x44FFFFFF)
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        if (isFreeformLaunchMode) Icons.Default.PictureInPictureAlt else Icons.Default.Fullscreen,
                        contentDescription = "Chế độ mở ứng dụng",
                        tint = if (isFreeformLaunchMode) Color(0xFF00E5FF) else Color.LightGray,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isFreeformLaunchMode) "Cửa sổ" else "Toàn màn",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }

            // Khay hệ thống (System Tray thật theo thời gian thực)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onToggleQuickPanel() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (telemetry.externalDisplayCount > 0) {
                    Icon(
                        Icons.Default.DesktopWindows,
                        contentDescription = "Màn hình ngoài",
                        tint = Color(0xFF7BE28A),
                        modifier = Modifier.size(16.dp)
                    )
                }

                Icon(
                    if (telemetry.isWifiConnected) Icons.Default.Wifi else Icons.Default.WifiOff,
                    contentDescription = "Wi-Fi",
                    tint = if (telemetry.isWifiConnected) Color.White else Color.Gray,
                    modifier = Modifier.size(16.dp)
                )

                Icon(
                    if (telemetry.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                    contentDescription = "Âm lượng",
                    tint = if (telemetry.isMuted) Color(0xFFFF8A65) else Color.White,
                    modifier = Modifier.size(16.dp)
                )

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Icon(
                        when {
                            telemetry.isCharging -> Icons.Default.BatteryChargingFull
                            telemetry.batteryPct in 0..20 -> Icons.Default.BatteryAlert
                            else -> Icons.Default.BatteryFull
                        },
                        contentDescription = "Pin",
                        tint = when {
                            telemetry.isCharging -> Color(0xFF7BE28A)
                            telemetry.batteryPct in 0..20 -> Color(0xFFFF5252)
                            else -> Color.White
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    if (telemetry.batteryPct >= 0) {
                        Text(
                            text = "${telemetry.batteryPct}%",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(text = timeStr, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(text = dateStr, color = Color.LightGray, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(modifier = Modifier.width(2.dp))

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Default.Settings, contentDescription = "Cài đặt DeX", tint = Color.LightGray, modifier = Modifier.size(18.dp))
            }

            IconButton(
                onClick = onToggleStandby,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Default.Lock, contentDescription = "Khóa màn hình chờ", tint = Color.LightGray, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TaskbarAppItemWithMenu(
    app: AppInfo,
    appRepository: AppRepository,
    isRunning: Boolean,
    isFocused: Boolean,
    isPinned: Boolean,
    isMenuOpen: Boolean,
    shizukuConnected: Boolean,
    onClick: () -> Unit,
    onOpenMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onLaunchWithMode: (DesktopLaunchMode) -> Unit,
    onTogglePin: () -> Unit,
    onForceStop: () -> Unit,
    onAppInfo: () -> Unit
) {
    Box {
        TaskbarAppItem(
            app = app,
            appRepository = appRepository,
            isRunning = isRunning,
            isFocused = isFocused,
            onClick = onClick,
            modifier = Modifier
                .pointerInput(app.packageName) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                onOpenMenu()
                            }
                        }
                    }
                }
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onOpenMenu
                )
        )

        DropdownMenu(
            expanded = isMenuOpen,
            onDismissRequest = onDismissMenu,
            modifier = Modifier.background(Color(0xFF1E2434))
        ) {
            DropdownMenuItem(
                text = { Text("Mở dạng Cửa sổ nổi", color = Color.White) },
                leadingIcon = { Icon(Icons.Default.PictureInPictureAlt, contentDescription = null, tint = Color(0xFF00E5FF)) },
                onClick = { onLaunchWithMode(DesktopLaunchMode.FREEFORM) }
            )
            DropdownMenuItem(
                text = { Text("Chia đôi Trái", color = Color.White) },
                leadingIcon = { Icon(Icons.Default.VerticalSplit, contentDescription = null, tint = Color.LightGray) },
                onClick = { onLaunchWithMode(DesktopLaunchMode.SPLIT_LEFT) }
            )
            DropdownMenuItem(
                text = { Text("Chia đôi Phải", color = Color.White) },
                leadingIcon = { Icon(Icons.Default.VerticalSplit, contentDescription = null, tint = Color.LightGray) },
                onClick = { onLaunchWithMode(DesktopLaunchMode.SPLIT_RIGHT) }
            )
            DropdownMenuItem(
                text = { Text("Mở Toàn màn hình", color = Color.White) },
                leadingIcon = { Icon(Icons.Default.Fullscreen, contentDescription = null, tint = Color.LightGray) },
                onClick = { onLaunchWithMode(DesktopLaunchMode.FULLSCREEN) }
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            DropdownMenuItem(
                text = { Text(if (isPinned) "Bỏ ghim khỏi Taskbar" else "Ghim lên Taskbar", color = Color.White) },
                leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null, tint = Color(0xFF7BE28A)) },
                onClick = onTogglePin
            )
            if (shizukuConnected) {
                DropdownMenuItem(
                    text = { Text("Buộc dừng ứng dụng (Shizuku)", color = Color(0xFFFF8A65)) },
                    leadingIcon = { Icon(Icons.Default.StopCircle, contentDescription = null, tint = Color(0xFFFF8A65)) },
                    onClick = onForceStop
                )
            }
            DropdownMenuItem(
                text = { Text("Thông tin ứng dụng", color = Color.LightGray) },
                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null, tint = Color.LightGray) },
                onClick = onAppInfo
            )
        }
    }
}

@Composable
fun TaskbarAppItem(
    app: AppInfo,
    appRepository: AppRepository,
    isRunning: Boolean,
    isFocused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconBitmap = remember(app.packageName) {
        appRepository.getAppIconBitmap(app.packageName)
    }

    Box(
        modifier = modifier
            .size(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isFocused) Color.White.copy(alpha = 0.18f) else Color.Transparent)
            .let { if (modifier == Modifier) it.clickable(onClick = onClick) else it },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = app.label,
                    modifier = Modifier.size(28.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(Color.DarkGray, RoundedCornerShape(4.dp))
                )
            }

            if (isRunning) {
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .width(if (isFocused) 20.dp else 10.dp)
                        .height(2.5.dp)
                        .background(if (isFocused) Color(0xFF00E5FF) else Color.White, RoundedCornerShape(1.5.dp))
                )
            }
        }
    }
}

private suspend fun delayToNextMinute() {
    val cal = Calendar.getInstance()
    val millisToNextMinute = (60 - cal.get(Calendar.SECOND)) * 1000L - cal.get(Calendar.MILLISECOND)
    delay(if (millisToNextMinute > 0) millisToNextMinute else 1000L)
}
