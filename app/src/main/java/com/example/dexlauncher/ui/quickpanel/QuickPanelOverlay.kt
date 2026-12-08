package com.example.dexlauncher.ui.quickpanel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dexlauncher.service.StandbyStateManager
import com.example.dexlauncher.shizuku.ShizukuManager
import com.example.dexlauncher.shizuku.ShizukuStatus
import com.example.dexlauncher.util.DesktopWindowHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

private val QpPanelBg = Color(0xEC1B222A)
private val QpCardBg = Color(0x1BFFFFFF)
private val QpCardActiveBg = Color(0x2BFFFFFF)
private val QpIconOnBg = Color(0xFFFFFFFF)
private val QpIconOnTint = Color(0xFF141920)
private val QpIconOffBg = Color(0x24FFFFFF)
private val QpAccentBlue = Color(0xFF3E91FF)

@Composable
fun QuickPanelOverlay(
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPermissions: () -> Unit = onOpenSettings,
    isFreeformLaunchMode: Boolean = true,
    onToggleFreeformLaunchMode: () -> Unit = {},
    targetDisplayId: Int = 0,
    onSelectDisplay: (Int) -> Unit = {},
    shizukuManager: ShizukuManager? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var telemetry by remember { mutableStateOf(DesktopWindowHelper.readSystemTelemetry(context)) }
    var wifiDetails by remember { mutableStateOf(DesktopWindowHelper.readWifiDetails(context)) }
    var showWifiPanel by remember { mutableStateOf(false) }
    var wifiToggleHint by remember { mutableStateOf<String?>(null) }
    var brightness by remember { mutableFloatStateOf(DesktopWindowHelper.readBrightness(context)) }
    var volume by remember { mutableFloatStateOf(telemetry.volumePct) }
    var isMuted by remember { mutableStateOf(telemetry.isMuted) }
    var isAutoRotate by remember { mutableStateOf(DesktopWindowHelper.isAutoRotateEnabled(context)) }
    val displays = remember { DesktopWindowHelper.getDisplays(context) }
    var showDisplayPicker by remember { mutableStateOf(false) }
    val shizukuStatus = shizukuManager?.status?.collectAsState()?.value

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        telemetry = DesktopWindowHelper.readSystemTelemetry(context)
        wifiDetails = DesktopWindowHelper.readWifiDetails(context)
        brightness = DesktopWindowHelper.readBrightness(context)
        volume = telemetry.volumePct
        isMuted = telemetry.isMuted
        isAutoRotate = DesktopWindowHelper.isAutoRotateEnabled(context)
        while (true) {
            nowMillis = System.currentTimeMillis()
            telemetry = DesktopWindowHelper.readSystemTelemetry(context)
            wifiDetails = DesktopWindowHelper.readWifiDetails(context)
            delay(10000L)
        }
    }

    val headerTimeStr = remember(nowMillis) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis))
    }
    val headerDateStr = remember(nowMillis) {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val day = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "T.2"
            Calendar.TUESDAY -> "T.3"
            Calendar.WEDNESDAY -> "T.4"
            Calendar.THURSDAY -> "T.5"
            Calendar.FRIDAY -> "T.6"
            Calendar.SATURDAY -> "T.7"
            else -> "CN"
        }
        "$day, ${cal.get(Calendar.DAY_OF_MONTH)} Th${cal.get(Calendar.MONTH) + 1}"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomEnd
    ) {
        Surface(
            modifier = Modifier
                .padding(end = 16.dp, bottom = 68.dp, start = 16.dp)
                .widthIn(max = 392.dp)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(28.dp),
            color = QpPanelBg,
            tonalElevation = 18.dp,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header One UI: Giờ, ngày + Nút Standby / Cài đặt
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = headerTimeStr,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = headerDateStr,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (telemetry.batteryPct >= 0) {
                            Text(
                                text = "• ${telemetry.batteryPct}%${if (telemetry.isCharging) " ⚡" else ""}",
                                color = if (telemetry.isCharging) Color(0xFF7BE28A) else Color.White.copy(alpha = 0.65f),
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                StandbyStateManager.isInStandby = true
                                onDismiss()
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PowerSettingsNew,
                                contentDescription = "Màn hình chờ",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Cài đặt",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // Hàng 1: 2 viên thuốc dài Wi-Fi & Bluetooth (One UI)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val wifiSubtitle = when {
                        wifiDetails.isConnected && wifiDetails.ssid.isNotBlank() -> wifiDetails.ssid
                        wifiDetails.isConnected -> "Đã kết nối"
                        wifiDetails.isWifiEnabled -> "Đang bật"
                        else -> "Đang tắt"
                    }
                    QuickPanelTile(
                        icon = if (wifiDetails.isWifiEnabled || telemetry.isWifiConnected) Icons.Default.Wifi else Icons.Default.WifiOff,
                        title = "Wi-Fi",
                        subtitle = wifiSubtitle,
                        isActive = wifiDetails.isWifiEnabled || telemetry.isWifiConnected,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            wifiDetails = DesktopWindowHelper.readWifiDetails(context)
                            wifiToggleHint = null
                            showWifiPanel = !showWifiPanel
                        }
                    )
                    QuickPanelTile(
                        icon = if (telemetry.isBluetoothOn) Icons.Default.BluetoothConnected else Icons.Default.BluetoothDisabled,
                        title = "Bluetooth",
                        subtitle = if (telemetry.isBluetoothOn) "Đang bật" else "Đang tắt",
                        isActive = telemetry.isBluetoothOn,
                        modifier = Modifier.weight(1f),
                        onClick = { DesktopWindowHelper.openBluetoothSettings(context) }
                    )
                }

                // Panel Wi-Fi nội bộ ngay trong Launcher (không đẩy thẳng sang Settings Samsung)
                AnimatedVisibility(visible = showWifiPanel) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0x28FFFFFF),
                        border = BorderStroke(1.dp, QpAccentBlue.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (wifiDetails.isWifiEnabled) Icons.Default.Wifi else Icons.Default.WifiOff,
                                        contentDescription = null,
                                        tint = if (wifiDetails.isConnected) QpAccentBlue else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Wi-Fi (Trong Launcher)",
                                            color = Color.White,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = when {
                                                wifiDetails.isConnected && wifiDetails.ssid.isNotBlank() ->
                                                    "Đang kết nối: ${wifiDetails.ssid}"
                                                wifiDetails.isConnected -> "Đã kết nối mạng Wi-Fi"
                                                wifiDetails.isWifiEnabled -> "Wi-Fi đang bật • Chưa kết nối"
                                                else -> "Wi-Fi đang tắt"
                                            },
                                            color = Color.White.copy(alpha = 0.72f),
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            telemetry = DesktopWindowHelper.readSystemTelemetry(context)
                                            wifiDetails = DesktopWindowHelper.readWifiDetails(context)
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Làm mới Wi-Fi",
                                            tint = Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }

                                    Switch(
                                        checked = wifiDetails.isWifiEnabled,
                                        onCheckedChange = { enable ->
                                            scope.launch {
                                                val toggled = DesktopWindowHelper.toggleWifiInLauncher(
                                                    context = context,
                                                    shizukuManager = shizukuManager,
                                                    enable = enable
                                                )
                                                wifiDetails = DesktopWindowHelper.readWifiDetails(context)
                                                telemetry = DesktopWindowHelper.readSystemTelemetry(context)
                                                wifiToggleHint = if (!toggled) {
                                                    "Android 10+ chặn app thường tắt/bật Wi-Fi trực tiếp. Hãy kết nối Shizuku để điều khiển ngay tại đây."
                                                } else {
                                                    null
                                                }
                                            }
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = QpAccentBlue,
                                            uncheckedThumbColor = Color.White,
                                            uncheckedTrackColor = Color.White.copy(alpha = 0.24f),
                                            uncheckedBorderColor = Color.Transparent
                                        )
                                    )
                                }
                            }

                            if (wifiDetails.isConnected) {
                                val band = when {
                                    wifiDetails.frequencyMhz >= 5900 -> "6 GHz"
                                    wifiDetails.frequencyMhz >= 4900 -> "5 GHz"
                                    wifiDetails.frequencyMhz > 0 -> "2.4 GHz"
                                    else -> ""
                                }
                                val infoParts = buildList {
                                    add("Tín hiệu ${wifiDetails.signalLevel}/4")
                                    if (band.isNotEmpty()) add(band)
                                    if (wifiDetails.linkSpeedMbps > 0) add("${wifiDetails.linkSpeedMbps} Mbps")
                                    if (wifiDetails.ipAddress.isNotBlank()) add("IP ${wifiDetails.ipAddress}")
                                }
                                Text(
                                    text = infoParts.joinToString(" • "),
                                    color = Color(0xFF9ED0FF),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (wifiToggleHint != null) {
                                Text(
                                    text = wifiToggleHint!!,
                                    color = Color(0xFFFFD580),
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }
                }

                // Thẻ lưới 8 nút tròn (Trắng sáng khi BẬT, tối mờ khi TẮT, chữ dưới vòng tròn)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = QpCardBg
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            QuickPanelSmallTile(
                                icon = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                label = if (isMuted) "Đã tắt tiếng" else "Âm thanh",
                                isActive = !isMuted,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    isMuted = DesktopWindowHelper.toggleMute(context)
                                    telemetry = DesktopWindowHelper.readSystemTelemetry(context)
                                    volume = telemetry.volumePct
                                }
                            )
                            QuickPanelSmallTile(
                                icon = Icons.Default.AdminPanelSettings,
                                label = "Cấp quyền",
                                isActive = false,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    onDismiss()
                                    onOpenPermissions()
                                }
                            )
                            QuickPanelSmallTile(
                                icon = Icons.Default.ScreenRotation,
                                label = if (isAutoRotate) "Tự xoay" else "Khóa xoay",
                                isActive = isAutoRotate,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    isAutoRotate = DesktopWindowHelper.toggleAutoRotate(context)
                                }
                            )
                            QuickPanelSmallTile(
                                icon = Icons.Default.Screenshot,
                                label = "Chụp màn",
                                isActive = shizukuStatus is ShizukuStatus.Connected,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    scope.launch {
                                        DesktopWindowHelper.triggerScreenshotViaShizuku(context, shizukuManager)
                                    }
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            QuickPanelSmallTile(
                                icon = if (wifiDetails.isWifiEnabled) Icons.Default.Wifi else Icons.Default.WifiOff,
                                label = "Mạng",
                                isActive = wifiDetails.isWifiEnabled || telemetry.isWifiConnected,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    wifiDetails = DesktopWindowHelper.readWifiDetails(context)
                                    wifiToggleHint = null
                                    showWifiPanel = !showWifiPanel
                                }
                            )
                            QuickPanelSmallTile(
                                icon = Icons.Default.DesktopWindows,
                                label = "Màn hình",
                                isActive = displays.size > 1,
                                modifier = Modifier.weight(1f),
                                onClick = { showDisplayPicker = !showDisplayPicker }
                            )
                            QuickPanelSmallTile(
                                icon = Icons.Default.NightlightRound,
                                label = "Màn chờ",
                                isActive = false,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    StandbyStateManager.isInStandby = true
                                    onDismiss()
                                }
                            )
                            QuickPanelSmallTile(
                                icon = Icons.Default.Settings,
                                label = "Cài đặt",
                                isActive = false,
                                modifier = Modifier.weight(1f),
                                onClick = onOpenSettings
                            )
                        }
                    }
                }

                // Thẻ thanh trượt dạng viên thuốc dày đặc trưng One UI (Độ sáng & Âm lượng Media)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = QpCardBg
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OneUiPillSlider(
                            value = brightness,
                            onValueChange = { newVal ->
                                brightness = newVal
                                DesktopWindowHelper.setBrightness(context, newVal)
                            },
                            icon = Icons.Default.LightMode,
                            contentDescription = "Độ sáng màn hình",
                            trailingText = "${(brightness * 100).toInt()}%"
                        )

                        OneUiPillSlider(
                            value = volume,
                            onValueChange = { newVal ->
                                volume = newVal
                                isMuted = newVal <= 0.01f
                                DesktopWindowHelper.setMediaVolume(context, newVal)
                            },
                            icon = if (isMuted || volume <= 0.01f) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                            contentDescription = "Âm lượng Media",
                            trailingText = "${(volume * 100).toInt()}%"
                        )
                    }
                }

                // Bộ chọn màn hình đầu ra (mở rộng khi chạm)
                if (showDisplayPicker && displays.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(displays, key = { it.displayId }) { disp ->
                            val selected = disp.displayId == targetDisplayId
                            Surface(
                                onClick = { onSelectDisplay(disp.displayId) },
                                shape = CircleShape,
                                color = if (selected) QpAccentBlue else QpCardBg,
                                border = BorderStroke(1.dp, if (selected) QpAccentBlue else Color.White.copy(alpha = 0.12f))
                            ) {
                                Text(
                                    text = "${disp.name} (${disp.width}×${disp.height})",
                                    color = Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                // Hàng đáy: 2 nút viên thuốc (Đầu ra màn hình & Cài đặt DeX)
                val activeDisplayName = displays.find { it.displayId == targetDisplayId }?.name ?: "Màn hình chính"
                val shizukuSub = when (shizukuStatus) {
                    is ShizukuStatus.Connected -> "Shizuku: Sẵn sàng"
                    is ShizukuStatus.PermissionNeeded -> "Shizuku: Chờ quyền"
                    else -> "DeX Launcher"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = {
                            if (displays.size > 1) {
                                showDisplayPicker = !showDisplayPicker
                            } else {
                                DesktopWindowHelper.openDisplaySettings(context)
                            }
                        },
                        shape = RoundedCornerShape(24.dp),
                        color = QpCardBg,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cast,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                            Column {
                                Text(
                                    text = "Đầu ra",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Text(
                                    text = activeDisplayName,
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(24.dp),
                        color = QpCardBg,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = if (shizukuStatus is ShizukuStatus.Connected) Color(0xFF7BE28A) else Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                            Column {
                                Text(
                                    text = "Cài đặt DeX",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Text(
                                    text = shizukuSub,
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 10.5.sp,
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

@Composable
private fun OneUiPillSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    icon: ImageVector,
    contentDescription: String,
    trailingText: String
) {
    val clamped = value.coerceIn(0f, 1f)
    val currentOnValueChange by rememberUpdatedState(onValueChange)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(CircleShape)
            .background(Color(0x26FFFFFF))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0.02f, 1f)
                    currentOnValueChange(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.toFloat()).coerceIn(0.02f, 1f)
                    currentOnValueChange(frac)
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val fillFraction = clamped.coerceAtLeast(0.14f)
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fillFraction)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.94f))
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color(0xFF1A2029),
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = trailingText,
                color = if (clamped > 0.86f) Color(0xFF1A2029) else Color.White.copy(alpha = 0.85f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun QuickPanelTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(60.dp)
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onClick),
        color = if (isActive) QpCardActiveBg else QpCardBg,
        shape = RoundedCornerShape(26.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (isActive) QpIconOnBg else QpIconOffBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isActive) QpIconOnTint else Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun QuickPanelSmallTile(
    icon: ImageVector,
    label: String,
    isActive: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(if (isActive) QpIconOnBg else QpIconOffBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) QpIconOnTint else Color.White,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
