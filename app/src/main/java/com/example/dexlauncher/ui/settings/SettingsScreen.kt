package com.example.dexlauncher.ui.settings

import android.app.Activity
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dexlauncher.DeXApplication
import com.example.dexlauncher.data.model.DeXWallpaperPreset
import com.example.dexlauncher.data.repository.LauncherSettings
import com.example.dexlauncher.data.repository.SettingsRepository
import com.example.dexlauncher.shizuku.ShizukuStatus
import com.example.dexlauncher.ui.standby.StandbyClockView
import com.example.dexlauncher.ui.wallpaper.WallpaperBackground
import com.example.dexlauncher.util.DesktopWindowHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

private val OneUiPageBg = Color(0xFFF2F2F5)
private val OneUiCardBg = Color(0xFFFFFFFF)
private val OneUiTextPrimary = Color(0xFF111111)
private val OneUiTextSecondary = Color(0xFF7A7A80)
private val OneUiDivider = Color(0x14000000)
private val OneUiAccent = Color(0xFF3E91FF)
private val OneUiSoftButton = Color(0xFFE4E6EC)

sealed class SettingsPage {
    object Main : SettingsPage()
    object Standby : SettingsPage()
    object Desktop : SettingsPage()
    object Wallpaper : SettingsPage()
    object Taskbar : SettingsPage()
    object Icons : SettingsPage()
    object Typography : SettingsPage()
    object Animations : SettingsPage()
    object HiddenApps : SettingsPage()
    object ShizukuBeta : SettingsPage()
    object Permissions : SettingsPage()
    object About : SettingsPage()
}

private data class SettingsMenuEntry(
    val page: SettingsPage,
    val icon: ImageVector,
    val iconBg: Color,
    val title: String,
    val desc: String
)

@Composable
fun SettingsScreen(
    settingsRepository: SettingsRepository,
    settings: LauncherSettings,
    initialPage: SettingsPage = SettingsPage.Main,
    onDismiss: () -> Unit
) {
    var currentPage by remember { mutableStateOf(initialPage) }
    var isSearching by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .pointerInput(Unit) {
                detectTapGestures { onDismiss() }
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.92f)
                .widthIn(max = 720.dp)
                .clip(RoundedCornerShape(28.dp))
                .pointerInput(Unit) {
                    detectTapGestures { /* Chặn chạm ra ngoài */ }
                },
            color = OneUiPageBg,
            tonalElevation = 12.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                // Top Header One UI: nhỏ gọn bên trái + nút tìm kiếm & xong bên phải
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (currentPage !is SettingsPage.Main) {
                            IconButton(
                                onClick = { currentPage = SettingsPage.Main },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Quay lại",
                                    tint = OneUiTextPrimary
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = when (currentPage) {
                                is SettingsPage.Main -> "Cài đặt"
                                is SettingsPage.Standby -> "Màn hình chờ"
                                is SettingsPage.Desktop -> "Màn hình chính"
                                is SettingsPage.Wallpaper -> "Hình nền"
                                is SettingsPage.Taskbar -> "Thanh tác vụ"
                                is SettingsPage.Icons -> "Biểu tượng"
                                is SettingsPage.Typography -> "Phông chữ & Đồng hồ"
                                is SettingsPage.Animations -> "Hiệu ứng chuyển động"
                                is SettingsPage.HiddenApps -> "Ứng dụng đã ẩn"
                                is SettingsPage.ShizukuBeta -> "Shizuku (BETA)"
                                is SettingsPage.Permissions -> "Bật / Cấp quyền"
                                is SettingsPage.About -> "Giới thiệu"
                            },
                            color = OneUiTextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (currentPage is SettingsPage.Main) {
                            IconButton(
                                onClick = {
                                    isSearching = !isSearching
                                    if (!isSearching) searchQuery = ""
                                },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSearching) Icons.Default.Close else Icons.Default.Search,
                                    contentDescription = "Tìm kiếm cài đặt",
                                    tint = OneUiTextPrimary
                                )
                            }

                            Surface(
                                onClick = {
                                    scope.launch { settingsRepository.resetToDefaults() }
                                },
                                shape = CircleShape,
                                color = OneUiSoftButton
                            ) {
                                Text(
                                    text = "Khôi phục",
                                    color = Color(0xFFD93025),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = onDismiss,
                            shape = CircleShape,
                            color = OneUiAccent
                        ) {
                            Text(
                                text = "Xong",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = isSearching && currentPage is SettingsPage.Main) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Tìm cài đặt...", color = OneUiTextSecondary, fontSize = 14.sp) },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = OneUiTextSecondary)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = OneUiCardBg,
                            unfocusedContainerColor = OneUiCardBg,
                            focusedTextColor = OneUiTextPrimary,
                            unfocusedTextColor = OneUiTextPrimary,
                            focusedBorderColor = OneUiAccent,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Box(modifier = Modifier.weight(1f)) {
                    when (currentPage) {
                        is SettingsPage.Main -> MainSettingsList(
                            settings = settings,
                            searchQuery = searchQuery,
                            onNavigate = {
                                isSearching = false
                                searchQuery = ""
                                currentPage = it
                            }
                        )
                        is SettingsPage.Standby -> StandbySettingsPage(settings = settings, settingsRepository = settingsRepository)
                        is SettingsPage.Desktop -> DesktopSettingsPage(settings = settings, settingsRepository = settingsRepository)
                        is SettingsPage.Wallpaper -> WallpaperSettingsPage(settings = settings, settingsRepository = settingsRepository)
                        is SettingsPage.Taskbar -> TaskbarSettingsPage(settings = settings, settingsRepository = settingsRepository)
                        is SettingsPage.Icons -> IconsSettingsPage(settings = settings, settingsRepository = settingsRepository)
                        is SettingsPage.Typography -> TypographySettingsPage(settings = settings, settingsRepository = settingsRepository)
                        is SettingsPage.Animations -> AnimationsSettingsPage(settings = settings, settingsRepository = settingsRepository)
                        is SettingsPage.HiddenApps -> HiddenAppsSettingsPage(settings = settings, settingsRepository = settingsRepository)
                        is SettingsPage.ShizukuBeta -> ShizukuSettingsPage()
                        is SettingsPage.Permissions -> PermissionsSettingsPage()
                        is SettingsPage.About -> AboutSettingsPage()
                    }
                }
            }
        }
    }
}

