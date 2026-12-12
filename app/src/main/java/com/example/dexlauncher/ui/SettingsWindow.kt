package com.example.dexlauncher.ui

import android.Manifest
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.dexlauncher.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val CardBg = Color(0xFF141923)
private val Blue = Color(0xFF7BA3F7)
private val SubBlue = Color(0xFF8FB0FF)
private val GreenOk = Color(0xFF4ADE80)
private val AmberWarn = Color(0xFFFBBF24)
private val RedDanger = Color(0xFFF87171)

/** Cửa sổ "Samsung DeX" & Launcher Settings đầy đủ chức năng. */
@Composable
fun SettingsWindow(
    vm: DexViewModel,
    onClose: () -> Unit,
    initialPage: String = "main",
    onRequestCustomIcon: (AppInfo) -> Unit = {},
    onSystemBarsRehide: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    var page by remember { mutableStateOf(initialPage) }
    LaunchedEffect(initialPage) { page = initialPage }
    var iconPackReturnPage by remember { mutableStateOf("main") }
    var maximized by remember { mutableStateOf(false) }

    val pageTitle = when (page) {
        "main" -> "Samsung DeX"
        "freeform" -> "Cửa sổ nổi & Màn hình"
        "wallpaper" -> "Hình nền Desktop & Màn hình khóa"
        "taskbar" -> "Thanh tác vụ (Taskbar)"
        "excluded_apps" -> "Ứng dụng ẩn Taskbar nổi"
        "desktop" -> "Màn hình chính & Biểu tượng"
        "icon_packs" -> "Gói icon (Icon Pack)"
        "widgets" -> "Quản lý widget Desktop"
        "custom_icons" -> "Biểu tượng tuỳ chỉnh"
        "lock" -> "Màn hình chờ & Đồng hồ"
        "keyboard" -> "Bàn phím (Keyboard)"
        "mouse" -> "Chuột & Bàn di (Mouse and trackpad)"
        "display" -> "Hiển thị (Display)"
        "permissions" -> "Bật / Cấp quyền hệ thống"
        "hidden" -> "Ứng dụng đang ẩn"
        "guide" -> "Hướng dẫn sử dụng DeX Launcher"
        "about" -> "Giới thiệu Samsung DeX"
        else -> "Thời gian tự khoá khi không thao tác"
    }

    fun navigateBackPage() {
        page = when (page) {
            "widgets", "custom_icons", "hidden" -> "desktop"
            "excluded_apps" -> "taskbar"
            "icon_packs" -> iconPackReturnPage
            else -> "main"
        }
    }

    BackHandler(page != "main") {
        navigateBackPage()
    }

    val widthMod = if (maximized) {
        Modifier.fillMaxWidth(0.94f)
    } else {
        Modifier.widthIn(max = 580.dp).fillMaxWidth(0.92f)
    }

    Column(
        modifier
            .then(widthMod)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        // Thanh tiêu đề cửa sổ
        Row(
            Modifier.fillMaxWidth().height(40.dp).background(Color(0xFF0B0D12)).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (page != "main") {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Quay lại",
                    tint = Color(0xFFB5C9FF),
                    modifier = Modifier.size(20.dp).clickable { navigateBackPage() }
                )
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = pageTitle,
                color = if (page == "main") Color(0xFFB5C9FF) else Color.White.copy(alpha = 0.92f),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Default.OpenInFull,
                contentDescription = "Phóng to / Thu nhỏ",
                tint = if (maximized) Blue else Color.White,
                modifier = Modifier.padding(start = 18.dp).size(17.dp).clickable { maximized = !maximized }
            )
            Icon(
                Icons.Default.Remove,
                contentDescription = "Thu gọn",
                tint = Color.White,
                modifier = Modifier.padding(start = 18.dp).size(18.dp).clickable {
                    onClose()
                    onSystemBarsRehide()
                }
            )
            Icon(
                Icons.Default.Close,
                contentDescription = "Đóng",
                tint = Color.White,
                modifier = Modifier.padding(start = 18.dp).size(18.dp).clickable {
                    onClose()
                    onSystemBarsRehide()
                }
            )
        }

        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 14.dp)) {
            when (page) {
                "main" -> {
                    SCard {
                        SRow(
                            title = "Chế độ DeX / Tablet",
                            sub = if (vm.dexOn) "Đang bật DeX Desktop (hiện Taskbar dưới đáy)" else "Đang tắt DeX (chế độ Tablet không Taskbar)",
                            onClick = { vm.switchDex(!vm.dexOn) }
                        ) {
                            DexToggle(checked = vm.dexOn, onChange = { vm.switchDex(it) })
                        }
                        SRow(
                            "Cửa sổ nổi & Màn hình",
                            if (vm.flag("launch_freeform")) "Open Android DeX: Tự mở Cửa sổ nổi" else "Đang bật: Toàn màn hình",
                            { page = "freeform" }
                        )
                        SRow("Wallpaper (Ảnh & Video nền)", "Tùy chỉnh ảnh, video lặp lại hoặc preset DeX", { page = "wallpaper" })
                        SRow("Screen zoom (Thu phóng Desktop)", "Tỷ lệ icon & chữ: ${vm.int("zm")}%", onClick = { page = "display" })
                        SRow("Thời gian chờ khoá màn hình", "Tự khoá sau: ${timeoutLabelVi(vm.str("to"))}", { page = "timeout" })
                        SRow("Display resolution (${vm.str("res")})", "Chưa hỗ trợ trên Android thường", enabled = false)
                        ToggleRow(vm, "App icon badges", "badge", "Chưa hỗ trợ trên Android thường", enabled = false, last = true)
                    }
                    SCard {
                        val activePack = vm.str("icon_pack_pkg")
                        SRow("Taskbar", "Taskbar nổi trên mọi app, app ghim, tự ẩn & ngoại lệ", { page = "taskbar" })
                        SRow("Màn hình chính & Biểu tượng", "Cỡ icon (24–128dp), cỡ chữ, widget & icon tuỳ chỉnh", { page = "desktop" })
                        SRow(
                            "Gói icon (Icon Pack)",
                            if (activePack.isBlank()) "Đang dùng icon mặc định hệ thống" else "Đang áp dụng: $activePack",
                            {
                                iconPackReturnPage = "main"
                                page = "icon_packs"
                            }
                        )
                        SRow("Màn hình chờ & Đồng hồ", "Chỉnh đồng hồ 4 góc, custom font & gợi ý mở khoá", { page = "lock" }, last = true)
                    }
                    SCard {
                        SRow("Keyboard", "Chưa hỗ trợ trên Android thường", onClick = { page = "keyboard" })
                        SRow("Mouse and trackpad", "Chưa hỗ trợ trên Android thường", onClick = { page = "mouse" }, last = true)
                    }
                    SCard {
                        SRow("Bật / Cấp quyền hệ thống", "Shizuku, Trợ năng (3 trạng thái), Overlay, Thông báo, DND, Usage Access", { page = "permissions" })
                        ToggleRow(
                            vm,
                            "Set default audio output",
                            "audio",
                            "Chưa hỗ trợ trên Android thường (dùng Đầu ra phương tiện trong Quick Panel)",
                            enabled = false
                        )
                        SRow("Hướng dẫn sử dụng DeX Launcher", onClick = { page = "guide" }, last = true)
                    }
                    SCard {
                        SRow("Giới thiệu DeX Launcher", onClick = { page = "about" })
                        SRow(
                            "Đặt lại bố cục Desktop",
                            "Khôi phục widget và biểu tượng mặc định trên lưới 14×7",
                            onClick = {
                                vm.resetLayout()
                                Toast.makeText(ctx, "Đã đặt lại bố cục Desktop mặc định", Toast.LENGTH_SHORT).show()
                            },
                            last = true
                        )
                    }
                }

                "freeform" -> FreeformSettingsPage(vm, ctx)

                "wallpaper" -> WallpaperSettingsPage(vm, ctx, onSystemBarsRehide)

                "taskbar" -> TaskbarSettingsPage(vm, ctx, onOpenExcluded = { page = "excluded_apps" })

                "excluded_apps" -> ExcludedOverlayAppsPage(vm)

                "desktop" -> {
                    val activePack = vm.str("icon_pack_pkg")
                    SCard {
                        SliderRow(
                            vm = vm,
                            title = "Kích thước biểu tượng (${vm.int("icon_size").coerceIn(24, 128)}dp)",
                            key = "icon_size",
                            valueRange = 24f..128f
                        )
                        SliderRow(
                            vm = vm,
                            title = "Cỡ chữ tên ứng dụng (${vm.int("desk_label_sp").coerceIn(8, 20)}sp)",
                            key = "desk_label_sp",
                            valueRange = 8f..20f
                        )
                        ToggleRow(vm, "Hiển thị tên ứng dụng trên Desktop", "show_labels")
                        SRow(
                            "Quản lý widget (${vm.items.count { it.type == ItemType.WIDGET }})",
                            "Chỉnh kích thước lưới (W×H) hoặc gỡ widget trên Desktop",
                            { page = "widgets" }
                        )
                        SRow(
                            "Gói icon (Icon Pack)",
                            if (activePack.isBlank()) "Mặc định hệ thống (nhấn để chọn gói Icon Pack)" else "Đang dùng: $activePack",
                            {
                                iconPackReturnPage = "desktop"
                                page = "icon_packs"
                            }
                        )
                        SRow(
                            "Biểu tượng tuỳ chỉnh (${vm.customIcons.size})",
                            "Đổi icon từng ứng dụng từ Gói icon, Ứng dụng khác hoặc Ảnh",
                            { page = "custom_icons" }
                        )
                        SRow(
                            "Ứng dụng bị ẩn (${vm.hiddenApps.size})",
                            "Chọn hoặc bỏ ẩn ứng dụng khỏi Ngăn kéo",
                            { page = "hidden" }
                        )
                        SRow(
                            "Đặt lại bố cục Desktop",
                            "Đưa widget lịch/thời tiết và app về vị trí ban đầu",
                            onClick = {
                                vm.resetLayout()
                                Toast.makeText(ctx, "Đã đặt lại bố cục Desktop", Toast.LENGTH_SHORT).show()
                            },
                            last = true
                        )
                    }
                }

                "icon_packs" -> IconPacksPage(vm, ctx)

                "widgets" -> WidgetManagerPage(vm, ctx)

                "custom_icons" -> CustomIconsPage(vm, ctx, onRequestCustomIcon)

                "hidden" -> HiddenAppsPage(vm)

                "lock" -> {
                    SCard {
                        SRow(
                            "Mở trình chỉnh sửa đồng hồ màn hình khóa",
                            "Kéo di chuyển, kéo giãn 4 góc (10%–3000%) và thêm Custom Font",
                            onClick = {
                                onClose()
                                onSystemBarsRehide()
                                vm.openLockEditor(Screen.DESKTOP)
                            }
                        )
                        ToggleRow(vm, "Hiển thị dòng gợi ý \"Chạm để mở khoá\"", "lock_hint")
                        ToggleRow(vm, "Hiển thị ngày tháng trên đồng hồ", "clock_dt")
                        ToggleRow(
                            vm,
                            "Hiển thị thông tin thời tiết mẫu",
                            "clock_wx",
                            "Dữ liệu minh hoạ tĩnh (chưa kết nối cảm biến thời tiết)",
                            last = true
                        )
                    }
                }

                "keyboard" -> {
                    SCard {
                        SRow("Thông báo", "Chưa hỗ trợ trên Android thường — hãy chỉnh trong Cài đặt Android → Hệ thống → Bàn phím", enabled = false)
                        ToggleRow(vm, "Show on-screen keyboard", "kbd", "Chưa hỗ trợ trên Android thường", enabled = false)
                        ToggleRow(vm, "Auto-capitalize", "cap", "Chưa hỗ trợ trên Android thường", enabled = false)
                        ToggleRow(vm, "Key repeat", "rep", "Chưa hỗ trợ trên Android thường", enabled = false)
                        ToggleRow(vm, "Show keyboard shortcuts", "short", "Chưa hỗ trợ trên Android thường", enabled = false, last = true)
                    }
                }

                "mouse" -> {
                    SCard {
                        SRow("Thông báo", "Chưa hỗ trợ trên Android thường — tốc độ con trỏ phụ thuộc hệ thống Android", enabled = false)
                        ToggleRow(vm, "Tap to click", "tap", "Chưa hỗ trợ trên Android thường", enabled = false)
                        ToggleRow(vm, "Natural scrolling", "nat", "Chưa hỗ trợ trên Android thường", enabled = false)
                        ToggleRow(vm, "Swap primary button", "swap", "Chưa hỗ trợ trên Android thường", enabled = false)
                        ToggleRow(vm, "Show pointer trail", "trail", "Chưa hỗ trợ trên Android thường", enabled = false, last = true)
                    }
                    SCard {
                        SliderRow(vm, "Pointer speed (Chưa hỗ trợ)", "ps", enabled = false)
                        SliderRow(vm, "Scroll speed (Chưa hỗ trợ)", "ss", enabled = false, last = true)
                    }
                }

                "display" -> {
                    SCard {
                        SliderRow(
                            vm = vm,
                            title = "Thu phóng Desktop (${((0.8f + (vm.int("zm").coerceIn(0, 100) / 100f) * 0.4f) * 100).toInt()}%)",
                            key = "zm",
                            last = true
                        )
                    }
                    SCard {
                        SliderRow(vm, "Font size hệ thống (Chưa hỗ trợ trên Android thường)", "fs", enabled = false)
                        listOf("HD", "FHD", "WQHD").forEachIndexed { i, r ->
                            SRow(r, "Chưa hỗ trợ đổi độ phân giải trên Android thường", enabled = false, last = i == 2)
                        }
                    }
                }

                "permissions" -> PermissionsSettingsPage(ctx)

                "guide" -> {
                    SCard {
                        SRow(
                            "1. Cửa sổ nổi & Taskbar toàn hệ thống",
                            "Bật Dịch vụ Trợ năng trong Bật / Cấp quyền hệ thống để Taskbar (với nút Đa nhiệm, Trang chủ, Quay lại) hiển thị xuyên suốt trên các app khác.",
                            last = false
                        )
                        SRow(
                            "2. Chỉnh Widget, Icon & Quick Panel",
                            "Nhấn giữ Widget để kéo 4 góc đổi kích thước ngay trên lưới 14×7. Nhấn giữ App để đổi icon bằng ảnh. Bấm nút Bút trên Quick Panel để kéo-thả sắp xếp các nút.",
                            last = false
                        )
                        SRow(
                            "3. Màn hình khóa & Trình sửa đồng hồ",
                            "Chạm bất kỳ đâu ở màn hình chờ để mở khoá ngay lập tức. Mở trình chỉnh sửa đồng hồ từ Cài đặt → Màn hình chờ & Đồng hồ.",
                            last = true
                        )
                    }
                }

                "about" -> {
                    SCard {
                        SRow("DeX Launcher", "Kotlin + Jetpack Compose • Open Android DeX Freeform")
                        SRow("Lưới Desktop", "14 × 7 (tự động hút ô trống & kéo 4 góc widget)")
                        SRow("Tình trạng Shizuku", if (FreeformLauncher.isShizukuInstalled(ctx)) "Đã cài đặt Shizuku" else "Chưa cài đặt (vẫn dùng Freeform chuẩn Android)", last = true)
                    }
                }

                else -> {
                    SCard {
                        listOf("1 minute", "5 minutes", "10 minutes", "30 minutes", "Never").forEachIndexed { i, r ->
                            SRow(timeoutLabelVi(r), null, { vm.setStr("to", r) }, last = i == 4) {
                                if (vm.str("to") == r) Icon(Icons.Default.Check, null, tint = Blue, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun timeoutLabelVi(raw: String): String = when (raw) {
    "1 minute" -> "1 phút"
    "5 minutes" -> "5 phút"
    "10 minutes" -> "10 phút"
    "30 minutes" -> "30 phút"
    else -> "Không bao giờ"
}

@Composable
private fun WidgetManagerPage(vm: DexViewModel, ctx: Context) {
    val widgets = vm.items.filter { it.type == ItemType.WIDGET }
    if (widgets.isEmpty()) {
        SCard {
            SRow(
                "Chưa có widget nào trên Desktop",
                "Nhấn giữ vào khoảng trống trên màn hình Desktop → Thêm widget",
                last = true
            )
        }
        return
    }
    SCard {
        widgets.forEachIndexed { idx, wItem ->
            val title = when {
                wItem.id == "w:cal" -> "Lịch DeX (Tích hợp)"
                wItem.id == "w:wx" -> "Thời tiết mẫu & Giờ (Tích hợp)"
                wItem.id.startsWith("aw:") -> {
                    val awId = wItem.id.removePrefix("aw:").toIntOrNull()
                    val info = awId?.let { runCatching { vm.appWidgetManager.getAppWidgetInfo(it) }.getOrNull() }
                    info?.loadLabel(ctx.packageManager)?.toString() ?: "Widget Android (#$awId)"
                }
                else -> wItem.id
            }
            Column {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Vị trí (${wItem.c}, ${wItem.r}) • Kích thước ${wItem.w} × ${wItem.h} ô", color = SubBlue, fontSize = 10.sp)
                        }
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(RedDanger.copy(alpha = 0.16f))
                                .clickable { vm.removeItem(wItem.id) }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Gỡ", color = RedDanger, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        SmallStepChip("Rộng -1") {
                            if (wItem.w > 1) vm.resizeItem(wItem.id, wItem.w - 1, wItem.h)
                        }
                        SmallStepChip("Rộng +1") {
                            if (!vm.resizeItem(wItem.id, wItem.w + 1, wItem.h)) {
                                Toast.makeText(ctx, "Không đủ ô trống xung quanh", Toast.LENGTH_SHORT).show()
                            }
                        }
                        SmallStepChip("Cao -1") {
                            if (wItem.h > 1) vm.resizeItem(wItem.id, wItem.w, wItem.h - 1)
                        }
                        SmallStepChip("Cao +1") {
                            if (!vm.resizeItem(wItem.id, wItem.w, wItem.h + 1)) {
                                Toast.makeText(ctx, "Không đủ ô trống xung quanh", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
                if (idx != widgets.lastIndex) HorizontalDivider(color = Color(0xFF2A303C))
            }
        }
    }
}

@Composable
private fun SmallStepChip(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF222A3A))
            .border(1.dp, Color(0x30FFFFFF), RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(label, color = Color.White, fontSize = 10.sp)
    }
}

@Composable
private fun IconPacksPage(vm: DexViewModel, ctx: Context) {
    var reloadTick by remember { mutableIntStateOf(0) }
    val packs by produceState<List<IconPackInfo>>(emptyList(), reloadTick) {
        value = withContext(Dispatchers.IO) { IconPackHelper.findIconPacks(ctx) }
    }
    val selected = vm.str("icon_pack_pkg")

    SCard {
        SRow(
            title = "Mặc định hệ thống (Không dùng Icon Pack)",
            sub = "Hiển thị biểu tượng gốc của từng ứng dụng (vẫn giữ icon tuỳ chỉnh riêng nếu có)",
            onClick = {
                vm.setIconPack("")
                Toast.makeText(ctx, "Đã chuyển về icon gốc hệ thống", Toast.LENGTH_SHORT).show()
            },
            last = packs.isEmpty()
        ) {
            if (selected.isBlank()) Icon(Icons.Default.Check, null, tint = Blue, modifier = Modifier.size(18.dp))
        }
        packs.forEachIndexed { idx, pack ->
            val isSel = selected == pack.pkg
            SRow(
                title = pack.label,
                sub = pack.pkg,
                onClick = {
                    vm.setIconPack(pack.pkg)
                    Toast.makeText(ctx, "Đang áp dụng gói ${pack.label}…", Toast.LENGTH_SHORT).show()
                },
                last = idx == packs.lastIndex
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pack.icon?.let { bmp ->
                        Image(bmp, pack.label, Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)))
                    }
                    if (isSel) Icon(Icons.Default.Check, null, tint = Blue, modifier = Modifier.size(18.dp))
                }
            }
        }
    }

    if (packs.isEmpty()) {
        SCard {
            SRow(
                title = "Chưa tìm thấy gói Icon Pack nào",
                sub = "Cài đặt các gói Icon Pack hỗ trợ Nova / ADW / Apex Launcher từ cửa hàng để chọn và áp dụng toàn hệ thống.",
                last = true
            )
        }
    }

    SCard {
        SRow(
            title = "Xoá bộ nhớ đệm Icon Pack & Tải lại",
            sub = "Làm mới cache icon đã render trên ổ đĩa (filesDir/pack_cache)",
            onClick = {
                IconPackHelper.clearDiskCache(ctx)
                reloadTick++
                vm.reloadIconPackAsync()
                Toast.makeText(ctx, "Đã làm mới bộ nhớ đệm Icon Pack", Toast.LENGTH_SHORT).show()
            },
            last = true
        )
    }
}

@Composable
private fun CustomIconsPage(
    vm: DexViewModel,
    ctx: Context,
    onRequestCustomIcon: (AppInfo) -> Unit
) {
    val customizedApps = vm.customIcons.keys.mapNotNull { pkg -> vm.app(pkg)?.let { it to vm.customIcons[pkg] } }
    if (customizedApps.isNotEmpty()) {
        SCard {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Đang dùng icon tuỳ chỉnh (${customizedApps.size})", color = Blue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Khôi phục tất cả",
                    color = RedDanger,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable {
                        vm.clearAllCustomIcons()
                        Toast.makeText(ctx, "Đã khôi phục toàn bộ icon gốc", Toast.LENGTH_SHORT).show()
                    }
                )
            }
            HorizontalDivider(color = Color(0xFF2A303C))
            customizedApps.forEachIndexed { idx, (app, path) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppTile(app, 32.dp, customIconPath = path, packIcon = vm.packIcons[app.pkg])
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(app.label, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(vm.customIconSources[app.pkg] ?: app.pkg, color = SubBlue, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    SmallStepChip("Đổi icon") { onRequestCustomIcon(app) }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(RedDanger.copy(alpha = 0.16f))
                            .clickable { vm.clearCustomIcon(app.pkg) }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text("Gỡ", color = RedDanger, fontSize = 10.sp)
                    }
                }
                if (idx != customizedApps.lastIndex) HorizontalDivider(color = Color(0xFF2A303C))
            }
        }
    }

    val allApps = remember(vm.apps.toList()) { vm.apps.filter { it.pkg != InstalledApps.SETTINGS_ID } }
    SCard {
        Text(
            "Chọn ứng dụng để đổi icon (Gói icon / App khác / Ảnh)",
            color = Blue,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
        )
        HorizontalDivider(color = Color(0xFF2A303C))
        allApps.forEachIndexed { idx, app ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onRequestCustomIcon(app) }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppTile(app, 28.dp, customIconPath = vm.customIcons[app.pkg], packIcon = vm.packIcons[app.pkg])
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.label, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    vm.customIconSources[app.pkg]?.let { src ->
                        Text(src, color = SubBlue, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(
                    if (vm.customIcons.containsKey(app.pkg)) "Đổi icon" else "Chọn icon…",
                    color = Blue,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            if (idx != allApps.lastIndex) HorizontalDivider(color = Color(0xFF2A303C))
        }
    }
}

@Composable
private fun FreeformSettingsPage(vm: DexViewModel, ctx: Context) {
    val displays = remember { FreeformLauncher.getDisplays(ctx) }
    val selectedDisplay = vm.int("target_display")

    SCard {
        ToggleRow(
            vm,
            "Tự mở ứng dụng dạng Cửa sổ nổi (Open Android DeX)",
            "launch_freeform",
            "Áp dụng ActivityOptions.setLaunchBounds + WindowingMode Freeform khi mở app"
        )
        SRow(
            "Lưu ý kích hoạt Freeform trên Android",
            "Bật 'Enable freeform windows' trong Developer Options để hệ điều hành hỗ trợ cửa sổ nổi đa nhiệm mượt nhất.",
            onClick = {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { Toast.makeText(ctx, "Mở Tùy chọn nhà phát triển trong Cài đặt máy", Toast.LENGTH_SHORT).show() }
            },
            last = true
        )
    }

    SCard {
        Text(
            "Màn hình đích khi khởi chạy ứng dụng",
            color = Blue,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
        )
        HorizontalDivider(color = Color(0xFF2A303C))
        displays.forEachIndexed { idx, d ->
            SRow(
                title = "${d.name} (ID ${d.displayId})",
                sub = "${d.width} × ${d.height}" + if (d.isExternal) " • Màn hình ngoài" else "",
                onClick = { vm.setInt("target_display", d.displayId) },
                last = idx == displays.lastIndex
            ) {
                if (selectedDisplay == d.displayId) {
                    Icon(Icons.Default.Check, null, tint = Blue, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun WallpaperSettingsPage(vm: DexViewModel, ctx: Context, onSystemBarsRehide: () -> Unit) {
    val deskImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        onSystemBarsRehide()
        if (uri != null) {
            val f = copyUriToInternalFile(ctx, uri, "wallpapers", "desk_wp_${System.currentTimeMillis()}.jpg")
            if (f != null) {
                vm.setStr("desk_wp_type", "image")
                vm.setStr("desk_wp_uri", f.absolutePath)
                Toast.makeText(ctx, "Đã đổi ảnh nền Desktop", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val deskVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        onSystemBarsRehide()
        if (uri != null) {
            val f = copyUriToInternalFile(ctx, uri, "wallpapers", "desk_wp_${System.currentTimeMillis()}.mp4")
            if (f != null) {
                vm.setStr("desk_wp_type", "video")
                vm.setStr("desk_wp_uri", f.absolutePath)
                Toast.makeText(ctx, "Đã đặt video nền lặp lại cho Desktop", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val lockImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        onSystemBarsRehide()
        if (uri != null) {
            val f = copyUriToInternalFile(ctx, uri, "wallpapers", "lock_wp_${System.currentTimeMillis()}.jpg")
            if (f != null) {
                vm.setStr("lock_wp_type", "image")
                vm.setStr("lock_wp_uri", f.absolutePath)
                Toast.makeText(ctx, "Đã đổi ảnh nền Màn hình khóa", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val lockVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        onSystemBarsRehide()
        if (uri != null) {
            val f = copyUriToInternalFile(ctx, uri, "wallpapers", "lock_wp_${System.currentTimeMillis()}.mp4")
            if (f != null) {
                vm.setStr("lock_wp_type", "video")
                vm.setStr("lock_wp_uri", f.absolutePath)
                Toast.makeText(ctx, "Đã đặt video nền lặp lại cho Màn hình khóa", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val deskHasCustom = vm.str("desk_wp_uri").isNotBlank()
    val deskSub = when {
        !deskHasCustom -> "Đang dùng mẫu nền DeX"
        vm.str("desk_wp_type") == "video" -> "Đang phát Video nền lặp lại (tắt tiếng)"
        else -> "Đang dùng ảnh tùy chỉnh"
    }
    val lockHasCustom = vm.str("lock_wp_uri").isNotBlank()
    val lockSub = when {
        !lockHasCustom -> "Đang dùng nền khóa mặc định"
        vm.str("lock_wp_type") == "video" -> "Đang phát Video nền lặp lại (tắt tiếng)"
        else -> "Đang dùng ảnh tùy chỉnh"
    }

    SCard {
        Text(
            "Màn hình chính (Desktop)",
            color = Blue,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
        )
        HorizontalDivider(color = Color(0xFF2A303C))
        SRow("Chọn Ảnh nền Desktop", deskSub, { deskImagePicker.launch(arrayOf("image/*")) })
        SRow(
            "Chọn Video nền chạy lặp lại (MP4)",
            "Phát lặp vô hạn không tiếng trên Desktop",
            { deskVideoPicker.launch(arrayOf("video/*")) },
            last = !deskHasCustom
        )
        if (deskHasCustom) {
            SRow(
                "Xóa hình nền / video tùy chỉnh Desktop",
                "Quay lại mẫu màu DeX",
                {
                    vm.setStr("desk_wp_uri", "")
                    vm.setStr("desk_wp_type", "preset")
                },
                last = true
            )
        }
    }

    SCard {
        Text(
            "Màn hình khóa",
            color = Blue,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
        )
        HorizontalDivider(color = Color(0xFF2A303C))
        SRow("Chọn Ảnh nền Màn hình khóa", lockSub, { lockImagePicker.launch(arrayOf("image/*")) })
        SRow(
            "Chọn Video nền chạy lặp lại (MP4)",
            "Phát lặp vô hạn không tiếng trên Màn hình khóa",
            { lockVideoPicker.launch(arrayOf("video/*")) },
            last = !lockHasCustom
        )
        if (lockHasCustom) {
            SRow(
                "Xóa hình nền / video tùy chỉnh Màn hình khóa",
                "Quay lại nền khóa mặc định",
                {
                    vm.setStr("lock_wp_uri", "")
                    vm.setStr("lock_wp_type", "preset")
                },
                last = true
            )
        }
    }

    SCard {
        Text(
            "Mẫu nền Desktop có sẵn",
            color = Blue,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
        )
        HorizontalDivider(color = Color(0xFF2A303C))
        listOf(0 to "DeX Gradient Cổ điển", 1 to "Xanh Đại dương Đêm", 2 to "Tím Galaxy").forEachIndexed { idx, (presetId, name) ->
            SRow(name, onClick = {
                vm.setStr("desk_wp_uri", "")
                vm.setStr("desk_wp_type", "preset")
                vm.setInt("wallpaper_preset", presetId)
            }, last = idx == 2) {
                if (!deskHasCustom && vm.int("wallpaper_preset") == presetId) {
                    Icon(Icons.Default.Check, null, tint = Blue, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun TaskbarSettingsPage(vm: DexViewModel, ctx: Context, onOpenExcluded: () -> Unit) {
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            Toast.makeText(ctx, "Nên cấp quyền Thông báo để giữ Taskbar nổi chạy ổn định", Toast.LENGTH_SHORT).show()
        }
    }
    val overlayEnabled = vm.flag("overlay_taskbar_enabled")
    val autoSec = vm.int("overlay_autohide_sec").coerceAtLeast(0)

    SCard {
        SRow(
            title = "Taskbar trên mọi ứng dụng (Overlay)",
            sub = "Hoạt động với Trợ năng (Tầng 1) hoặc Dịch vụ nền + Overlay (Tầng 2, không cần Trợ năng)",
            onClick = {
                val next = !overlayEnabled
                vm.setFlag("overlay_taskbar_enabled", next)
                if (next) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        runCatching { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    }
                    if (!Settings.canDrawOverlays(ctx) && DexAccessibilityService.instance == null) {
                        Toast.makeText(ctx, "Hãy cấp quyền Hiển thị trên ứng dụng khác (Overlay)", Toast.LENGTH_LONG).show()
                        runCatching {
                            ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                }
            }
        ) {
            DexToggle(
                checked = overlayEnabled,
                onChange = { next ->
                    vm.setFlag("overlay_taskbar_enabled", next)
                    if (next) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            runCatching { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                        }
                        if (!Settings.canDrawOverlays(ctx) && DexAccessibilityService.instance == null) {
                            Toast.makeText(ctx, "Hãy cấp quyền Hiển thị trên ứng dụng khác (Overlay)", Toast.LENGTH_LONG).show()
                            runCatching {
                                ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    }
                }
            )
        }

        Column(Modifier.padding(horizontal = 18.dp, vertical = 11.dp)) {
            Text("Tự ẩn Taskbar nổi khi không sử dụng", color = Color.White, fontSize = 12.sp)
            Text(
                if (autoSec == 0) "Đang tắt (dùng nút ⌄ hoặc vuốt xuống để thu gọn thủ công)"
                else "Thu gọn thành thanh nắm mỏng sau $autoSec giây không chạm",
                color = SubBlue,
                fontSize = 9.sp
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to "Tắt", 3 to "3s", 5 to "5s", 10 to "10s", 15 to "15s").forEach { (sec, label) ->
                    val active = autoSec == sec
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(if (active) Blue else Color(0xFF222A3A))
                            .clickable { vm.setInt("overlay_autohide_sec", sec) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(label, color = if (active) Color(0xFF0B1120) else Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        HorizontalDivider(color = Color(0xFF2A303C))

        SRow(
            title = "Không hiện Taskbar trong các app này (${vm.excludedOverlayApps.size})",
            sub = "Ẩn hoàn toàn Taskbar nổi khi mở game, video hoặc app toàn màn hình đã chọn",
            onClick = onOpenExcluded,
            last = true
        )
    }

    SCard {
        ToggleRow(vm, "Hiện nút Ngăn kéo ứng dụng", "drawerBtn")
        ToggleRow(vm, "Hiện ứng dụng đã ghim", "pinned")
        ToggleRow(vm, "Hiện ứng dụng mở gần đây", "recents", "Cần cấp quyền Usage Access để đọc ứng dụng mở gần đây")
        ToggleRow(vm, "Tự động ẩn Taskbar trên Desktop (Auto-hide)", "autohide")
        ToggleRow(vm, "Khóa thanh Taskbar (Không giữ mở menu)", "lockbar", last = true)
    }

    val pinnedApps = vm.pinnedTaskbar.mapNotNull { vm.app(it) }
    SCard {
        Text(
            "Ứng dụng đang ghim trên Taskbar (${pinnedApps.size})",
            color = Blue,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
        )
        HorizontalDivider(color = Color(0xFF2A303C))
        if (pinnedApps.isEmpty()) {
            SRow("Chưa có ứng dụng nào được ghim", "Nhấn giữ icon trong App Drawer để ghim vào Taskbar", last = true)
        } else {
            pinnedApps.forEachIndexed { idx, app ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { vm.unpinFromTaskbar(app.pkg) }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppTile(app, 26.dp, customIconPath = vm.customIcons[app.pkg], packIcon = vm.packIcons[app.pkg])
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(app.label, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(app.pkg, color = SubBlue, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("Gỡ", color = RedDanger, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
                if (idx != pinnedApps.lastIndex) HorizontalDivider(color = Color(0xFF2A303C))
            }
        }
    }
}

@Composable
private fun ExcludedOverlayAppsPage(vm: DexViewModel) {
    val allApps = remember(vm.apps.toList()) { vm.apps.filter { it.pkg != InstalledApps.SETTINGS_ID } }
    SCard {
        allApps.forEachIndexed { idx, app ->
            val excluded = vm.isAppExcludedFromOverlay(app.pkg)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { vm.toggleExcludedOverlayApp(app.pkg) }
                    .padding(horizontal = 18.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppTile(app, 28.dp, customIconPath = vm.customIcons[app.pkg], packIcon = vm.packIcons[app.pkg])
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.label, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (excluded) "Đang chặn Taskbar nổi" else "Cho phép Taskbar nổi", color = if (excluded) AmberWarn else SubBlue, fontSize = 9.sp)
                }
                DexToggle(checked = excluded, onChange = { vm.toggleExcludedOverlayApp(app.pkg) })
            }
            if (idx != allApps.lastIndex) HorizontalDivider(color = Color(0xFF2A303C))
        }
    }
}

@Composable
private fun HiddenAppsPage(vm: DexViewModel) {
    val allApps = remember(vm.apps.toList()) { vm.apps.filter { it.pkg != InstalledApps.SETTINGS_ID } }
    SCard {
        allApps.forEachIndexed { idx, app ->
            val hidden = vm.isHidden(app.pkg)
            SRow(
                title = app.label,
                sub = if (hidden) "Đang ẩn khỏi App Drawer" else "Đang hiển thị",
                onClick = { vm.toggleHiddenApp(app.pkg) },
                last = idx == allApps.lastIndex
            ) {
                DexToggle(checked = hidden, onChange = { vm.toggleHiddenApp(app.pkg) })
            }
        }
    }
}

@Composable
private fun PermissionsSettingsPage(ctx: Context) {
    var refreshTick by remember { mutableIntStateOf(0) }
    var autoEnablingAcc by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ShizukuBridge.refreshStatus(ctx)
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshTick++
    }

    val nm = remember { ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager }
    val accConnected = DexAccessibilityService.isConnected
    val accStatus = remember(refreshTick, accConnected) { DexAccessibilityService.getStatus(ctx) }
    val shizukuStatus = ShizukuBridge.status

    val hasDndPolicy = remember(refreshTick) { nm?.isNotificationPolicyAccessGranted == true }
    val hasOverlay = remember(refreshTick) { Settings.canDrawOverlays(ctx) }
    val hasUsageStats = remember(refreshTick) { checkUsageStats(ctx) }
    val hasWriteSettings = remember(refreshTick) { Settings.System.canWrite(ctx) }
    val hasNotifications = remember(refreshTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
    }
    val hasBatteryOptIgnored = remember(refreshTick) {
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true
    }

    // Khối Shizuku & Tự bật Trợ năng
    SCard {
        val (shizukuSub, shizukuBadge, shizukuColor) = when (shizukuStatus) {
            ShizukuStatus.READY -> Triple(
                "Đã kết nối — Quick Panel điều khiển trực tiếp Wi-Fi, Bluetooth, Dữ liệu di động, Vị trí, NFC, Chế độ tối",
                "Sẵn sàng",
                GreenOk
            )
            ShizukuStatus.PERMISSION_REQUIRED -> Triple(
                "Dịch vụ Shizuku đang chạy nhưng chưa cấp quyền cho DeX Launcher",
                "Cấp quyền",
                AmberWarn
            )
            ShizukuStatus.NOT_RUNNING -> Triple(
                "Đã cài Shizuku nhưng dịch vụ chưa khởi động — nhấn để mở app Shizuku",
                "Chưa chạy",
                AmberWarn
            )
            ShizukuStatus.NOT_INSTALLED -> Triple(
                "Chưa cài Shizuku trên máy (tùy chọn nâng cao để bật/tắt Wi-Fi/BT/Data trực tiếp tại chỗ)",
                "Chưa cài",
                RedDanger
            )
        }

        SRow(
            title = "Shizuku (Điều khiển nhanh hệ thống & Tự bật Trợ năng)",
            sub = shizukuSub,
            onClick = { ShizukuBridge.requestPermission(ctx) },
            last = shizukuStatus != ShizukuStatus.READY
        ) {
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(shizukuColor.copy(alpha = 0.18f))
                    .border(1.dp, shizukuColor, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(shizukuBadge, color = shizukuColor, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        if (shizukuStatus == ShizukuStatus.READY) {
            SRow(
                title = "Tự bật Dịch vụ Trợ năng (qua Shizuku)",
                sub = "Cấp WRITE_SECURE_SETTINGS & kích hoạt ngay DexAccessibilityService (hữu ích khi nút Trợ năng bị chặn trên APK ngoài)",
                onClick = {
                    if (!autoEnablingAcc) {
                        scope.launch {
                            autoEnablingAcc = true
                            val (ok, msg) = ShizukuBridge.autoEnableAccessibility(ctx)
                            autoEnablingAcc = false
                            refreshTick++
                            Toast.makeText(ctx, if (ok) msg else "Lỗi: $msg", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                last = true
            ) {
                if (autoEnablingAcc) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Blue)
                } else {
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(Blue.copy(alpha = 0.2f))
                            .border(1.dp, Blue, CircleShape)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Tự bật", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    SCard {
        val (accSub, accBadge, accColor) = when (accStatus) {
            AccessibilityStatus.CONNECTED -> Triple(
                "Đã kết nối — Taskbar Tầng 1 và nút Đa nhiệm / Quay lại đang hoạt động",
                "Đã bật",
                GreenOk
            )
            AccessibilityStatus.ENABLED_NOT_CONNECTED -> Triple(
                "Đã bật trong Cài đặt nhưng hệ thống chưa kết nối — hãy TẮT rồi BẬT LẠI Dịch vụ Trợ năng",
                "Chưa kết nối",
                AmberWarn
            )
            AccessibilityStatus.DISABLED -> Triple(
                "Chưa bật — Trên Android 13+ nếu bị xám, mở Thông tin ứng dụng → ⋮ góc trên → Cho phép cài đặt bị hạn chế",
                "Cấp quyền",
                AmberWarn
            )
        }
        SRow(
            title = "Dịch vụ Trợ năng (Taskbar Tầng 1 & nút Quay lại / Đa nhiệm)",
            sub = accSub,
            onClick = { DexAccessibilityService.openAccessibilitySettings(ctx) }
        ) {
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(accColor.copy(alpha = 0.18f))
                    .border(1.dp, accColor, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(accBadge, color = accColor, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        PermRow(
            title = "Hiển thị trên ứng dụng khác (Overlay — Taskbar Tầng 2)",
            granted = hasOverlay,
            subOverride = if (hasOverlay) "Đã bật — hiển thị Taskbar nổi trên mọi app kể cả khi tắt Trợ năng" else "Chưa cấp — cần để bật Taskbar nổi Tầng 2",
            onAction = {
                runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            PermRow(
                title = "Quyền Thông báo (Giữ Taskbar nổi chạy nền ổn định)",
                granted = hasNotifications,
                onAction = {
                    runCatching { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                }
            )
        }

        PermRow(
            title = "Truy cập dữ liệu sử dụng (Usage Access)",
            granted = hasUsageStats,
            subOverride = if (hasUsageStats) "Đã cấp — đọc app gần đây & phát hiện app foreground cho Taskbar Tầng 2" else "Chưa cấp — cần cho App gần đây & Taskbar Tầng 2",
            onAction = {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        )

        PermRow(
            title = "Quyền Không làm phiền (DND & Chế độ Im lặng)",
            granted = hasDndPolicy,
            onAction = {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        )
        PermRow(
            title = "Ghi cài đặt hệ thống (Độ sáng & Tự xoay màn hình)",
            granted = hasWriteSettings,
            onAction = {
                runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        )
        PermRow(
            title = "Không giới hạn pin (Battery Optimization)",
            granted = hasBatteryOptIgnored,
            onAction = {
                runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.onFailure {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
        )
        SRow(
            title = "Đặt làm Trình khởi chạy (Launcher) mặc định",
            sub = "Nhấn để mở cài đặt Ứng dụng Màn hình chính",
            onClick = { runCatching { ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        )
        SRow(
            title = "Mở trang Thông tin & Cài đặt bị hạn chế",
            sub = "Bật Trợ năng cho file APK cài ngoài (Android 13+: menu ⋮ góc trên)",
            onClick = {
                runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            },
            last = true
        )
    }
}

@Composable
private fun PermRow(
    title: String,
    granted: Boolean,
    subOverride: String? = null,
    onAction: () -> Unit
) {
    SRow(
        title = title,
        sub = subOverride ?: if (granted) "Đã cấp quyền" else "Chưa cấp — nhấn để mở Cài đặt",
        onClick = onAction
    ) {
        Box(
            Modifier
                .clip(CircleShape)
                .background(if (granted) GreenOk.copy(alpha = 0.18f) else AmberWarn.copy(alpha = 0.18f))
                .border(1.dp, if (granted) GreenOk else AmberWarn, CircleShape)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = if (granted) "Đã bật" else "Cấp quyền",
                color = if (granted) GreenOk else AmberWarn,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun checkUsageStats(context: Context): Boolean {
    return try {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        mode == AppOpsManager.MODE_ALLOWED
    } catch (_: Exception) {
        false
    }
}

/* ───────── các dòng dùng lại được ───────── */
@Composable
private fun SCard(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(19.dp)).background(CardBg), content = content)

@Composable
fun SRow(
    title: String,
    sub: String? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    last: Boolean = false,
    trailing: @Composable () -> Unit = {}
) {
    Column(Modifier.alpha(if (enabled) 1f else 0.48f)) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (enabled && onClick != null) Modifier.clickable { onClick() } else Modifier)
                .padding(horizontal = 18.dp, vertical = 11.dp)
                .heightIn(min = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (sub != null) Text(sub, color = SubBlue, fontSize = 9.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            trailing()
        }
        if (!last) HorizontalDivider(color = Color(0xFF2A303C))
    }
}

@Composable
fun ToggleRow(
    vm: DexViewModel,
    title: String,
    key: String,
    sub: String? = null,
    enabled: Boolean = true,
    last: Boolean = false
) = SRow(title, sub, if (enabled) ({ vm.toggle(key) }) else null, enabled = enabled, last = last) {
    DexToggle(vm.flag(key), { vm.setFlag(key, it) }, enabled = enabled)
}

@Composable
fun SliderRow(
    vm: DexViewModel,
    title: String,
    key: String,
    enabled: Boolean = true,
    last: Boolean = false,
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f
) {
    Column(Modifier.alpha(if (enabled) 1f else 0.48f)) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
            Text(title, color = Color.White, fontSize = 12.sp)
            Slider(
                value = vm.int(key).toFloat().coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = { if (enabled) vm.setInt(key, it.toInt()) },
                enabled = enabled,
                valueRange = valueRange
            )
        }
        if (!last) HorizontalDivider(color = Color(0xFF2A303C))
    }
}
