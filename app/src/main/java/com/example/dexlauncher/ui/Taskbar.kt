package com.example.dexlauncher.ui

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.ViewSidebar
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.dexlauncher.AppInfo
import com.example.dexlauncher.DexAccessibilityService
import com.example.dexlauncher.DexViewModel
import com.example.dexlauncher.FreeformLauncher
import com.example.dexlauncher.LaunchMode
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Taskbar 42dp dùng chung cho cả Launcher và 2 tầng Overlay:
 *  - 3 nút góc trái (||| Đa nhiệm, □ Trang chủ, ◁ Quay lại) kích thước chạm >= 40dp
 *  - Cụm giữa: Tìm kiếm, Ngăn ứng dụng, App thật đã ghim (hỗ trợ icon tuỳ chỉnh & Icon Pack) & App gần đây
 *  - Khay hệ thống bên phải: Âm lượng, Wi-Fi, Pin, Giờ/Ngày + nút thu gọn nhỏ "⌄" khi chạy dạng overlay
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Taskbar(
    vm: DexViewModel,
    onDrawer: () -> Unit,
    onTray: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onRecents: () -> Unit = { DexAccessibilityService.performRecents(vm.getApplication()) },
    onOpen: (String) -> Unit = {},
    onOpenWithMode: (String, LaunchMode) -> Unit = { pkg, _ -> onOpen(pkg) },
    onRequestCustomIcon: ((AppInfo) -> Unit)? = null,
    onCollapseOverlay: (() -> Unit)? = null,
    onSystemBarsRehide: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(1000)
        }
    }
    val batteryPct by produceState(FreeformLauncher.readBatteryPct(ctx)) {
        while (true) {
            value = FreeformLauncher.readBatteryPct(ctx)
            delay(15000)
        }
    }
    val wifiOn by produceState(FreeformLauncher.isWifiConnected(ctx)) {
        while (true) {
            value = FreeformLauncher.isWifiConnected(ctx)
            delay(5000)
        }
    }
    val muted by produceState(FreeformLauncher.isAudioMuted(ctx)) {
        while (true) {
            value = FreeformLauncher.isAudioMuted(ctx)
            delay(2000)
        }
    }
    val recentPkgs by produceState(emptyList<String>(), vm.flag("recents")) {
        while (true) {
            value = if (vm.flag("recents")) FreeformLauncher.readRecentPackages(ctx, 5) else emptyList()
            delay(4000)
        }
    }

    val pinnedApps = remember(vm.pinnedTaskbar.toList(), vm.apps.toList()) {
        vm.pinnedTaskbar.mapNotNull { vm.app(it) }
    }
    val recentUnpinnedApps = remember(recentPkgs, pinnedApps, vm.apps.toList()) {
        recentPkgs.filter { pkg -> pinnedApps.none { it.pkg == pkg } }
            .mapNotNull { vm.app(it) }
            .take(4)
    }

    var menuAppKey by remember { mutableStateOf<String?>(null) }

    @Composable
    fun TaskbarPopover(app: AppInfo, keyTag: String) {
        if (menuAppKey != keyTag) return
        val isPinned = vm.isPinnedTaskbar(app.pkg)
        val locked = vm.flag("lockbar")
        val hasCustomIcon = vm.customIcons.containsKey(app.pkg)
        val yOffsetPx = with(density) { -48.dp.roundToPx() }
        Popup(
            alignment = Alignment.BottomStart,
            offset = IntOffset(0, yOffsetPx),
            onDismissRequest = {
                menuAppKey = null
                onSystemBarsRehide()
            },
            properties = PopupProperties(focusable = true)
        ) {
            val actions = buildList {
                add(QuickActionItem("Mở Cửa sổ nổi", Icons.AutoMirrored.Filled.OpenInNew) {
                    menuAppKey = null
                    onSystemBarsRehide()
                    onOpenWithMode(app.pkg, LaunchMode.FREEFORM)
                })
                add(QuickActionItem("Mở Toàn màn hình", Icons.Default.Fullscreen) {
                    menuAppKey = null
                    onSystemBarsRehide()
                    onOpenWithMode(app.pkg, LaunchMode.FULLSCREEN)
                })
                add(QuickActionItem("Chia đôi Trái", Icons.Default.VerticalSplit) {
                    menuAppKey = null
                    onSystemBarsRehide()
                    onOpenWithMode(app.pkg, LaunchMode.SPLIT_LEFT)
                })
                add(QuickActionItem("Chia đôi Phải", Icons.AutoMirrored.Filled.ViewSidebar) {
                    menuAppKey = null
                    onSystemBarsRehide()
                    onOpenWithMode(app.pkg, LaunchMode.SPLIT_RIGHT)
                })
                if (onRequestCustomIcon != null) {
                    add(QuickActionItem("Đổi icon…", Icons.Default.Image, separatorBefore = true) {
                        menuAppKey = null
                        onRequestCustomIcon(app)
                    })
                    if (hasCustomIcon) {
                        add(QuickActionItem("Khôi phục icon gốc", Icons.Default.Restore) {
                            menuAppKey = null
                            onSystemBarsRehide()
                            vm.clearCustomIcon(app.pkg)
                        })
                    }
                }
                add(
                    QuickActionItem(
                        label = if (isPinned) "Bỏ ghim Taskbar" else "Ghim vào Taskbar",
                        icon = Icons.Default.PushPin,
                        isDestructive = isPinned,
                        separatorBefore = true
                    ) {
                        menuAppKey = null
                        onSystemBarsRehide()
                        if (locked) {
                            Toast.makeText(ctx, "Thanh tác vụ đang bị khóa trong Cài đặt", Toast.LENGTH_SHORT).show()
                        } else if (isPinned) {
                            vm.unpinFromTaskbar(app.pkg)
                        } else {
                            vm.pinToTaskbar(app.pkg)
                        }
                    }
                )
            }
            QuickActionPopover(actions = actions)
        }
    }

    Box(modifier.fillMaxWidth().height(42.dp).background(Color(0xC217184A))) {
        // 3 nút điều hướng góc trái: ||| (Đa nhiệm), □ (Trang chủ), ◁ (Quay lại) - vùng chạm >= 40dp
        Row(
            Modifier.align(Alignment.CenterStart).padding(start = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onRecents() },
                contentAlignment = Alignment.Center
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.5.dp)) {
                    repeat(3) { Box(Modifier.size(2.dp, 14.dp).background(Color.White)) }
                }
            }
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onHome() },
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(15.dp).border(2.dp, Color.White, RoundedCornerShape(4.dp)))
            }
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Quay lại",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Cụm giữa: Tìm kiếm, Ngăn ứng dụng, App thật đã ghim & App gần đây
        Row(
            Modifier
                .align(Alignment.Center)
                .widthIn(max = 560.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onDrawer() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Search, contentDescription = "Tìm ứng dụng", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            if (vm.flag("drawerBtn")) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onDrawer() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Apps, contentDescription = "Ngăn ứng dụng", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (vm.flag("pinned")) {
                    items(pinnedApps, key = { "pin_${it.pkg}" }) { app ->
                        val keyTag = "pin_${app.pkg}"
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = { onOpen(app.pkg) },
                                    onLongClick = { menuAppKey = keyTag }
                                )
                                .padding(2.dp)
                        ) {
                            AppTile(
                                app = app,
                                size = 28.dp,
                                customIconPath = vm.customIcons[app.pkg],
                                packIcon = vm.packIcons[app.pkg]
                            )
                            TaskbarPopover(app, keyTag)
                        }
                    }
                }

                if (vm.flag("recents") && recentUnpinnedApps.isNotEmpty()) {
                    item(key = "sep") {
                        Box(
                            Modifier
                                .padding(horizontal = 2.dp)
                                .width(1.dp)
                                .height(20.dp)
                                .background(Color(0x44FFFFFF))
                        )
                    }
                    items(recentUnpinnedApps, key = { "rec_${it.pkg}" }) { app ->
                        val keyTag = "rec_${app.pkg}"
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = { onOpen(app.pkg) },
                                    onLongClick = { menuAppKey = keyTag }
                                )
                                .padding(horizontal = 2.dp, vertical = 1.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                AppTile(
                                    app = app,
                                    size = 26.dp,
                                    customIconPath = vm.customIcons[app.pkg],
                                    packIcon = vm.packIcons[app.pkg]
                                )
                                Spacer(Modifier.height(1.dp))
                                Box(
                                    Modifier
                                        .width(10.dp)
                                        .height(2.dp)
                                        .background(Color(0xFF7BA3F7), RoundedCornerShape(1.dp))
                                )
                            }
                            TaskbarPopover(app, keyTag)
                        }
                    }
                }
            }
        }

        // Khay hệ thống bên phải (Pin, Âm thanh, Wi-Fi, Giờ/Ngày) + nút thu gọn "⌄" ở mép
        Row(
            Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onTray() }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Âm lượng",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Icon(
                    if (wifiOn) Icons.Default.Wifi else Icons.Default.WifiOff,
                    contentDescription = "Wi-Fi",
                    tint = if (wifiOn) Color.White else Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.size(18.dp)
                )
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xEAE4E4EE))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        "$batteryPct",
                        color = Color(0xFF2B2B3A),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    now.format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)) +
                        "\n" +
                        now.format(DateTimeFormatter.ofPattern("EEE, M/d", Locale.ENGLISH)),
                    color = Color.White,
                    fontSize = 10.5.sp,
                    lineHeight = 12.sp,
                    textAlign = TextAlign.End
                )
            }
            if (onCollapseOverlay != null) {
                Box(
                    Modifier
                        .padding(end = 6.dp)
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x28FFFFFF))
                        .clickable { onCollapseOverlay() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.KeyboardArrowDown,
                        contentDescription = "Thu gọn Taskbar",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