@Composable
fun MainSettingsList(
    settings: LauncherSettings,
    searchQuery: String = "",
    onNavigate: (SettingsPage) -> Unit
) {
    val context = LocalContext.current
    val displays = remember { DesktopWindowHelper.getDisplays(context) }

    val displayGroup = remember {
        listOf(
            SettingsMenuEntry(
                page = SettingsPage.Standby,
                icon = Icons.Default.Lock,
                iconBg = Color(0xFF00BFA5),
                title = "Màn hình chờ",
                desc = "Kiểu đồng hồ • Vị trí kéo thả • Màu sắc"
            ),
            SettingsMenuEntry(
                page = SettingsPage.Desktop,
                icon = Icons.Default.Home,
                iconBg = Color(0xFF7CB342),
                title = "Màn hình chính",
                desc = "Bố cục lưới • Cửa sổ nổi • Màn hình ngoài"
            ),
            SettingsMenuEntry(
                page = SettingsPage.Wallpaper,
                icon = Icons.Default.Wallpaper,
                iconBg = Color(0xFFE91E63),
                title = "Hình nền",
                desc = "Màn hình chính và chờ • Video • Tự đổi theo giờ"
            ),
            SettingsMenuEntry(
                page = SettingsPage.Icons,
                icon = Icons.Default.GridView,
                iconBg = Color(0xFF9C27B0),
                title = "Biểu tượng",
                desc = "Kích thước • Độ bo góc • Nhãn ứng dụng"
            )
        )
    }

    val systemGroup = remember {
        listOf(
            SettingsMenuEntry(
                page = SettingsPage.Taskbar,
                icon = Icons.Default.ViewCarousel,
                iconBg = Color(0xFF00ACC1),
                title = "Thanh tác vụ",
                desc = "Tự động ẩn • Ghim ứng dụng"
            ),
            SettingsMenuEntry(
                page = SettingsPage.Typography,
                icon = Icons.Default.TextFields,
                iconBg = OneUiAccent,
                title = "Phông chữ & Đồng hồ",
                desc = "Nhập phông .ttf/.otf • Kiểu chữ"
            ),
            SettingsMenuEntry(
                page = SettingsPage.Animations,
                icon = Icons.Default.Speed,
                iconBg = Color(0xFFFF9800),
                title = "Hiệu ứng chuyển động",
                desc = "Chế độ toàn màn hình ngang • Tốc độ"
            ),
            SettingsMenuEntry(
                page = SettingsPage.HiddenApps,
                icon = Icons.Default.VisibilityOff,
                iconBg = Color(0xFF26A69A),
                title = "Ứng dụng đã ẩn",
                desc = "Quản lý app ẩn trong ngăn ứng dụng"
            )
        )
    }

    val advancedGroup = remember {
        listOf(
            SettingsMenuEntry(
                page = SettingsPage.ShizukuBeta,
                icon = Icons.Default.Widgets,
                iconBg = Color(0xFF3B82F6),
                title = "Shizuku (BETA)",
                desc = "Đa cửa sổ Freeform • Chụp màn hình"
            ),
            SettingsMenuEntry(
                page = SettingsPage.Permissions,
                icon = Icons.Default.AdminPanelSettings,
                iconBg = Color(0xFF5C6BC0),
                title = "Bật / Cấp quyền",
                desc = "Hiển thị trên app khác • Usage Access • Pin • App Info"
            ),
            SettingsMenuEntry(
                page = SettingsPage.About,
                icon = Icons.Default.Info,
                iconBg = Color(0xFF78909C),
                title = "Giới thiệu",
                desc = "DeX Launcher v2.0 • Thông tin phiên bản"
            )
        )
    }

    val q = searchQuery.trim().lowercase()
    val filteredGroups = remember(q, displayGroup, systemGroup, advancedGroup) {
        listOf(displayGroup, systemGroup, advancedGroup)
            .map { group ->
                if (q.isEmpty()) group
                else group.filter {
                    it.title.lowercase().contains(q) || it.desc.lowercase().contains(q)
                }
            }
            .filter { it.isNotEmpty() }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Thẻ hồ sơ / trạng thái đầu trang giống Samsung One UI Settings (Ảnh 4)
        if (q.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = OneUiCardBg
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigate(SettingsPage.Desktop) }
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DeX Launcher",
                                color = OneUiTextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${if (settings.launchInFreeform) "Cửa sổ nổi" else "Toàn màn hình"} • ${displays.size} màn hình",
                                color = OneUiTextSecondary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFD0D3DA)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }
        }

        items(filteredGroups) { group ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = OneUiCardBg
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    group.forEachIndexed { index, entry ->
                        SettingsItem(
                            icon = entry.icon,
                            iconBg = entry.iconBg,
                            title = entry.title,
                            desc = entry.desc,
                            onClick = { onNavigate(entry.page) }
                        )
                        if (index < group.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 68.dp, end = 18.dp),
                                thickness = 0.8.dp,
                                color = OneUiDivider
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(6.dp)) }
    }
}

@Composable
fun SettingsCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = OneUiCardBg
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                color = OneUiAccent,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            content()
        }
    }
}

