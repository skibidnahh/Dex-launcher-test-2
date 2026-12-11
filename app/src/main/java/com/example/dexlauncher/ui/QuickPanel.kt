package com.example.dexlauncher.ui

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dexlauncher.DexViewModel
import com.example.dexlauncher.FreeformLauncher
import com.example.dexlauncher.Screen
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.ceil

private val Glass = Color(0x1FFFFFFF)
private val Lilac = Color(0xFFC2B2F6)
private val BlueAccent = Color(0xFF7BA3F7)

private data class QuickTileDef(val key: String, val label: String, val icon: ImageVector)

private val AllQuickTiles = listOf(
    QuickTileDef("qs_vib", "Vibrate", Icons.Default.Vibration),
    QuickTileDef("qs_data", "Mobile data", Icons.Default.SwapVert),
    QuickTileDef("qs_dark", "Dark mode", Icons.Default.DarkMode),
    QuickTileDef("qs_rec", "Screen recorder", Icons.Default.ScreenshotMonitor),
    QuickTileDef("qs_mir", "Mirroring", Icons.Default.Cast),
    QuickTileDef("qs_lock", "Lock screen", Icons.Default.Lock),
    QuickTileDef("qs_rot", "Auto rotate", Icons.Default.ScreenRotation),
    QuickTileDef("qs_freeform", "Freeform", Icons.Default.OpenInNew),
    QuickTileDef("qs_settings", "DeX Settings", Icons.Default.Settings),
    QuickTileDef("qs_flash", "Flashlight", Icons.Default.FlashlightOn),
    QuickTileDef("qs_dnd", "Do Not Disturb", Icons.Default.DoNotDisturbOn),
    QuickTileDef("qs_saver", "Power saving", Icons.Default.BatterySaver)
)

/**
 * Quick panel:
 *  - Wi-Fi & Bluetooth xử lý ngay trong giao diện panel (không đá văng sang Cài đặt Samsung ngoài ý muốn)
 *  - Giữ 5 giây ở bất kỳ đâu trên QuickPanel (hoặc bấm nút bút) -> vào Chế độ chỉnh sửa (thêm/xóa/sắp xếp nút & ẩn/hiện thanh)
 *  - Vuốt lên/xuống trên tay cầm để đóng nhanh
 */
