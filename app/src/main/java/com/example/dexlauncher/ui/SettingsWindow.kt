package com.example.dexlauncher.ui

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.dexlauncher.DexViewModel
import com.example.dexlauncher.FreeformLauncher
import com.example.dexlauncher.InstalledApps
import com.example.dexlauncher.Screen

private val CardBg = Color(0xFF141923)
private val Blue = Color(0xFF7BA3F7)
private val SubBlue = Color(0xFF8FB0FF)
private val GreenOk = Color(0xFF4ADE80)
private val AmberWarn = Color(0xFFFBBF24)

/** Cửa sổ "Samsung DeX" & Launcher Settings đầy đủ chức năng. */
@Composable
fun SettingsWindow(
    vm: DexViewModel,
    onClose: () -> Unit,
    initialPage: String = "main",
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    var page by remember { mutableStateOf(initialPage) }
    LaunchedEffect(initialPage) { page = initialPage }
    var maximized by remember { mutableStateOf(false) }

    val pageTitle = when (page) {
        "main" -> "Samsung DeX"
        "freeform" -> "Cửa sổ nổi & Màn hình"
        "wallpaper" -> "Hình nền Desktop & Màn hình khóa"
        "taskbar" -> "Thanh tác vụ (Taskbar)"
        "desktop" -> "Màn hình chính & Biểu tượng"
        "lock" -> "Màn hình chờ & Đồng hồ"
        "keyboard" -> "Bàn phím (Keyboard)"
        "mouse" -> "Chuột & Bàn di (Mouse and trackpad)"
        "display" -> "Hiển thị (Display)"
        "permissions" -> "Bật / Cấp quyền hệ thống"
        "hidden" -> "Ứng dụng đang ẩn"
        "guide" -> "Hướng dẫn sử dụng DeX Launcher"
        "about" -> "Giới thiệu Samsung DeX"
        else -> "Screen timeout for connected display"
    }

    BackHandler(page != "main") { page = "main" }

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
        // Thanh tiêu đề cửa sổ (không lặp lại tiêu đề thứ hai bên dưới)
        Row(
            Modifier.fillMaxWidth().height(40.dp).background(Color(0xFF0B0D12)).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (page != "main") {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Quay lại",
                    tint = Color(0xFFB5C9FF),
                    modifier = Modifier.size(20.dp).clickable { page = "main" }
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
                modifier = Modifier.padding(start = 18.dp).size(18.dp).clickable { onClose() }
            )
            Icon(
                Icons.Default.Close,
                contentDescription = "Đóng",
                tint = Color.White,
                modifier = Modifier.padding(start = 18.dp).size(18.dp).clickable { onClose() }
            )
        }

        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 14.dp)) {
            when (page) {
                "main" -> {
                    SCard {
                        SRow(
                            "Cửa sổ nổi & Màn hình",
                            if (vm.flag("launch_freeform")) "Open Android DeX: Tự mở Cửa sổ nổi" else "Đang bật: Toàn màn hình",
                            { page = "freeform" }
                        )
                        SRow("Wallpaper (Ảnh & Video nền)", "Tùy chỉnh ảnh, video lặp lại hoặc preset DeX", { page = "wallpaper" })
                        SRow("Font size", "Kích thước nhãn & chữ hệ thống", onClick = { page = "display" })
                        SRow("Screen zoom", "Thu phóng giao diện", onClick = { page = "display" })
                        SRow("Display resolution", vm.str("res"), { page = "display" })
                        SRow("Screen timeout for connected display", "After ${vm.str("to")} of inactivity.", { page = "timeout" })
                        ToggleRow(vm, "App icon badges", "badge", last = true)
                    }
                    SCard {
                        SRow("Taskbar", "Quản lý app ghim, app gần đây, tự ẩn & khóa thanh", { page = "taskbar" })
                        SRow("Màn hình chính & Biểu tượng", "Cỡ icon, hiện tên, app ẩn, đặt lại lưới", { page = "desktop" })
                        SRow("Màn hình chờ & Đồng hồ", "Chỉnh 4 góc đồng hồ, custom font & hiển thị khóa", { page = "lock" }, last = true)
                    }
                    SCard {
                        SRow("Keyboard", onClick = { page = "keyboard" })
                        SRow("Mouse and trackpad", onClick = { page = "mouse" }, last = true)
                    }
                    SCard {
                        SRow("Bật / Cấp quyền (Permissions)", "Overlay, Usage Access, Cài đặt hệ thống, Pin, Launcher mặc định", { page = "permissions" })
                        ToggleRow(
                            vm,
                            "Set default audio output",
                            "audio",
                            "Play sounds through the connected TV or monitor by default when Samsung DeX starts."
                        )
                        SRow("How to use Samsung DeX", onClick = { page = "guide" }, last = true)
                    }
                    SCard {
                        SRow("About Samsung DeX", onClick = { page = "about" })
                        SRow(
                            "Reset desktop layout",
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

                "wallpaper" -> WallpaperSettingsPage(vm, ctx)

                "taskbar" -> TaskbarSettingsPage(vm)

                "desktop" -> {
                    SCard {
                        SliderRow(vm, "Kích thước biểu tượng (${vm.int("icon_size")}dp)", "icon_size", valueRange = 30f..64f)
                        ToggleRow(vm, "Hiển thị tên ứng dụng trên Desktop", "show_labels")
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

                "hidden" -> HiddenAppsPage(vm)

                "lock" -> {
                    SCard {
                        SRow(
                            "Mở trình chỉnh sửa đồng hồ màn hình khóa",
                            "Kéo di chuyển, kéo giãn 4 góc và thêm Custom Font",
                            onClick = {
                                onClose()
                                vm.screen = Screen.EDIT
                            }
                        )
                        ToggleRow(vm, "Hiển thị thông tin thời tiết", "clock_wx")
                        ToggleRow(vm, "Hiển thị ngày tháng trên đồng hồ", "clock_dt", last = true)
                    }
                }

                "keyboard" -> {
                    SCard {
                        ToggleRow(vm, "Show on-screen keyboard", "kbd")
                        ToggleRow(vm, "Auto-capitalize", "cap")
                        ToggleRow(vm, "Key repeat", "rep")
                        ToggleRow(vm, "Show keyboard shortcuts", "short", last = true)
                    }
                }

                "mouse" -> {
                    SCard {
                        ToggleRow(vm, "Tap to click", "tap")
                        ToggleRow(vm, "Natural scrolling", "nat")
                        ToggleRow(vm, "Swap primary button", "swap")
                        ToggleRow(vm, "Show pointer trail", "trail", last = true)
                    }
                    SCard {
                        SliderRow(vm, "Pointer speed", "ps")
                        SliderRow(vm, "Scroll speed", "ss", last = true)
                    }
                }

                "display" -> {
                    SCard {
                        SliderRow(vm, "Font size", "fs")
                        SliderRow(vm, "Screen zoom", "zm", last = true)
                    }
                    SCard {
                        listOf("HD", "FHD", "WQHD").forEachIndexed { i, r -> RadioRow(vm, r, "res", last = i == 2) }
                    }
                }

                "permissions" -> PermissionsSettingsPage(ctx)

                "guide" -> {
                    SCard {
                        SRow("1. Chế độ Cửa sổ nổi (Freeform)", "Bật trong Cửa sổ nổi & Màn hình, hoặc nhấn giữ bất kỳ icon app nào để chọn Mở Freeform / Chia đôi / Toàn màn.", last = false)
                        SRow("2. Kéo thả Ngăn ứng dụng", "Nhấn giữ icon trong App Drawer rồi kéo ra thả vào lưới vô hình Desktop. Kéo icon xuống sát đáy Taskbar để gỡ.", last = false)
                        SRow("3. Tùy chỉnh màn hình khóa", "Ở màn hình khóa, nhấn giữ 5 giây ở bất kỳ đâu để mở trình sửa đồng hồ 4 góc & Custom Font.", last = true)
                    }
                }

                "about" -> {
                    SCard {
                        SRow("DeX Launcher", "Phiên bản 1.0 • Jetpack Compose + Open Android DeX Freeform")
                        SRow("Lưới Desktop", "14 × 7 (tự động hút ô trống gần nhất)")
                        SRow("Tình trạng Shizuku", if (FreeformLauncher.isShizukuInstalled(ctx)) "Đã cài đặt Shizuku" else "Chưa cài đặt (vẫn dùng Freeform chuẩn Android)", last = true)
                    }
                }

                else -> {
                    SCard {
                        listOf("1 minute", "5 minutes", "10 minutes", "30 minutes", "Never").forEachIndexed { i, r ->
                            RadioRow(vm, r, "to", last = i == 4)
                        }
                    }
                }
            }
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
                runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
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
private fun WallpaperSettingsPage(vm: DexViewModel, ctx: Context) {
    val deskImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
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
private fun TaskbarSettingsPage(vm: DexViewModel) {
    SCard {
        ToggleRow(vm, "Show app drawer button", "drawerBtn")
        ToggleRow(vm, "Show pinned apps", "pinned")
        ToggleRow(vm, "Show recent apps", "recents", "Cần cấp quyền Usage Access để đọc ứng dụng mở gần đây")
        ToggleRow(vm, "Auto-hide taskbar", "autohide")
        ToggleRow(vm, "Lock taskbar", "lockbar", last = true)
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
                SRow(
                    title = app.label,
                    sub = app.pkg,
                    onClick = { vm.unpinFromTaskbar(app.pkg) },
                    last = idx == pinnedApps.lastIndex
                ) {
                    Text("Gỡ", color = Color(0xFFF87171), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun HiddenAppsPage(vm: DexViewModel) {
    val allApps = remember(vm.apps) { vm.apps.filter { it.pkg != InstalledApps.SETTINGS_ID } }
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
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hasOverlay = remember(refreshTick) { Settings.canDrawOverlays(ctx) }
    val hasUsageStats = remember(refreshTick) { checkUsageStats(ctx) }
    val hasWriteSettings = remember(refreshTick) { Settings.System.canWrite(ctx) }
    val hasBatteryOptIgnored = remember(refreshTick) {
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true
    }

    SCard {
        PermRow(
            title = "Hiển thị trên ứng dụng khác (Overlay)",
            granted = hasOverlay,
            onAction = {
                runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
                }
            }
        )
        PermRow(
            title = "Truy cập dữ liệu sử dụng (Usage Access)",
            granted = hasUsageStats,
            onAction = {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
            }
        )
        PermRow(
            title = "Ghi cài đặt hệ thống (Write Settings)",
            granted = hasWriteSettings,
            onAction = {
                runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}")))
                }
            }
        )
        PermRow(
            title = "Không giới hạn pin (Battery Optimization)",
            granted = hasBatteryOptIgnored,
            onAction = {
                runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")))
                }.onFailure {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                }
            }
        )
        SRow(
            title = "Đặt làm Trình khởi chạy (Launcher) mặc định",
            sub = "Nhấn để mở cài đặt Ứng dụng Màn hình chính",
            onClick = { runCatching { ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) } }
        )
        SRow(
            title = "Mở trang Thông tin & Quyền ứng dụng",
            sub = "Quản lý toàn bộ quyền thủ công trong Cài đặt Android",
            onClick = {
                runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
                }
            },
            last = true
        )
    }
}

@Composable
private fun PermRow(title: String, granted: Boolean, onAction: () -> Unit) {
    SRow(
        title = title,
        sub = if (granted) "Đã cấp quyền" else "Chưa cấp — nhấn để mở Cài đặt",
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
fun SRow(title: String, sub: String? = null, onClick: (() -> Unit)? = null, last: Boolean = false, trailing: @Composable () -> Unit = {}) {
    Column {
        Row(
            Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { onClick() } else Modifier).padding(horizontal = 18.dp, vertical = 11.dp).heightIn(min = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (sub != null) Text(sub, color = SubBlue, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            trailing()
        }
        if (!last) HorizontalDivider(color = Color(0xFF2A303C))
    }
}

@Composable
fun ToggleRow(vm: DexViewModel, title: String, key: String, sub: String? = null, last: Boolean = false) =
    SRow(title, sub, { vm.toggle(key) }, last) { DexToggle(vm.flag(key), { vm.setFlag(key, it) }) }

@Composable
fun SliderRow(
    vm: DexViewModel,
    title: String,
    key: String,
    last: Boolean = false,
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f
) {
    Column {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
            Text(title, color = Color.White, fontSize = 12.sp)
            Slider(
                value = vm.int(key).toFloat().coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = { vm.setInt(key, it.toInt()) },
                valueRange = valueRange
            )
        }
        if (!last) HorizontalDivider(color = Color(0xFF2A303C))
    }
}

@Composable
fun RadioRow(vm: DexViewModel, title: String, key: String, last: Boolean = false) =
    SRow(title, null, { vm.setStr(key, title) }, last) {
        if (vm.str(key) == title) Icon(Icons.Default.Check, null, tint = Blue, modifier = Modifier.size(16.dp))
    }
