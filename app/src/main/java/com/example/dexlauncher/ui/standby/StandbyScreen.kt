package com.example.dexlauncher.ui.standby

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dexlauncher.data.repository.LauncherSettings
import com.example.dexlauncher.data.repository.SettingsRepository
import com.example.dexlauncher.service.StandbyStateManager
import com.example.dexlauncher.ui.settings.ComposeColorPicker
import com.example.dexlauncher.ui.wallpaper.WallpaperBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

private val OneUiBlue = Color(0xFF3E91FF)
private val OneUiPanelGlass = Color(0xE81B252E)
private val OneUiChipBg = Color(0x22FFFFFF)
private val OneUiPillGlass = Color(0x78282C34)

@Composable
fun StandbyScreen(
    settings: LauncherSettings,
    settingsRepository: SettingsRepository? = null,
    onOpenSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val offsetYAnimatable = remember { Animatable(0f) }

    var isEditMode by remember { mutableStateOf(false) }
    var activeTab by remember { mutableIntStateOf(0) } // 0: Font và màu, 1: Phong cách

    // Trạng thái giữ 5 giây để mở chế độ chỉnh sửa
    var isHoldingToEdit by remember { mutableStateOf(false) }
    var holdCompleted by remember { mutableStateOf(false) }
    var showQuickHint by remember { mutableStateOf(false) }

    // Trạng thái cục bộ khi chỉnh sửa
    var localOffsetX by remember(settings.clockOffsetX) { mutableFloatStateOf(settings.clockOffsetX) }
    var localOffsetY by remember(settings.clockOffsetY) { mutableFloatStateOf(settings.clockOffsetY) }
    var localScale by remember(settings.clockScale) { mutableFloatStateOf(settings.clockScale) }
    var localFont by remember(settings.clockFont) { mutableStateOf(settings.clockFont) }
    var localFontPath by remember(settings.clockFontPath) { mutableStateOf(settings.clockFontPath) }
    var localColor by remember(settings.clockColor) { mutableIntStateOf(settings.clockColor) }
    var localWeight by remember(settings.clockWeight) { mutableIntStateOf(settings.clockWeight) }
    var local24H by remember(settings.clockIs24H) { mutableStateOf(settings.clockIs24H) }
    var localShowDate by remember(settings.clockShowDate) { mutableStateOf(settings.clockShowDate) }
    var localShowSwipe by remember(settings.clockShowSwipeUp) { mutableStateOf(settings.clockShowSwipeUp) }
    var localShadow by remember(settings.clockShadow) { mutableStateOf(settings.clockShadow) }
    var localAlignment by remember(settings.clockAlignment) { mutableStateOf(settings.clockAlignment) }
    var localClockStyle by remember(settings.clockStyle) { mutableStateOf(settings.clockStyle) }
    var localColorMode by remember(settings.clockColorMode) { mutableStateOf(settings.clockColorMode) }

    var isColorPickerOpen by remember { mutableStateOf(false) }

    // Bộ chọn font chữ tùy chỉnh (.ttf / .otf)
    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val input = context.contentResolver.openInputStream(uri)
                    if (input != null) {
                        val dir = File(context.filesDir, "custom_fonts")
                        if (!dir.exists()) dir.mkdirs()
                        val fontFile = File(dir, "user_font_${System.currentTimeMillis()}.ttf")
                        FileOutputStream(fontFile).use { out -> input.copyTo(out) }
                        localFontPath = fontFile.absolutePath
                        localFont = "Custom"
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    // Bộ chọn hình nền màn hình chờ
    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null && settingsRepository != null) {
            coroutineScope.launch {
                settingsRepository.updateStandbyWallpaper(uri.toString(), "image")
            }
        }
    }

    fun saveChanges() {
        if (settingsRepository != null) {
            coroutineScope.launch {
                settingsRepository.updateClockCustomization(
                    font = localFont,
                    fontPath = localFontPath,
                    color = localColor,
                    scale = localScale,
                    offsetX = localOffsetX,
                    offsetY = localOffsetY,
                    opacity = settings.clockOpacity,
                    blur = settings.clockBlur,
                    weight = localWeight,
                    letterSpacing = settings.clockLetterSpacing,
                    shadow = localShadow,
                    is24H = local24H,
                    showDate = localShowDate,
                    showSwipeUp = localShowSwipe,
                    alignment = localAlignment,
                    clockStyle = localClockStyle,
                    clockColorMode = localColorMode
                )
            }
        }
        isEditMode = false
    }

    LaunchedEffect(Unit) {
        offsetYAnimatable.snapTo(0f)
    }

    LaunchedEffect(showQuickHint) {
        if (showQuickHint) {
            delay(2500L)
            showQuickHint = false
        }
    }

    val previewSettings = settings.copy(
        clockOffsetX = localOffsetX,
        clockOffsetY = localOffsetY,
        clockScale = localScale,
        clockFont = localFont,
        clockFontPath = localFontPath,
        clockColor = localColor,
        clockWeight = localWeight,
        clockIs24H = local24H,
        clockShowDate = localShowDate,
        clockShowSwipeUp = localShowSwipe,
        clockShadow = localShadow,
        clockAlignment = localAlignment,
        clockStyle = localClockStyle,
        clockColorMode = localColorMode
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val screenHeightPx = constraints.maxHeight.toFloat()
        val dismissThreshold = screenHeightPx * 0.22f

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!isEditMode) {
                        Modifier
                            // Giữ 5 giây để vào chế độ chỉnh sửa màn hình chờ (không hiện khung đếm ngược)
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    isHoldingToEdit = true
                                    holdCompleted = false

                                    val holdJob = coroutineScope.launch {
                                        delay(5000L)
                                        if (isHoldingToEdit) {
                                            holdCompleted = true
                                            isHoldingToEdit = false
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            isEditMode = true
                                        }
                                    }

                                    var dragDistance: Float
                                    var isPointerUp = false

                                    try {
                                        do {
                                            val event = awaitPointerEvent()
                                            val pointer = event.changes.firstOrNull { it.id == down.id }
                                            if (pointer == null || !pointer.pressed) {
                                                isPointerUp = true
                                                break
                                            }
                                            val diff = pointer.position - down.position
                                            dragDistance = abs(diff.y) + abs(diff.x)
                                            if (dragDistance > 25f) {
                                                isHoldingToEdit = false
                                                holdJob.cancel()
                                                break
                                            }
                                        } while (!isPointerUp && !isEditMode)
                                    } finally {
                                        if (isHoldingToEdit && !holdCompleted) {
                                            showQuickHint = true
                                        }
                                        isHoldingToEdit = false
                                        holdJob.cancel()
                                    }
                                }
                            }
                            // Vuốt dọc mở khóa
                            .pointerInput(screenHeightPx) {
                                detectVerticalDragGestures(
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        coroutineScope.launch {
                                            val newOffset = (offsetYAnimatable.value + dragAmount).coerceAtMost(0f)
                                            offsetYAnimatable.snapTo(newOffset)
                                        }
                                    },
                                    onDragEnd = {
                                        coroutineScope.launch {
                                            val currentOffset = offsetYAnimatable.value
                                            if (-currentOffset >= dismissThreshold) {
                                                offsetYAnimatable.animateTo(
                                                    targetValue = -screenHeightPx,
                                                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                                                )
                                                StandbyStateManager.isInStandby = false
                                            } else {
                                                offsetYAnimatable.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessLow
                                                    )
                                                )
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        coroutineScope.launch {
                                            offsetYAnimatable.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                    stiffness = Spring.StiffnessLow
                                                )
                                            )
                                        }
                                    }
                                )
                            }
                            .graphicsLayer {
                                translationY = offsetYAnimatable.value
                                val progress = ((-offsetYAnimatable.value) / screenHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                                alpha = 1f - (progress * 0.35f)
                            }
                    } else {
                        Modifier
                    }
                )
        ) {
            WallpaperBackground(
                wallpaperUri = settings.standbyWallpaperUri,
                wallpaperType = settings.standbyWallpaperType,
                dim = settings.wallpaperDim,
                blur = settings.wallpaperBlur
            )

            StandbyClockView(
                settings = previewSettings,
                isEditing = isEditMode,
                onPositionChanged = { newX, newY ->
                    localOffsetX = newX
                    localOffsetY = newY
                },
                onScaleChanged = { newScale ->
                    localScale = newScale
                },
                onClick = {
                    if (!isEditMode) {
                        showQuickHint = true
                    }
                }
            )

            // Gợi ý chạm nhanh
            AnimatedVisibility(
                visible = showQuickHint && !isEditMode && !isHoldingToEdit,
                enter = fadeIn() + slideInVertically(initialOffsetY = { -30 }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { -30 }),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 20.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xD91B252E),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TouchApp,
                            contentDescription = null,
                            tint = OneUiBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Nhấn giữ 5 giây để chỉnh sửa màn hình chờ",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Biểu tượng vân tay & gợi ý mở khóa ở đáy
            if (!isEditMode) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.1f))
                            .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    coroutineScope.launch {
                                        offsetYAnimatable.animateTo(
                                            targetValue = -screenHeightPx,
                                            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                                        )
                                        StandbyStateManager.isInStandby = false
                                    }
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = "Chạm để mở khóa",
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Text(
                        text = "Chạm hoặc vuốt lên để mở khóa",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            }

            // GIAO DIỆN CHỈNH SỬA MÀN HÌNH CHỜ PHONG CÁCH ONE UI (Ảnh 1 & Ảnh 2)
            if (isEditMode) {
                // Thanh trên cùng: Nút ảnh nền viên thuốc trái + Nút Hoàn tất viên thuốc phải
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { wallpaperPickerLauncher.launch("image/*") },
                        shape = CircleShape,
                        color = OneUiPillGlass,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = "Đổi hình nền",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = { saveChanges() },
                        shape = CircleShape,
                        color = OneUiPillGlass,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier.height(40.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        ) {
                            Text(
                                text = "Hoàn tất",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                // Tấm chỉnh sửa Dark Glass nổi cách mép & đáy màn hình (One UI)
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .widthIn(max = 480.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = OneUiPanelGlass,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    tonalElevation = 18.dp
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Hai Tab ngang bằng: "Font và màu" | "Phong cách"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val tabs = listOf(0 to "Font và màu", 1 to "Phong cách")
                            tabs.forEach { (idx, title) ->
                                val selected = activeTab == idx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(if (selected) Color.Black.copy(alpha = 0.24f) else Color.Transparent)
                                        .clickable { activeTab = idx }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = title,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.62f),
                                        fontSize = 14.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.10f), thickness = 1.dp)

                        when (activeTab) {
                            0 -> {
                                // TAB 0: FONT VÀ MÀU (Ảnh 2 + Ảnh 1)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    // Hàng font chữ hình tròn chứa "12"
                                    val fontOptions = listOf(
                                        "Default" to "12",
                                        "Condensed" to "12",
                                        "Serif" to "12",
                                        "SansSerif" to "12",
                                        "Monospace" to "12",
                                        "Cursive" to "12",
                                        "Bold" to "12"
                                    )

                                    LazyRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        items(fontOptions) { (fontKey, sampleText) ->
                                            val isSelected = if (fontKey == "Condensed") {
                                                localClockStyle.equals("condensed", ignoreCase = true) && localFontPath.isBlank()
                                            } else {
                                                localFont.equals(fontKey, ignoreCase = true) &&
                                                    !localClockStyle.equals("condensed", ignoreCase = true) &&
                                                    localFontPath.isBlank()
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .size(50.dp)
                                                    .clip(CircleShape)
                                                    .background(OneUiChipBg)
                                                    .border(
                                                        width = if (isSelected) 2.5.dp else 1.dp,
                                                        color = if (isSelected) OneUiBlue else Color.White.copy(alpha = 0.1f),
                                                        shape = CircleShape
                                                    )
                                                    .clickable {
                                                        localFontPath = ""
                                                        if (fontKey == "Condensed") {
                                                            localFont = "SansSerif"
                                                            localClockStyle = "condensed"
                                                        } else {
                                                            localFont = fontKey
                                                            if (localClockStyle.equals("condensed", ignoreCase = true)) {
                                                                localClockStyle = "standard"
                                                            }
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = sampleText,
                                                    color = Color.White,
                                                    fontSize = if (fontKey == "Condensed") 22.sp else 18.sp,
                                                    fontWeight = when (fontKey) {
                                                        "Bold" -> FontWeight.ExtraBold
                                                        "Condensed" -> FontWeight.Medium
                                                        else -> FontWeight.SemiBold
                                                    },
                                                    fontFamily = when (fontKey.lowercase()) {
                                                        "serif" -> FontFamily.Serif
                                                        "sansserif", "condensed" -> FontFamily.SansSerif
                                                        "monospace" -> FontFamily.Monospace
                                                        "cursive" -> FontFamily.Cursive
                                                        else -> FontFamily.Default
                                                    },
                                                    modifier = if (fontKey == "Condensed") {
                                                        Modifier.graphicsLayer {
                                                            scaleX = 0.72f
                                                            scaleY = 1.2f
                                                        }
                                                    } else Modifier
                                                )
                                            }
                                        }

                                        // Nút thêm font .ttf / .otf
                                        item {
                                            val isCustomSelected = localFont == "Custom" || localFontPath.isNotBlank()
                                            Box(
                                                modifier = Modifier
                                                    .size(50.dp)
                                                    .clip(CircleShape)
                                                    .background(OneUiChipBg)
                                                    .border(
                                                        width = if (isCustomSelected) 2.5.dp else 1.dp,
                                                        color = if (isCustomSelected) OneUiBlue else Color.White.copy(alpha = 0.25f),
                                                        shape = CircleShape
                                                    )
                                                    .clickable { fontPickerLauncher.launch("*/*") },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = "Thêm phông ngoài",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Thanh trượt độ đậm nét (Mỏng — In đậm)
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Slider(
                                            value = localWeight.toFloat(),
                                            onValueChange = { localWeight = it.toInt() },
                                            valueRange = 100f..900f,
                                            steps = 7,
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color(0xFF1F2730),
                                                activeTrackColor = Color.White.copy(alpha = 0.75f),
                                                inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                                                activeTickColor = Color.Transparent,
                                                inactiveTickColor = Color.Transparent
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Mỏng",
                                                color = Color.White.copy(alpha = 0.68f),
                                                fontSize = 12.sp
                                            )
                                            Text(
                                                text = "In đậm",
                                                color = Color.White.copy(alpha = 0.68f),
                                                fontSize = 12.sp
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 1.dp)

                                    // Hàng chấm tròn màu sắc (A Tự động, pastel presets, dấu tick trắng, bánh xe màu)
                                    val isGradientActive = localColorMode == "auto_gradient"
                                    val swatchPresets = remember {
                                        listOf(
                                            0xFFF1F8CD.toInt(), // Kem nhạt
                                            0xFFFFD4B8.toInt(), // Cam đào pastel
                                            0xFFF6C8DD.toInt(), // Hồng phấn
                                            0xFFFF6E6E.toInt(), // San hô One UI
                                            0xFFC7C8FF.toInt(), // Tím pastel
                                            0xFFB5F2EA.toInt(), // Ngọc pastel
                                            0xFFFFFFFF.toInt(), // Trắng
                                            0xFF181A1F.toInt(), // Đen mực
                                            0xFF3E91FF.toInt()  // Xanh One UI
                                        )
                                    }

                                    LazyRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Nút Tự động ("A")
                                        item {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF1A2855))
                                                    .border(
                                                        width = if (isGradientActive) 2.5.dp else 1.dp,
                                                        color = if (isGradientActive) OneUiBlue else Color.White.copy(alpha = 0.25f),
                                                        shape = CircleShape
                                                    )
                                                    .clickable { localColorMode = "auto_gradient" },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "A",
                                                    color = Color.White,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        items(swatchPresets) { colorInt ->
                                            val isSelected = !isGradientActive && localColor == colorInt
                                            val isLightSwatch = Color(colorInt).let { c ->
                                                (0.299f * c.red + 0.587f * c.green + 0.114f * c.blue) > 0.72f
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(colorInt))
                                                    .border(
                                                        width = if (isSelected) 2.dp else 1.dp,
                                                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.22f),
                                                        shape = CircleShape
                                                    )
                                                    .clickable {
                                                        localColorMode = "solid"
                                                        localColor = colorInt
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = "Đã chọn",
                                                        tint = if (isLightSwatch) Color(0xFF111111) else Color.White,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }

                                        // Nút bánh xe cầu vồng mở Color Picker tùy chọn
                                        item {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        Brush.sweepGradient(
                                                            listOf(
                                                                Color(0xFFFF3B30),
                                                                Color(0xFFFFCC00),
                                                                Color(0xFF34C759),
                                                                Color(0xFF00C7BE),
                                                                Color(0xFF3E91FF),
                                                                Color(0xFFAF52DE),
                                                                Color(0xFFFF3B30)
                                                            )
                                                        )
                                                    )
                                                    .border(1.5.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                                    .clickable { isColorPickerOpen = true }
                                            )
                                        }
                                    }
                                }
                            }

                            1 -> {
                                // TAB 1: PHONG CÁCH (Lưới 3 cột xem trước thật + tùy chọn bố cục)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 340.dp)
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Kiểu đồng hồ",
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )

                                    val clockStyles = listOf(
                                        "condensed",
                                        "standard",
                                        "stacked",
                                        "small",
                                        "analog"
                                    )

                                    // Lưới 3 cột thumbnail xem trước trực tiếp trên hình nền
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        clockStyles.chunked(3).forEach { rowStyles ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                rowStyles.forEach { styleKey ->
                                                    val selected = localClockStyle.equals(styleKey, ignoreCase = true)
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(88.dp)
                                                            .clip(RoundedCornerShape(18.dp))
                                                            .border(
                                                                width = if (selected) 2.5.dp else 1.dp,
                                                                color = if (selected) OneUiBlue else Color.White.copy(alpha = 0.16f),
                                                                shape = RoundedCornerShape(18.dp)
                                                            )
                                                            .clickable { localClockStyle = styleKey }
                                                    ) {
                                                        WallpaperBackground(
                                                            wallpaperUri = settings.standbyWallpaperUri,
                                                            wallpaperType = settings.standbyWallpaperType,
                                                            dim = settings.wallpaperDim,
                                                            blur = 0f
                                                        )
                                                        StandbyClockView(
                                                            settings = previewSettings.copy(clockStyle = styleKey),
                                                            isThumbnail = true
                                                        )
                                                    }
                                                }
                                                repeat(3 - rowStyles.size) {
                                                    Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 1.dp)

                                    // Thanh chỉnh cỡ & căn chỉnh gọn gàng
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Kích cỡ (${String.format("%.1f", localScale)}x)",
                                            color = Color.White.copy(alpha = 0.85f),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf("left" to "Trái", "center" to "Giữa", "right" to "Phải").forEach { (alignKey, alignLabel) ->
                                                val isAlignSel = localAlignment == alignKey
                                                Surface(
                                                    onClick = { localAlignment = alignKey },
                                                    shape = CircleShape,
                                                    color = if (isAlignSel) OneUiBlue else OneUiChipBg
                                                ) {
                                                    Text(
                                                        text = alignLabel,
                                                        color = Color.White,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = if (isAlignSel) FontWeight.SemiBold else FontWeight.Normal,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Slider(
                                        value = localScale,
                                        onValueChange = { localScale = it },
                                        valueRange = 0.4f..2.6f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = Color.White,
                                            activeTrackColor = OneUiBlue,
                                            inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                                        )
                                    )

                                    OneUiSwitchRow("Định dạng 24 giờ", local24H) { local24H = it }
                                    OneUiSwitchRow("Hiển thị ngày tháng", localShowDate) { localShowDate = it }
                                    OneUiSwitchRow("Gợi ý 'Vuốt lên để mở khóa'", localShowSwipe) { localShowSwipe = it }
                                    OneUiSwitchRow("Bóng đổ chữ", localShadow) { localShadow = it }
                                }
                            }
                        }
                    }
                }

                if (isColorPickerOpen) {
                    AlertDialog(
                        onDismissRequest = { isColorPickerOpen = false },
                        containerColor = Color(0xFF1E2630),
                        titleContentColor = Color.White,
                        title = {
                            Text(
                                "Chọn màu sắc đồng hồ",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        text = {
                            ComposeColorPicker(
                                selectedColor = localColor,
                                onColorChanged = {
                                    localColor = it
                                    localColorMode = "solid"
                                },
                                isDarkTheme = true
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = { isColorPickerOpen = false },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = OneUiBlue)
                            ) {
                                Text("Xong", color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun OneUiSwitchRow(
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
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = OneUiBlue,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color.White.copy(alpha = 0.22f),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}