@Composable
fun QuickPanel(
    vm: DexViewModel,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit = {},
    anchoredTop: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var isEditMode by remember { mutableStateOf(false) }
    var wifiPanelExpanded by remember { mutableStateOf(false) }
    var wifiOnLocal by remember { mutableStateOf(FreeformLauncher.isWifiConnected(ctx)) }
    var btOnLocal by remember { mutableStateOf(true) }

    // Đếm giữ 5 giây để vào chế độ chỉnh sửa Quick Panel
    var holding by remember { mutableStateOf(false) }
    val holdProgress = remember { Animatable(0f) }
    LaunchedEffect(holding) {
        if (holding) {
            delay(450)
            holdProgress.snapTo(0.001f)
            holdProgress.animateTo(1f, tween(4550, easing = LinearEasing))
        } else {
            holdProgress.snapTo(0f)
        }
    }

    var swipeCloseAccum by remember { mutableFloatStateOf(0f) }

    Box(
        modifier
            .width(326.dp)
            .heightIn(max = 560.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xF02B2B45))
            .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(22.dp))
            .pointerInput(isEditMode) {
                if (isEditMode) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val t0 = System.currentTimeMillis()
                    holding = true
                    val touchSlop = viewConfiguration.touchSlop * 2f
                    val stoppedEarly = withTimeoutOrNull(5000L) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
                            if (!change.pressed) return@withTimeoutOrNull true
                            if ((change.position - down.position).getDistance() > touchSlop) {
                                return@withTimeoutOrNull true
                            }
                        }
                    }
                    holding = false
                    val dt = System.currentTimeMillis() - t0
                    if (stoppedEarly == null && dt >= 4900L) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        isEditMode = true
                    }
                }
            }
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            // Tay cầm kéo đóng khi mở từ cạnh trên
            if (anchoredTop) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = { swipeCloseAccum = 0f },
                                onVerticalDrag = { _, dy -> swipeCloseAccum += dy },
                                onDragEnd = {
                                    if (swipeCloseAccum < -40f) onClose()
                                    swipeCloseAccum = 0f
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.width(42.dp).height(4.dp).clip(CircleShape).background(Color(0x55FFFFFF)))
                }
            }

            // Thanh tiêu đề Quick Panel + nút Chỉnh sửa / Đặt lại / Hoàn tất
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isEditMode) "Chỉnh sửa Quick Panel" else "Bảng điều khiển nhanh",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isEditMode) {
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(Color(0x28FFFFFF))
                                .clickable {
                                    vm.resetQuickTiles()
                                    Toast.makeText(ctx, "Đã đặt lại các nút Quick Panel", Toast.LENGTH_SHORT).show()
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Đặt lại", color = Color.White, fontSize = 10.sp)
                        }
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(Lilac)
                                .clickable { isEditMode = false }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Hoàn tất", color = Color(0xFF231C4A), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        if (holdProgress.value > 0f) {
                            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                                Canvas(Modifier.fillMaxSize()) {
                                    val st = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
                                    drawArc(Color(0x33FFFFFF), 0f, 360f, false, style = st)
                                    drawArc(Lilac, -90f, 360f * holdProgress.value, false, style = st)
                                }
                                Text(
                                    ceil(5 - (0.45f + holdProgress.value * 4.55f)).toInt().coerceAtLeast(1).toString(),
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Box(
                            Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(0x1FFFFFFF))
                                .clickable { isEditMode = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Chỉnh sửa nút", tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }

            if (!isEditMode) {
                // Hàng Wi-Fi & Bluetooth (xử lý ngay trong panel, không văng ra Samsung Settings)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(
                        title = "Wi-Fi",
                        sub = if (wifiOnLocal) "Đang bật" else "Đã tắt",
                        icon = if (wifiOnLocal) Icons.Default.Wifi else Icons.Default.WifiOff,
                        on = wifiOnLocal,
                        modifier = Modifier.weight(1f)
                    ) {
                        wifiOnLocal = !wifiOnLocal
                        wifiPanelExpanded = wifiOnLocal
                    }
                    Pill(
                        title = "Bluetooth",
                        sub = if (btOnLocal) "Đang bật" else "Đã tắt",
                        icon = Icons.Default.Bluetooth,
                        on = btOnLocal,
                        modifier = Modifier.weight(1f)
                    ) {
                        btOnLocal = !btOnLocal
                    }
                }

                AnimatedVisibility(visible = wifiPanelExpanded) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x22FFFFFF))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Wifi, null, tint = Lilac, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (FreeformLauncher.isWifiConnected(ctx)) "Wi-Fi hệ thống: Đã kết nối" else "Wi-Fi nội bộ Launcher: Bật",
                                color = Color.White,
                                fontSize = 10.sp
                            )
                        }
                        Text(
                            "Cài đặt",
                            color = BlueAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    runCatching {
                                        val act = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                            Settings.Panel.ACTION_WIFI
                                        } else {
                                            Settings.ACTION_WIFI_SETTINGS
                                        }
                                        ctx.startActivity(Intent(act))
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Lưới các nút bật/tắt tùy biến từ vm.quickTiles
                val activeDefs = remember(vm.quickTiles.toList()) {
                    vm.quickTiles.mapNotNull { key -> AllQuickTiles.firstOrNull { it.key == key } }
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Glass)
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                ) {
                    activeDefs.chunked(4).forEach { rowTiles ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            rowTiles.forEach { def ->
                                val isActive = when (def.key) {
                                    "qs_freeform" -> vm.flag("launch_freeform")
                                    "qs_lock", "qs_settings" -> false
                                    else -> vm.flag(def.key)
                                }
                                Tile(def.label, def.icon, isActive, Modifier.weight(1f)) {
                                    when (def.key) {
                                        "qs_lock" -> {
                                            onClose()
                                            vm.screen = Screen.LOCK
                                        }
                                        "qs_freeform" -> {
                                            vm.toggle("launch_freeform")
                                        }
                                        "qs_settings" -> {
                                            onClose()
                                            onOpenSettings()
                                        }
                                        else -> vm.toggle(def.key)
                                    }
                                }
                            }
                            repeat(4 - rowTiles.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }

                if (vm.flag("qs_show_vol")) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Glass).padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.VolumeUp, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Slider(
                            value = vm.int("vol") / 100f,
                            onValueChange = {
                                vm.setInt("vol", (it * 100).toInt())
                                runCatching {
                                    am.setStreamVolume(
                                        AudioManager.STREAM_MUSIC,
                                        (it * am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)).toInt(),
                                        0
                                    )
                                }
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFFE9EEFF),
                                activeTrackColor = Color(0xFFF0F0F4),
                                inactiveTrackColor = Color(0x38FFFFFF)
                            )
                        )
                    }
                }

                if (vm.flag("qs_show_media") || vm.flag("qs_show_dex")) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (vm.flag("qs_show_media")) {
                            Pill("Media output", null, Icons.Default.PlayCircle, false, Modifier.weight(1f)) {
                                Toast.makeText(
                                    ctx,
                                    if (vm.flag("audio")) "Âm thanh đang qua màn hình DeX" else "Âm thanh qua thiết bị",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        if (vm.flag("qs_show_dex")) {
                            DragSwitch(vm.dexOn, { vm.switchDex(it); onClose() }, "DeX", Modifier.weight(1f))
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    "Giữ 5 giây ở đây để chỉnh sửa nút · Vuốt để đóng",
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 9.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                // ───────── CHẾ ĐỘ CHỈNH SỬA QUICK PANEL (Giữ 5 giây) ─────────
                val activeDefs = remember(vm.quickTiles.toList()) {
                    vm.quickTiles.mapNotNull { key -> AllQuickTiles.firstOrNull { it.key == key } }
                }
                val availableDefs = remember(vm.quickTiles.toList()) {
                    AllQuickTiles.filter { def -> !vm.quickTiles.contains(def.key) }
                }

                Text("Nút đang bật (bấm - để gỡ, < > để đổi thứ tự)", color = Lilac, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Glass)
                        .padding(8.dp)
                ) {
                    activeDefs.chunked(4).forEach { rowTiles ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            rowTiles.forEach { def ->
                                val idx = vm.quickTiles.indexOf(def.key)
                                EditTileCell(
                                    label = def.label,
                                    icon = def.icon,
                                    isAdd = false,
                                    canLeft = idx > 0,
                                    canRight = idx in 0 until vm.quickTiles.lastIndex,
                                    onAction = {
                                        if (vm.quickTiles.size > 1) vm.removeQuickTile(def.key)
                                        else Toast.makeText(ctx, "Cần giữ lại ít nhất 1 nút", Toast.LENGTH_SHORT).show()
                                    },
                                    onMoveLeft = { vm.moveQuickTile(def.key, -1) },
                                    onMoveRight = { vm.moveQuickTile(def.key, +1) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(4 - rowTiles.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }

                if (availableDefs.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Thêm nút có sẵn (bấm + để thêm)", color = BlueAccent, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0x14FFFFFF))
                            .padding(8.dp)
                    ) {
                        availableDefs.chunked(4).forEach { rowTiles ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                rowTiles.forEach { def ->
                                    EditTileCell(
                                        label = def.label,
                                        icon = def.icon,
                                        isAdd = true,
                                        canLeft = false,
                                        canRight = false,
                                        onAction = { vm.addQuickTile(def.key) },
                                        onMoveLeft = {},
                                        onMoveRight = {},
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(4 - rowTiles.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("Bố cục thành phần Quick Panel", color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Glass)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    EditPanelToggleRow("Thanh chỉnh Âm lượng", vm.flag("qs_show_vol")) { vm.toggle("qs_show_vol") }
                    HorizontalDivider(color = Color(0x1FFFFFFF))
                    EditPanelToggleRow("Nút Media output", vm.flag("qs_show_media")) { vm.toggle("qs_show_media") }
                    HorizontalDivider(color = Color(0x1FFFFFFF))
                    EditPanelToggleRow("Công tắc Samsung DeX", vm.flag("qs_show_dex")) { vm.toggle("qs_show_dex") }
                }
            }

            // Tay cầm kéo đóng khi mở ở đáy màn hình DeX
            if (!anchoredTop) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = { swipeCloseAccum = 0f },
                                onVerticalDrag = { _, dy -> swipeCloseAccum += dy },
                                onDragEnd = {
                                    if (swipeCloseAccum > 40f) onClose()
                                    swipeCloseAccum = 0f
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.width(42.dp).height(4.dp).clip(CircleShape).background(Color(0x55FFFFFF)))
                }
            }
        }
    }
}

@Composable
private fun EditPanelToggleRow(title: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onToggle() }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, color = Color.White, fontSize = 11.sp)
        DexToggle(checked = checked, onChange = { onToggle() })
    }
}

@Composable
private fun EditTileCell(
    label: String,
    icon: ImageVector,
    isAdd: Boolean,
    canLeft: Boolean,
    canRight: Boolean,
    onAction: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (isAdd) Color(0x28FFFFFF) else Color(0x45C2B2F6))
                    .clickable { onAction() },
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(17.dp))
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(if (isAdd) Color(0xFF4ADE80) else Color(0xFFF87171))
                    .clickable { onAction() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isAdd) Icons.Default.Add else Icons.Default.Remove,
                    contentDescription = if (isAdd) "Thêm" else "Gỡ",
                    tint = Color(0xFF10131C),
                    modifier = Modifier.size(11.dp)
                )
            }
        }
        Text(
            label,
            color = Color.White,
            fontSize = 8.5.sp,
            textAlign = TextAlign.Center,
            lineHeight = 10.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.height(21.dp)
        )
        if (!isAdd) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "<",
                    color = if (canLeft) Lilac else Color.White.copy(alpha = 0.2f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .then(if (canLeft) Modifier.clickable { onMoveLeft() } else Modifier)
                        .padding(horizontal = 4.dp)
                )
                Text(
                    ">",
                    color = if (canRight) Lilac else Color.White.copy(alpha = 0.2f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .then(if (canRight) Modifier.clickable { onMoveRight() } else Modifier)
                        .padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun Pill(title: String, sub: String?, icon: ImageVector, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(49.dp).clip(CircleShape).background(Glass).clickable { onClick() }.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Circle(icon, on)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, color = Color(0xB3FFFFFF), fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Tile(label: String, icon: ImageVector, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clickable { onClick() }, horizontalAlignment = Alignment.CenterHorizontally) {
        Circle(icon, on)
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            color = Color.White,
            fontSize = 9.sp,
            textAlign = TextAlign.Center,
            lineHeight = 10.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.height(24.dp)
        )
    }
}

@Composable
private fun Circle(icon: ImageVector, on: Boolean) {
    Box(Modifier.size(33.dp).clip(CircleShape).background(if (on) Lilac else Color(0x33FFFFFF)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (on) Color(0xFF2B2358) else Color.White, modifier = Modifier.size(18.dp))
    }
}