@Composable
fun SettingsItem(
    icon: ImageVector,
    iconBg: Color,
    title: String,
    desc: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(iconBg, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = OneUiTextPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = desc,
                color = OneUiTextSecondary,
                fontSize = 12.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun OneUiSwitchSettingRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = OneUiTextPrimary,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = OneUiAccent,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFFD0D3DA),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun oneUiSliderColors() = SliderDefaults.colors(
    thumbColor = OneUiAccent,
    activeTrackColor = OneUiAccent,
    inactiveTrackColor = Color(0xFFE0E2E8)
)

@Composable
fun StandbySettingsPage(
    settings: LauncherSettings,
    settingsRepository: SettingsRepository
) {
    val scope = rememberCoroutineScope()
    var clockScale by remember(settings.clockScale) { mutableFloatStateOf(settings.clockScale) }
    var clockOffsetX by remember(settings.clockOffsetX) { mutableFloatStateOf(settings.clockOffsetX) }
    var clockOffsetY by remember(settings.clockOffsetY) { mutableFloatStateOf(settings.clockOffsetY) }
    var clockColor by remember(settings.clockColor) { mutableIntStateOf(settings.clockColor) }
    var clockOpacity by remember(settings.clockOpacity) { mutableFloatStateOf(settings.clockOpacity) }
    var clockBlur by remember(settings.clockBlur) { mutableFloatStateOf(settings.clockBlur) }
    var clockWeight by remember(settings.clockWeight) { mutableIntStateOf(settings.clockWeight) }
    var clockLetterSpacing by remember(settings.clockLetterSpacing) { mutableFloatStateOf(settings.clockLetterSpacing) }
    var clockShadow by remember(settings.clockShadow) { mutableStateOf(settings.clockShadow) }
    var is24H by remember(settings.clockIs24H) { mutableStateOf(settings.clockIs24H) }
    var showDate by remember(settings.clockShowDate) { mutableStateOf(settings.clockShowDate) }
    var showSwipeUp by remember(settings.clockShowSwipeUp) { mutableStateOf(settings.clockShowSwipeUp) }
    var clockAlignment by remember(settings.clockAlignment) { mutableStateOf(settings.clockAlignment) }

    var saveTrigger by remember { mutableIntStateOf(0) }

    fun scheduleSave() {
        saveTrigger++
    }

    fun saveImmediately() {
        scope.launch {
            settingsRepository.updateClockCustomization(
                settings.clockFont,
                settings.clockFontPath,
                clockColor,
                clockScale,
                clockOffsetX,
                clockOffsetY,
                clockOpacity,
                clockBlur,
                clockWeight,
                clockLetterSpacing,
                clockShadow,
                is24H,
                showDate,
                showSwipeUp,
                clockAlignment,
                settings.clockStyle,
                settings.clockColorMode
            )
        }
    }

    LaunchedEffect(saveTrigger) {
        if (saveTrigger > 0) {
            delay(300L)
            settingsRepository.updateClockCustomization(
                settings.clockFont,
                settings.clockFontPath,
                clockColor,
                clockScale,
                clockOffsetX,
                clockOffsetY,
                clockOpacity,
                clockBlur,
                clockWeight,
                clockLetterSpacing,
                clockShadow,
                is24H,
                showDate,
                showSwipeUp,
                clockAlignment,
                settings.clockStyle,
                settings.clockColorMode
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val maxPreviewHeight = maxHeight * 0.55f

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SettingsCard(title = "Xem trước (Kéo di chuyển • Chụm đổi cỡ)") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = maxPreviewHeight)
                            .aspectRatio(16f / 9f, matchHeightConstraintsFirst = false)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.Black)
                            .pointerInput(Unit) {
                                detectTransformGestures(panZoomLock = false) { _, pan, zoom, _ ->
                                    if (zoom != 1f) {
                                        clockScale = (clockScale * zoom).coerceIn(0.4f, 3.0f)
                                    }
                                    if (pan != Offset.Zero) {
                                        val previewW = size.width.toFloat()
                                        val previewH = size.height.toFloat()
                                        if (previewW > 0 && previewH > 0) {
                                            val rawX = (clockOffsetX + (pan.x / previewW)).coerceIn(0.05f, 0.95f)
                                            val rawY = (clockOffsetY + (pan.y / previewH)).coerceIn(0.05f, 0.95f)
                                            clockOffsetX = if (abs(rawX - 0.5f) < 0.035f) 0.5f else rawX
                                            clockOffsetY = if (abs(rawY - 0.5f) < 0.035f) 0.5f else rawY
                                        }
                                    }
                                    scheduleSave()
                                }
                            }
                    ) {
                        val previewSettings = settings.copy(
                            clockScale = clockScale,
                            clockOffsetX = clockOffsetX,
                            clockOffsetY = clockOffsetY,
                            clockColor = clockColor,
                            clockOpacity = clockOpacity,
                            clockBlur = clockBlur,
                            clockWeight = clockWeight,
                            clockLetterSpacing = clockLetterSpacing,
                            clockShadow = clockShadow,
                            clockIs24H = is24H,
                            clockShowDate = showDate,
                            clockShowSwipeUp = showSwipeUp,
                            clockAlignment = clockAlignment
                        )

                        WallpaperBackground(
                            wallpaperUri = settings.standbyWallpaperUri,
                            wallpaperType = settings.standbyWallpaperType,
                            dim = settings.wallpaperDim,
                            blur = settings.wallpaperBlur
                        )

                        val isCenterHoriz = abs(clockOffsetX - 0.5f) < 0.01f
                        val isCenterVert = abs(clockOffsetY - 0.5f) < 0.01f

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (isCenterHoriz) {
                                drawLine(
                                    color = OneUiAccent.copy(alpha = 0.8f),
                                    start = Offset(size.width * 0.5f, 0f),
                                    end = Offset(size.width * 0.5f, size.height),
                                    strokeWidth = 1.5.dp.toPx()
                                )
                            }
                            if (isCenterVert) {
                                drawLine(
                                    color = OneUiAccent.copy(alpha = 0.8f),
                                    start = Offset(0f, size.height * 0.5f),
                                    end = Offset(size.width, size.height * 0.5f),
                                    strokeWidth = 1.5.dp.toPx()
                                )
                            }
                        }

                        StandbyClockView(
                            settings = previewSettings,
                            onClick = {}
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                clockOffsetX = 0.5f
                                clockOffsetY = 0.4f
                                clockScale = 1.0f
                                saveImmediately()
                            },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color(0xFFD0D3DA))
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = OneUiTextPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Đặt lại vị trí", color = OneUiTextPrimary, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("left" to "Trái", "center" to "Giữa", "right" to "Phải").forEach { (key, label) ->
                                val selected = clockAlignment == key
                                Surface(
                                    onClick = {
                                        clockAlignment = key
                                        saveImmediately()
                                    },
                                    shape = CircleShape,
                                    color = if (selected) OneUiAccent else OneUiSoftButton
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) Color.White else OneUiTextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                SettingsCard(title = "Màu sắc đồng hồ") {
                    ComposeColorPicker(
                        selectedColor = clockColor,
                        onColorChanged = { newColor ->
                            clockColor = newColor
                            scheduleSave()
                        }
                    )
                }
            }

            item {
                SettingsCard(title = "Tùy chỉnh hiển thị") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OneUiSwitchSettingRow("Định dạng 24 giờ", is24H) {
                            is24H = it
                            saveImmediately()
                        }
                        OneUiSwitchSettingRow("Hiển thị ngày tháng", showDate) {
                            showDate = it
                            saveImmediately()
                        }
                        OneUiSwitchSettingRow("Gợi ý 'Vuốt lên để mở'", showSwipeUp) {
                            showSwipeUp = it
                            saveImmediately()
                        }
                        OneUiSwitchSettingRow("Bóng đổ chữ (Shadow)", clockShadow) {
                            clockShadow = it
                            saveImmediately()
                        }

                        HorizontalDivider(color = OneUiDivider)

                        Text("Kích thước đồng hồ (${String.format("%.2f", clockScale)}x)", color = OneUiTextSecondary, fontSize = 13.sp)
                        Slider(
                            value = clockScale,
                            onValueChange = { clockScale = it },
                            onValueChangeFinished = { saveImmediately() },
                            valueRange = 0.4f..3.0f,
                            colors = oneUiSliderColors()
                        )

                        Text("Độ đậm phông chữ ($clockWeight)", color = OneUiTextSecondary, fontSize = 13.sp)
                        Slider(
                            value = clockWeight.toFloat(),
                            onValueChange = { clockWeight = it.toInt() },
                            onValueChangeFinished = { saveImmediately() },
                            valueRange = 100f..900f,
                            steps = 7,
                            colors = oneUiSliderColors()
                        )

                        Text("Khoảng cách chữ (${String.format("%.1f", clockLetterSpacing)}sp)", color = OneUiTextSecondary, fontSize = 13.sp)
                        Slider(
                            value = clockLetterSpacing,
                            onValueChange = { clockLetterSpacing = it },
                            onValueChangeFinished = { saveImmediately() },
                            valueRange = -2f..10f,
                            colors = oneUiSliderColors()
                        )

                        Text("Độ trong suốt (${(clockOpacity * 100).toInt()}%)", color = OneUiTextSecondary, fontSize = 13.sp)
                        Slider(
                            value = clockOpacity,
                            onValueChange = { clockOpacity = it },
                            onValueChangeFinished = { saveImmediately() },
                            valueRange = 0.1f..1.0f,
                            colors = oneUiSliderColors()
                        )

                        Text("Độ mờ chữ Blur (${String.format("%.1f", clockBlur)}dp)", color = OneUiTextSecondary, fontSize = 13.sp)
                        Slider(
                            value = clockBlur,
                            onValueChange = { clockBlur = it },
                            onValueChangeFinished = { saveImmediately() },
                            valueRange = 0f..15f,
                            colors = oneUiSliderColors()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ComposeColorPicker(
    selectedColor: Int,
    onColorChanged: (Int) -> Unit,
    isDarkTheme: Boolean = false
) {
    val labelColor = if (isDarkTheme) Color.White.copy(alpha = 0.72f) else OneUiTextSecondary
    val primaryColor = if (isDarkTheme) Color.White else OneUiTextPrimary
    val borderColor = if (isDarkTheme) Color.White.copy(alpha = 0.2f) else Color(0xFFD0D3DA)

    val initialHsv = remember {
        val array = FloatArray(3)
        android.graphics.Color.colorToHSV(selectedColor, array)
        array
    }

    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    var alpha by remember {
        mutableFloatStateOf(((selectedColor ushr 24) and 0xFF) / 255f)
    }

    var hexText by remember {
        mutableStateOf(String.format("#%08X", selectedColor))
    }

    var lastEmittedColor by remember { mutableIntStateOf(selectedColor) }
    val currentOnColorChanged by rememberUpdatedState(onColorChanged)

    LaunchedEffect(selectedColor) {
        if (selectedColor != lastEmittedColor) {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(selectedColor, hsv)
            if (hsv[1] > 0.01f && hsv[2] > 0.01f) {
                hue = hsv[0]
            }
            sat = hsv[1]
            value = hsv[2]
            alpha = ((selectedColor ushr 24) and 0xFF) / 255f
            hexText = String.format("#%08X", selectedColor)
            lastEmittedColor = selectedColor
        }
    }

    fun applyColor(newHue: Float, newSat: Float, newVal: Float, newAlpha: Float) {
        hue = newHue
        sat = newSat
        value = newVal
        alpha = newAlpha
        val rgb = android.graphics.Color.HSVToColor((newAlpha * 255).toInt(), floatArrayOf(newHue, newSat, newVal))
        hexText = String.format("#%08X", rgb)
        lastEmittedColor = rgb
        currentOnColorChanged(rgb)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val presetColors = remember {
            listOf(
                0xFFFFFFFF.toInt(),
                0xFF3E91FF.toInt(),
                0xFF00B0FF.toInt(),
                0xFF00897B.toInt(),
                0xFF69F0AE.toInt(),
                0xFFFFD700.toInt(),
                0xFFFF9800.toInt(),
                0xFFFF5252.toInt(),
                0xFFE040FB.toInt(),
                0xFFB0BEC5.toInt(),
                0xFF212121.toInt()
            )
        }

        Text("Bảng màu gợi ý", color = labelColor, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(presetColors) { colorInt ->
                val isSelected = selectedColor == colorInt
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(colorInt))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) OneUiAccent else borderColor,
                            shape = CircleShape
                        )
                        .clickable {
                            val newHsv = FloatArray(3)
                            android.graphics.Color.colorToHSV(colorInt, newHsv)
                            val a = ((colorInt ushr 24) and 0xFF) / 255f
                            val chosenHue = if (newHsv[1] > 0.01f && newHsv[2] > 0.01f) newHsv[0] else hue
                            applyColor(chosenHue, newHsv[1], newHsv[2], a)
                        }
                )
            }
        }

        Text("Độ bão hòa & Độ sáng", color = labelColor, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val pureHueColor = remember(hue) {
            Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .clip(RoundedCornerShape(16.dp))
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val s = (offset.x / size.width).coerceIn(0f, 1f)
                            val v = (1f - (offset.y / size.height)).coerceIn(0f, 1f)
                            applyColor(hue, s, v, alpha)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val s = (change.position.x / size.width).coerceIn(0f, 1f)
                            val v = (1f - (change.position.y / size.height)).coerceIn(0f, 1f)
                            applyColor(hue, s, v, alpha)
                        }
                    )
                }
        ) {
            val widthPx = constraints.maxWidth.toFloat()
            val heightPx = constraints.maxHeight.toFloat()

            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(color = pureHueColor)
                drawRect(brush = Brush.horizontalGradient(listOf(Color.White, Color.Transparent)))
                drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                val thumbX = sat * widthPx
                val thumbY = (1f - value) * heightPx
                drawCircle(color = Color.White, radius = 8.dp.toPx(), center = Offset(thumbX, thumbY))
                drawCircle(color = Color.Black, radius = 6.dp.toPx(), center = Offset(thumbX, thumbY))
            }
        }

        Text("Tông màu (${hue.toInt()}°)", color = labelColor, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                    )
                )
                .border(1.dp, borderColor, CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val h = ((offset.x / size.width).coerceIn(0f, 1f) * 360f)
                            applyColor(h, sat, value, alpha)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val h = ((change.position.x / size.width).coerceIn(0f, 1f) * 360f)
                            applyColor(h, sat, value, alpha)
                        }
                    )
                }
        )

        Text("Độ đậm (${(alpha * 100).toInt()}%)", color = labelColor, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val opaqueColor = remember(hue, sat, value) {
            Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(listOf(opaqueColor.copy(alpha = 0f), opaqueColor.copy(alpha = 1f)))
                )
                .border(1.dp, borderColor, CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val a = (offset.x / size.width).coerceIn(0.05f, 1f)
                            applyColor(hue, sat, value, a)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val a = (change.position.x / size.width).coerceIn(0.05f, 1f)
                            applyColor(hue, sat, value, a)
                        }
                    )
                }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color(selectedColor))
                    .border(2.dp, borderColor, CircleShape)
            )

            OutlinedTextField(
                value = hexText,
                onValueChange = { hexText = it },
                label = { Text("Mã HEX", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = primaryColor,
                    unfocusedTextColor = primaryColor,
                    focusedBorderColor = OneUiAccent,
                    unfocusedBorderColor = borderColor
                )
            )

            Button(
                onClick = {
                    try {
                        val parsed = android.graphics.Color.parseColor(hexText.trim())
                        val newHsv = FloatArray(3)
                        android.graphics.Color.colorToHSV(parsed, newHsv)
                        val a = ((parsed ushr 24) and 0xFF) / 255f
                        val chosenHue = if (newHsv[1] > 0.01f && newHsv[2] > 0.01f) newHsv[0] else hue
                        applyColor(chosenHue, newHsv[1], newHsv[2], a)
                    } catch (_: Exception) {}
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = OneUiAccent)
            ) {
                Text("Áp dụng", color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun DesktopSettingsPage(
    settings: LauncherSettings,
    settingsRepository: SettingsRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val displays = remember { DesktopWindowHelper.getDisplays(context) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SettingsCard(title = "Bố cục Màn hình chính") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("grid" to "Lưới (Grid)", "freeform" to "Tự do (Freeform)").forEach { (mode, label) ->
                        val selected = settings.desktopLayoutMode == mode
                        Button(
                            onClick = { scope.launch { settingsRepository.updateDesktopLayoutMode(mode) } },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) OneUiAccent else OneUiSoftButton,
                                contentColor = if (selected) Color.White else OneUiTextPrimary
                            )
                        ) {
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        item {
            SettingsCard(title = "Chế độ mở ứng dụng mặc định") {
                Text(
                    "Chọn chế độ khởi chạy ứng dụng mặc định từ Desktop, Ngăn ứng dụng và Thanh tác vụ:",
                    color = OneUiTextSecondary,
                    fontSize = 12.5.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        true to "Cửa sổ nổi (Mặc định)",
                        false to "Toàn màn hình"
                    ).forEach { (isFreeform, label) ->
                        val selected = settings.launchInFreeform == isFreeform
                        Surface(
                            onClick = {
                                scope.launch { settingsRepository.updateLaunchInFreeform(isFreeform) }
                            },
                            shape = CircleShape,
                            color = if (selected) OneUiAccent else OneUiSoftButton,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = label,
                                color = if (selected) Color.White else OneUiTextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
                Text(
                    "Chế độ Cửa sổ nổi mở ứng dụng theo dạng cửa sổ tự do phong cách DeX (Android 10+ / Shizuku).",
                    color = OneUiTextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        if (displays.isNotEmpty()) {
            item {
                SettingsCard(title = "Màn hình đầu ra mặc định") {
                    displays.forEachIndexed { idx, disp ->
                        val selected = disp.displayId == settings.targetDisplayId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch { settingsRepository.updateTargetDisplayId(disp.displayId) }
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(disp.name, color = OneUiTextPrimary, fontWeight = FontWeight.Medium)
                                Text("ID ${disp.displayId} • ${disp.width}×${disp.height}", color = OneUiTextSecondary, fontSize = 12.sp)
                            }
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    scope.launch { settingsRepository.updateTargetDisplayId(disp.displayId) }
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = OneUiAccent)
                            )
                        }
                        if (idx < displays.lastIndex) {
                            HorizontalDivider(color = OneUiDivider)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WallpaperSettingsPage(
    settings: LauncherSettings,
    settingsRepository: SettingsRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val desktopWallpaperLauncher = rememberLauncherForActivityResult(contract = ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val type = if (context.contentResolver.getType(it)?.startsWith("video") == true) "video" else "image"
                scope.launch { settingsRepository.updateDesktopWallpaper(it.toString(), type) }
            } catch (_: Exception) {}
        }
    }

    val standbyWallpaperLauncher = rememberLauncherForActivityResult(contract = ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val type = if (context.contentResolver.getType(it)?.startsWith("video") == true) "video" else "image"
                scope.launch { settingsRepository.updateStandbyWallpaper(it.toString(), type) }
            } catch (_: Exception) {}
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SettingsCard(title = "Hình nền Động theo giờ") {
                val isDynamic = settings.desktopWallpaperType == "dynamic_time"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            "Tự động đổi theo giờ trong ngày",
                            color = OneUiTextPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Bình minh (Sáng) • Biển ngọc (Trưa) • Hoàng hôn (Chiều) • Cyber (Đêm)",
                            color = OneUiTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = isDynamic,
                        onCheckedChange = { checked ->
                            scope.launch {
                                if (checked) {
                                    settingsRepository.updateDesktopWallpaper("", "dynamic_time")
                                } else {
                                    settingsRepository.updateDesktopWallpaper(DeXWallpaperPreset.NEBULA_PURPLE.id, "preset")
                                }
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = OneUiAccent,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color(0xFFD0D3DA),
                            uncheckedBorderColor = Color.Transparent
                        )
                    )
                }
            }
        }

        item {
            SettingsCard(title = "Bộ sưu tập Hình nền DeX Preset") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    items(DeXWallpaperPreset.entries) { preset ->
                        val isSelected = settings.desktopWallpaperType == "preset" && settings.desktopWallpaperUri == preset.id
                        Card(
                            modifier = Modifier
                                .width(126.dp)
                                .height(88.dp)
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) OneUiAccent else OneUiDivider,
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable {
                                    scope.launch {
                                        settingsRepository.updateDesktopWallpaper(preset.id, "preset")
                                    }
                                },
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val brush = Brush.linearGradient(
                                        listOf(preset.topColor, preset.midColor, preset.bottomColor)
                                    )
                                    drawRect(brush = brush)
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.BottomCenter)
                                        .background(Color(0x99000000))
                                        .padding(4.dp)
                                ) {
                                    Text(
                                        text = preset.title,
                                        color = Color.White,
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            SettingsCard(title = "Hình nền Tùy chỉnh Desktop (Ảnh / Video)") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { desktopWallpaperLauncher.launch(arrayOf("image/*", "video/*")) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = OneUiAccent)
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Chọn Ảnh / Video", color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { scope.launch { settingsRepository.updateDesktopWallpaper(DeXWallpaperPreset.NEBULA_PURPLE.id, "preset") } },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color(0xFFD0D3DA))
                    ) {
                        Text("Mặc định", color = OneUiTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (settings.desktopWallpaperType == "video") {
                    Text("Đang dùng hình nền video lặp lại liên tục", color = OneUiAccent, fontSize = 12.sp)
                }
            }
        }

        item {
            SettingsCard(title = "Hình nền Màn hình chờ (Standby)") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { standbyWallpaperLauncher.launch(arrayOf("image/*", "video/*")) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = OneUiAccent)
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Chọn Ảnh / Video", color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { scope.launch { settingsRepository.updateStandbyWallpaper("", "preset") } },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color(0xFFD0D3DA))
                    ) {
                        Text("Mặc định", color = OneUiTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        item {
            SettingsCard(title = "Hiệu ứng nền (Làm tối & Blur)") {
                Text("Độ tối nền (${(settings.wallpaperDim * 100).toInt()}%)", color = OneUiTextPrimary, fontSize = 14.sp)
                Slider(
                    value = settings.wallpaperDim,
                    onValueChange = { scope.launch { settingsRepository.updateWallpaperDim(it) } },
                    valueRange = 0f..0.6f,
                    colors = oneUiSliderColors()
                )

                Text("Độ mờ Blur nền (${settings.wallpaperBlur.toInt()}dp)", color = OneUiTextPrimary, fontSize = 14.sp)
                Slider(
                    value = settings.wallpaperBlur,
                    onValueChange = { scope.launch { settingsRepository.updateWallpaperBlur(it) } },
                    valueRange = 0f..25f,
                    colors = oneUiSliderColors()
                )
            }
        }
    }
}

@Composable
fun TaskbarSettingsPage(
    settings: LauncherSettings,
    settingsRepository: SettingsRepository
) {
    val scope = rememberCoroutineScope()
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SettingsCard(title = "Tác vụ & Taskbar") {
                OneUiSwitchSettingRow("Tự động ẩn Thanh tác vụ", settings.taskbarAutoHide) {
                    scope.launch { settingsRepository.updateTaskbarAutoHide(it) }
                }
            }
        }
    }
}

@Composable
fun IconsSettingsPage(
    settings: LauncherSettings,
    settingsRepository: SettingsRepository
) {
    val scope = rememberCoroutineScope()
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SettingsCard(title = "Bố cục Màn hình chính") {
                Text("Chế độ bố cục:", color = OneUiTextSecondary, fontSize = 13.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("grid" to "Lưới chia ô", "freeform" to "Tự do (Freeform)").forEach { (key, label) ->
                        val selected = if (key == "freeform") settings.desktopLayoutMode == "freeform" else settings.desktopLayoutMode != "freeform"
                        Surface(
                            onClick = { scope.launch { settingsRepository.updateDesktopLayoutMode(key) } },
                            shape = CircleShape,
                            color = if (selected) OneUiAccent else OneUiSoftButton,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = label,
                                color = if (selected) Color.White else OneUiTextPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }
                    }
                }
                Text(
                    text = if (settings.desktopLayoutMode == "freeform")
                        "Chế độ tự do cho phép kéo thả biểu tượng đặt ở bất kỳ vị trí nào trên toàn màn hình."
                    else "Chế độ lưới chia đều các ô, tự động gióng hàng ngay ngắn.",
                    color = OneUiTextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        item {
            SettingsCard(title = "Kích thước & Kiểu dáng Icon") {
                Text("Kích thước Icon (${settings.iconSize}dp)", color = OneUiTextPrimary, fontSize = 14.sp)
                Slider(
                    value = settings.iconSize.toFloat(),
                    onValueChange = {
                        scope.launch { settingsRepository.updateIconSettings(it.toInt(), settings.iconLabelSize, settings.iconCornerRadius, settings.showLabels, settings.showShadow) }
                    },
                    valueRange = 40f..112f,
                    colors = oneUiSliderColors()
                )

                Text("Kích thước chữ nhãn (${settings.iconLabelSize}sp)", color = OneUiTextPrimary, fontSize = 14.sp)
                Slider(
                    value = settings.iconLabelSize.toFloat(),
                    onValueChange = {
                        scope.launch { settingsRepository.updateIconSettings(settings.iconSize, it.toInt(), settings.iconCornerRadius, settings.showLabels, settings.showShadow) }
                    },
                    valueRange = 10f..18f,
                    colors = oneUiSliderColors()
                )

                Text("Độ bo góc Icon (${settings.iconCornerRadius}dp)", color = OneUiTextPrimary, fontSize = 14.sp)
                Slider(
                    value = settings.iconCornerRadius.toFloat(),
                    onValueChange = {
                        scope.launch { settingsRepository.updateIconSettings(settings.iconSize, settings.iconLabelSize, it.toInt(), settings.showLabels, settings.showShadow) }
                    },
                    valueRange = 0f..28f,
                    colors = oneUiSliderColors()
                )

                HorizontalDivider(color = OneUiDivider)

                OneUiSwitchSettingRow("Hiển thị nhãn ứng dụng", settings.showLabels) {
                    scope.launch { settingsRepository.updateIconSettings(settings.iconSize, settings.iconLabelSize, settings.iconCornerRadius, it, settings.showShadow) }
                }

                OneUiSwitchSettingRow("Bóng đổ chữ nhãn (Shadow)", settings.showShadow) {
                    scope.launch { settingsRepository.updateIconSettings(settings.iconSize, settings.iconLabelSize, settings.iconCornerRadius, settings.showLabels, it) }
                }
            }
        }
    }
}

@Composable
fun TypographySettingsPage(
    settings: LauncherSettings,
    settingsRepository: SettingsRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fontName by remember { mutableStateOf(settings.clockFont) }
    var fontPath by remember { mutableStateOf(settings.clockFontPath) }

    val fontPickerLauncher = rememberLauncherForActivityResult(contract = ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val fontsDir = File(context.filesDir, "fonts").apply { mkdirs() }
                val destFile = File(fontsDir, "custom_font_${System.currentTimeMillis()}.ttf")
                context.contentResolver.openInputStream(it)?.use { input ->
                    FileOutputStream(destFile).use { output -> input.copyTo(output) }
                }
                fontPath = destFile.absolutePath
                fontName = destFile.name
                scope.launch {
                    settingsRepository.updateClockCustomization(
                        fontName, fontPath, settings.clockColor, settings.clockScale,
                        settings.clockOffsetX, settings.clockOffsetY, settings.clockOpacity,
                        settings.clockBlur, settings.clockWeight, settings.clockLetterSpacing,
                        settings.clockShadow, settings.clockIs24H, settings.clockShowDate,
                        settings.clockShowSwipeUp, settings.clockAlignment, settings.clockStyle, settings.clockColorMode
                    )
                }
            } catch (_: Exception) {}
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SettingsCard(title = "Phông chữ đồng hồ tùy chỉnh") {
                Text("Font hiện tại: $fontName", color = OneUiTextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { fontPickerLauncher.launch(arrayOf("font/ttf", "font/otf", "*/*")) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = OneUiAccent)
                    ) {
                        Text("Nhập font .ttf / .otf", color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (fontPath.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                fontPath = ""
                                fontName = "Default"
                                scope.launch {
                                    settingsRepository.updateClockCustomization(
                                        fontName, fontPath, settings.clockColor, settings.clockScale,
                                        settings.clockOffsetX, settings.clockOffsetY, settings.clockOpacity,
                                        settings.clockBlur, settings.clockWeight, settings.clockLetterSpacing,
                                        settings.clockShadow, settings.clockIs24H, settings.clockShowDate,
                                        settings.clockShowSwipeUp, settings.clockAlignment, settings.clockStyle, settings.clockColorMode
                                    )
                                }
                            },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color(0xFFD0D3DA))
                        ) {
                            Text("Xóa font tùy chỉnh", color = OneUiTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnimationsSettingsPage(
    settings: LauncherSettings,
    settingsRepository: SettingsRepository
) {
    val scope = rememberCoroutineScope()
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SettingsCard(title = "Hiệu ứng & Toàn màn hình") {
                OneUiSwitchSettingRow("Fullscreen Ngang (Ẩn Status/Nav Bar)", settings.fullscreenEnabled) {
                    scope.launch { settingsRepository.updateFullscreenEnabled(it) }
                }
            }
        }
    }
}

@Composable
fun HiddenAppsSettingsPage(
    settings: LauncherSettings,
    settingsRepository: SettingsRepository
) {
    val appRepository = DeXApplication.instance.appRepository
    val hiddenPackages by appRepository.hiddenPackages.collectAsState()
    val installedApps by appRepository.installedApps.collectAsState()
    val scope = rememberCoroutineScope()

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SettingsCard(title = "Danh sách ứng dụng đã ẩn (${hiddenPackages.size})") {
                if (hiddenPackages.isEmpty()) {
                    Text("Không có ứng dụng nào bị ẩn.", color = OneUiTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else {
                    hiddenPackages.forEachIndexed { idx, pkg ->
                        val label = installedApps.find { it.packageName == pkg }?.label ?: pkg
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(label, color = OneUiTextPrimary, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(pkg, color = OneUiTextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Surface(
                                onClick = {
                                    appRepository.unhideApp(pkg)
                                    scope.launch { appRepository.refreshApps() }
                                },
                                shape = CircleShape,
                                color = OneUiSoftButton
                            ) {
                                Text(
                                    text = "Hiện lại",
                                    color = OneUiTextPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                        if (idx < hiddenPackages.size - 1) {
                            HorizontalDivider(color = OneUiDivider)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShizukuSettingsPage() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuManager = DeXApplication.instance.shizukuManager
    val status by shizukuManager.status.collectAsState()
    var freeformEnableResult by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        shizukuManager.checkStatus()
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SettingsCard(title = "Trạng thái Shizuku (Không cần Root)") {
                val (statusLabel, statusColor) = when (val s = status) {
                    is ShizukuStatus.Connected -> "Đã kết nối Shizuku (UID ${s.uid}${if (s.isRoot) " • Root" else " • ADB Shell"})" to Color(0xFF16A34A)
                    is ShizukuStatus.PermissionNeeded -> "Shizuku đang chạy — Cần cấp quyền cho DeX Launcher" to Color(0xFFD97706)
                    is ShizukuStatus.NotRunning -> "Đã cài Shizuku nhưng dịch vụ chưa chạy" to Color(0xFFEA580C)
                    is ShizukuStatus.NotInstalled -> "Chưa cài đặt ứng dụng Shizuku" to Color(0xFFDC2626)
                }

                Text(text = statusLabel, color = statusColor, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                Text(
                    text = "Shizuku giúp mở cửa sổ Freeform chuẩn xác hơn, buộc dừng ứng dụng nền, chụp màn hình và bật hỗ trợ đa cửa sổ toàn hệ thống.",
                    color = OneUiTextSecondary,
                    fontSize = 12.5.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { shizukuManager.checkStatus() },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = OneUiAccent)
                    ) {
                        Text("Kiểm tra lại", color = Color.White, maxLines = 1)
                    }

                    when (status) {
                        is ShizukuStatus.PermissionNeeded -> {
                            Button(
                                onClick = {
                                    (context as? Activity)?.let { act ->
                                        shizukuManager.requestPermission(act)
                                    }
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                            ) {
                                Text("Cấp quyền Shizuku", color = Color.White, maxLines = 1)
                            }
                        }
                        is ShizukuStatus.NotRunning, is ShizukuStatus.NotInstalled -> {
                            OutlinedButton(
                                onClick = { shizukuManager.openShizukuApp() },
                                shape = CircleShape,
                                border = BorderStroke(1.dp, Color(0xFFD0D3DA))
                            ) {
                                Text(
                                    if (status is ShizukuStatus.NotInstalled) "Tải Shizuku" else "Mở Shizuku",
                                    color = OneUiTextPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                        is ShizukuStatus.Connected -> {}
                    }
                }

                if (status is ShizukuStatus.Connected) {
                    HorizontalDivider(color = OneUiDivider)
                    Button(
                        onClick = {
                            scope.launch {
                                val ok = DesktopWindowHelper.enableSystemFreeformViaShizuku(shizukuManager)
                                freeformEnableResult = if (ok) {
                                    "Đã bật enable_freeform_support & force_resizable_activities thành công!"
                                } else {
                                    "Không thể ghi cấu hình hệ thống."
                                }
                                Toast.makeText(context, freeformEnableResult, Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = OneUiAccent)
                    ) {
                        Icon(Icons.Default.Window, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Bật hỗ trợ cửa sổ Freeform toàn hệ thống", color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    if (freeformEnableResult != null) {
                        Text(freeformEnableResult!!, color = Color(0xFF16A34A), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

private fun hasUsageAccessPermission(context: Context): Boolean {
    return try {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        mode == AppOpsManager.MODE_ALLOWED
    } catch (_: Exception) {
        false
    }
}

private fun isIgnoringBatteryOpt(context: Context): Boolean {
    return try {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        pm.isIgnoringBatteryOptimizations(context.packageName)
    } catch (_: Exception) {
        false
    }
}

private fun isDefaultHomeLauncher(context: Context): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val res = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        res?.activityInfo?.packageName == context.packageName
    } catch (_: Exception) {
        false
    }
}

@Composable
fun PermissionsSettingsPage() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val clipboardManager = LocalClipboardManager.current
    val adbCommand = "adb shell pm grant com.example.dexlauncher android.permission.WRITE_SECURE_SETTINGS"

    var canDrawOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasUsageAccess by remember { mutableStateOf(hasUsageAccessPermission(context)) }
    var canWriteSettings by remember { mutableStateOf(Settings.System.canWrite(context)) }
    var ignoringBattery by remember { mutableStateOf(isIgnoringBatteryOpt(context)) }
    var isDefaultHome by remember { mutableStateOf(isDefaultHomeLauncher(context)) }

    fun refreshPermissions() {
        canDrawOverlay = Settings.canDrawOverlays(context)
        hasUsageAccess = hasUsageAccessPermission(context)
        canWriteSettings = Settings.System.canWrite(context)
        ignoringBattery = isIgnoringBatteryOpt(context)
        isDefaultHome = isDefaultHomeLauncher(context)
        if (canDrawOverlay) {
            DeXApplication.instance.syncTaskbarOverlayService()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val grantedCount = listOf(canDrawOverlay, hasUsageAccess, canWriteSettings, ignoringBattery, isDefaultHome).count { it }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SettingsCard(title = "Bật / Cấp quyền hệ thống ($grantedCount/5 đã bật)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Cấp đủ các quyền bên dưới để Taskbar luôn nổi trên ứng dụng toàn màn hình và điều khiển độ sáng, xoay màn hình.",
                        color = OneUiTextSecondary,
                        fontSize = 12.5.sp,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    OutlinedButton(
                        onClick = { refreshPermissions() },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color(0xFFD0D3DA))
                    ) {
                        Text("Kiểm tra", color = OneUiTextPrimary, fontSize = 12.sp)
                    }
                }

                HorizontalDivider(color = OneUiDivider)

                PermissionActionRow(
                    title = "Hiển thị trên ứng dụng khác",
                    desc = "Giữ thanh Taskbar dưới đáy luôn hiện kể cả khi mở ứng dụng toàn màn hình.",
                    granted = canDrawOverlay,
                    onClick = {
                        try {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            try {
                                context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (_: Exception) {}
                        }
                    }
                )

                HorizontalDivider(color = OneUiDivider)

                PermissionActionRow(
                    title = "Truy cập dữ liệu sử dụng (Usage Access)",
                    desc = "Nhận diện ứng dụng đang mở để hiển thị chấm trạng thái trên Taskbar.",
                    granted = hasUsageAccess,
                    onClick = {
                        try {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: Exception) {}
                    }
                )

                HorizontalDivider(color = OneUiDivider)

                PermissionActionRow(
                    title = "Thay đổi cài đặt hệ thống (Write Settings)",
                    desc = "Chỉnh trực tiếp độ sáng màn hình và bật/tắt tự động xoay trong Quick Panel.",
                    granted = canWriteSettings,
                    onClick = {
                        try {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                Uri.parse("package:${context.packageName}")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            try {
                                context.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (_: Exception) {}
                        }
                    }
                )

                HorizontalDivider(color = OneUiDivider)

                PermissionActionRow(
                    title = "Không tối ưu hóa pin (Chạy nền)",
                    desc = "Giữ dịch vụ thanh Taskbar và màn hình chờ không bị hệ thống tắt ngầm.",
                    granted = ignoringBattery,
                    onClick = {
                        try {
                            val intent = Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:${context.packageName}")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            try {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (_: Exception) {}
                        }
                    }
                )

                HorizontalDivider(color = OneUiDivider)

                PermissionActionRow(
                    title = "Đặt làm Màn hình chính mặc định",
                    desc = "Nhấn nút Home hệ thống để quay về DeX Launcher nhanh chóng.",
                    granted = isDefaultHome,
                    onClick = {
                        try {
                            context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: Exception) {}
                    }
                )

                HorizontalDivider(color = OneUiDivider)

                Button(
                    onClick = { DesktopWindowHelper.openAppInfo(context, context.packageName) },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = OneUiAccent)
                ) {
                    Icon(Icons.Default.SettingsApplications, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mở trang Thông tin & Quyền ứng dụng", color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        item {
            SettingsCard(title = "Lệnh ADB nâng cao (Tùy chọn)") {
                Text("Cấp quyền WRITE_SECURE_SETTINGS qua ADB:", color = OneUiTextSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF2F3F7)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = adbCommand,
                            color = Color(0xFF1E293B),
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(adbCommand))
                                Toast.makeText(context, "Đã sao chép lệnh ADB", Toast.LENGTH_SHORT).show()
                            },
                            shape = CircleShape,
                            color = OneUiAccent
                        ) {
                            Text(
                                text = "Sao chép",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionActionRow(
    title: String,
    desc: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    color = OneUiTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Surface(
                    shape = CircleShape,
                    color = if (granted) Color(0x1F16A34A) else Color(0x1FEA580C)
                ) {
                    Text(
                        text = if (granted) "Đã bật" else "Chưa bật",
                        color = if (granted) Color(0xFF15803D) else Color(0xFFC2410C),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = desc,
                color = OneUiTextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }

        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (granted) OneUiSoftButton else OneUiAccent
        ) {
            Text(
                text = if (granted) "Kiểm tra" else "Bật quyền",
                color = if (granted) OneUiTextPrimary else Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
fun AboutSettingsPage() {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SettingsCard(title = "Thông tin phiên bản") {
                Text("DeX Launcher Pro", color = OneUiTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Phiên bản: 2.0.0 (Android 10+ Optimized)", color = OneUiTextSecondary, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Giao diện Samsung DeX & One UI hiện đại.", color = OneUiTextSecondary, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
