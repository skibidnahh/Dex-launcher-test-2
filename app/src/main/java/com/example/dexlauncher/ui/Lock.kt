package com.example.dexlauncher.ui

import android.graphics.Typeface
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dexlauncher.DexViewModel
import com.example.dexlauncher.Screen
import kotlinx.coroutines.delay
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

val ClockColors = listOf(0xFFC9A8DE, 0xFFF3C6D2, 0xFF9EDCF7, 0xFFF8A9B8, 0xFFF6E27F, 0xFFA8E6A1, 0xFFFFFFFF).map { Color(it) }

internal fun resolveClockFont(fontPath: String): FontFamily {
    if (fontPath.isBlank()) return FontFamily.Default
    return runCatching {
        val f = File(fontPath)
        if (f.exists() && f.canRead()) FontFamily(Typeface.createFromFile(f)) else FontFamily.Default
    }.getOrDefault(FontFamily.Default)
}

private fun isValidFontFile(file: File): Boolean {
    if (!file.exists() || file.length() < 12) return false
    val header = ByteArray(4)
    val readOk = runCatching {
        file.inputStream().use { it.read(header) == 4 }
    }.getOrDefault(false)
    if (!readOk) return false
    val magic = ((header[0].toInt() and 0xFF) shl 24) or
        ((header[1].toInt() and 0xFF) shl 16) or
        ((header[2].toInt() and 0xFF) shl 8) or
        (header[3].toInt() and 0xFF)
    val isSfnt = magic == 0x00010000 ||
        magic == 0x4F54544F ||
        magic == 0x74727565 ||
        magic == 0x74746366
    if (!isSfnt) return false
    return runCatching {
        Typeface.createFromFile(file)
        true
    }.getOrDefault(false)
}

/* ───────── ĐỒNG HỒ (4 kiểu + Custom Font + Scale không giới hạn) ───────── */
@Composable
fun ClockBlock(
    style: Int,
    color: Color,
    weight: Int,
    showWx: Boolean,
    showDt: Boolean,
    scale: Float = 1f,
    fontPath: String = ""
) {
    val now by produceState(LocalDateTime.now()) { while (true) { value = LocalDateTime.now(); delay(1000) } }
    val h = now.hour; val m = now.minute; val h12 = if (h % 12 == 0) 12 else h % 12
    val date = now.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH))
    val fw = FontWeight(weight.coerceIn(100, 900))
    val fontFamily = remember(fontPath) { resolveClockFont(fontPath) }
    val info = if (showDt) date else ""

    // Scale vector fontSize tới 3.5x để nét sắc, phần vượt (tới 30x = 3000%) dùng graphicsLayer để tránh tràn bộ nhớ glyph
    val fontScale = scale.coerceIn(0.1f, 3.5f)
    val extraZoom = (scale / fontScale).coerceAtLeast(0.1f)

    Box(
        modifier = Modifier
            .wrapContentSize(unbounded = true)
            .graphicsLayer {
                scaleX = extraZoom
                scaleY = extraZoom
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when (style) {
                0 -> {
                    Text(
                        "%02d\n%02d".format(h, m),
                        color = color,
                        fontFamily = fontFamily,
                        fontWeight = fw,
                        fontSize = (140 * fontScale).sp,
                        lineHeight = (124 * fontScale).sp,
                        textAlign = TextAlign.Center,
                        letterSpacing = (-3 * fontScale).sp,
                        softWrap = false
                    )
                    Info(info, color, fontScale, fontFamily)
                }
                1 -> {
                    Text(
                        "$h12:%02d".format(m),
                        color = color,
                        fontFamily = fontFamily,
                        fontWeight = fw,
                        fontSize = (118 * fontScale).sp,
                        softWrap = false
                    )
                    Info(info, color, fontScale, fontFamily)
                }
                2 -> Text(
                    if (info.isNotBlank()) "$h12:%02d  $info".format(m) else "$h12:%02d".format(m),
                    color = color,
                    fontFamily = fontFamily,
                    fontWeight = fw,
                    fontSize = (30 * fontScale).sp,
                    softWrap = false
                )
                else -> Column(horizontalAlignment = Alignment.Start) {
                    Text(
                        "$h12:%02d".format(m),
                        color = color,
                        fontFamily = fontFamily,
                        fontWeight = fw,
                        fontSize = (84 * fontScale).sp,
                        softWrap = false
                    )
                    Info(info, color, fontScale, fontFamily)
                }
            }
            if (showWx) {
                Text(
                    "Thời tiết: chưa bật nguồn dữ liệu",
                    color = color.copy(alpha = 0.72f),
                    fontFamily = fontFamily,
                    fontSize = (13 * fontScale).sp,
                    softWrap = false,
                    modifier = Modifier.padding(top = (4 * fontScale).dp)
                )
            }
        }
    }
}

@Composable
private fun Info(t: String, c: Color, s: Float, fontFamily: FontFamily) {
    if (t.isNotBlank()) {
        Text(
            t,
            color = c,
            fontFamily = fontFamily,
            fontSize = (22 * s).sp,
            softWrap = false,
            modifier = Modifier.padding(top = (8 * s).dp)
        )
    }
}

/* ───────── MÀN KHOÁ: chạm vào bất kỳ đâu = mở khoá ngay tức thì ───────── */
@Composable
fun LockScreen(vm: DexViewModel) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { vm.screen = Screen.DESKTOP })
            }
    ) {
        val cwPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val chPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        LockWallpaper(
            wallpaperPath = vm.str("lock_wp_uri"),
            wallpaperType = vm.str("lock_wp_type"),
            preset = vm.int("lock_wallpaper_preset"),
            isActive = vm.isScreenActive
        )

        val col = ClockColors[vm.int("clock_col").coerceIn(0, ClockColors.lastIndex)]
        val scale = (vm.int("clock_scale").coerceIn(10, 3000)) / 100f
        val ox = (vm.int("clock_ox").coerceIn(0, 1000)) / 1000f
        val oy = (vm.int("clock_oy").coerceIn(0, 1000)) / 1000f
        var clockSize by remember { mutableStateOf(IntSize.Zero) }

        // WYSIWYG: giữ tâm đồng hồ tại (ox * cwPx, oy * chPx), không ép thu gọn khi đồng hồ lớn hơn màn hình
        Box(
            Modifier
                .wrapContentSize(unbounded = true)
                .onSizeChanged { clockSize = it }
                .offset {
                    IntOffset(
                        ((ox * cwPx) - clockSize.width / 2f).roundToInt(),
                        ((oy * chPx) - clockSize.height / 2f).roundToInt()
                    )
                }
        ) {
            ClockBlock(
                style = vm.int("clock_style"),
                color = col,
                weight = vm.int("clock_wt"),
                showWx = vm.flag("clock_wx"),
                showDt = vm.flag("clock_dt"),
                scale = scale,
                fontPath = vm.str("clock_font_path")
            )
        }

        if (vm.flag("lock_hint")) {
            Column(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.Lock, null, tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(24.dp))
                Spacer(Modifier.height(6.dp))
                Text("Chạm để mở khóa", color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp)
            }
        }
    }
}

/* ───────── CHỈNH SỬA ĐỒNG HỒ (WYSIWYG 100%, kéo 4 góc 10%..3000%, thu gọn bảng < / >) ───────── */
@Composable
fun LockEdit(vm: DexViewModel, onSystemBarsRehide: () -> Unit = {}) {
    val ctx = LocalContext.current
    var tab by remember { mutableStateOf(0) }
    var sheetCollapsed by remember { mutableStateOf(false) }

    fun finishEditing() {
        vm.flushSave()
        vm.screen = vm.editReturnScreen
        onSystemBarsRehide()
    }

    BackHandler { finishEditing() }

    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        onSystemBarsRehide()
        if (uri != null) {
            val mime = ctx.contentResolver.getType(uri) ?: ""
            val isVideo = mime.startsWith("video/")
            val ext = if (isVideo) "mp4" else "jpg"
            val saved = copyUriToInternalFile(ctx, uri, "wallpapers", "lock_wp_${System.currentTimeMillis()}.$ext")
            if (saved != null) {
                vm.setStr("lock_wp_type", if (isVideo) "video" else "image")
                vm.setStr("lock_wp_uri", saved.absolutePath)
                Toast.makeText(
                    ctx,
                    if (isVideo) "Đã đặt video nền lặp lại cho màn hình khóa" else "Đã đổi ảnh nền màn hình khóa",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        var rootOrigin by remember { mutableStateOf(Offset.Zero) }

        Box(Modifier.fillMaxSize().onGloballyPositioned { rootOrigin = it.positionInRoot() })

        LockWallpaper(
            wallpaperPath = vm.str("lock_wp_uri"),
            wallpaperType = vm.str("lock_wp_type"),
            preset = vm.int("lock_wallpaper_preset"),
            isActive = vm.isScreenActive
        )

        val col = ClockColors[vm.int("clock_col").coerceIn(0, ClockColors.lastIndex)]
        var draggingBody by remember { mutableStateOf(false) }
        var resizingCorner by remember { mutableStateOf(false) }
        var localOx by remember { mutableFloatStateOf(vm.int("clock_ox").coerceIn(0, 1000) / 1000f) }
        var localOy by remember { mutableFloatStateOf(vm.int("clock_oy").coerceIn(0, 1000) / 1000f) }
        var localScalePct by remember { mutableIntStateOf(vm.int("clock_scale").coerceIn(10, 3000)) }

        LaunchedEffect(vm.int("clock_ox"), vm.int("clock_oy"), vm.int("clock_scale")) {
            if (!draggingBody) {
                localOx = vm.int("clock_ox").coerceIn(0, 1000) / 1000f
                localOy = vm.int("clock_oy").coerceIn(0, 1000) / 1000f
            }
            if (!resizingCorner) {
                localScalePct = vm.int("clock_scale").coerceIn(10, 3000)
            }
        }

        val scale = localScalePct / 100f
        val fontScale = scale.coerceIn(0.1f, 3.5f)
        val extraZoom = (scale / fontScale).coerceAtLeast(0.1f)

        // Đường gióng căn giữa ngang khi kéo gần tâm
        if (abs(localOx - 0.5f) < 0.02f) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(1.dp)
                    .align(Alignment.Center)
                    .background(Color(0xAA4271E8))
            )
        }

        var clockBaseSize by remember { mutableStateOf(IntSize.Zero) }
        val centerInContainer = Offset(localOx * containerW, localOy * containerH)
        val visualW = (clockBaseSize.width * extraZoom).coerceAtLeast(48f)
        val visualH = (clockBaseSize.height * extraZoom).coerceAtLeast(48f)

        // Hiển thị đồng hồ y hệt LockScreen (WYSIWYG)
        Box(
            Modifier
                .wrapContentSize(unbounded = true)
                .onSizeChanged { clockBaseSize = it }
                .offset {
                    IntOffset(
                        (centerInContainer.x - clockBaseSize.width / 2f).roundToInt(),
                        (centerInContainer.y - clockBaseSize.height / 2f).roundToInt()
                    )
                }
        ) {
            ClockBlock(
                style = vm.int("clock_style"),
                color = col,
                weight = vm.int("clock_wt"),
                showWx = vm.flag("clock_wx"),
                showDt = vm.flag("clock_dt"),
                scale = scale,
                fontPath = vm.str("clock_font_path")
            )
        }

        // Khung chỉnh sửa & 4 tay nắm góc bao quanh kích thước hiển thị thật của đồng hồ (kéo thoải mái không giới hạn kích thước/vị trí)
        val currentCenter by rememberUpdatedState(centerInContainer)
        val currentScalePct by rememberUpdatedState(localScalePct)
        val padPx = 28f
        val frameW = (visualW + padPx * 2).roundToInt().coerceAtLeast(72)
        val frameH = (visualH + padPx * 2).roundToInt().coerceAtLeast(72)
        val frameLeft = (centerInContainer.x - frameW / 2f).roundToInt()
        val frameTop = (centerInContainer.y - frameH / 2f).roundToInt()

        Box(
            Modifier
                .offset { IntOffset(frameLeft, frameTop) }
                .size(
                    with(androidx.compose.ui.platform.LocalDensity.current) { frameW.toDp() },
                    with(androidx.compose.ui.platform.LocalDensity.current) { frameH.toDp() }
                )
                .pointerInput(containerW, containerH) {
                    detectDragGestures(
                        onDragStart = { draggingBody = true },
                        onDragEnd = {
                            draggingBody = false
                            vm.setInt("clock_ox", (localOx * 1000f).roundToInt())
                            vm.setInt("clock_oy", (localOy * 1000f).roundToInt())
                        },
                        onDragCancel = {
                            draggingBody = false
                            vm.setInt("clock_ox", (localOx * 1000f).roundToInt())
                            vm.setInt("clock_oy", (localOy * 1000f).roundToInt())
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        val rawX = (localOx + dragAmount.x / containerW).coerceIn(0.0f, 1.0f)
                        val rawY = (localOy + dragAmount.y / containerH).coerceIn(0.0f, 1.0f)
                        localOx = if (abs(rawX - 0.5f) < 0.02f) 0.5f else rawX
                        localOy = rawY
                    }
                }
                .drawBehind {
                    val r = CornerRadius(24.dp.toPx())
                    drawRoundRect(Color(0xB38D8A93), Offset.Zero, size, r, Stroke(2.dp.toPx()))
                    val l = 28.dp.toPx().coerceAtMost(size.minDimension * 0.28f)
                    val sw = 4.dp.toPx()
                    listOf(
                        Offset(0f, 0f) to (1 to 1),
                        Offset(size.width, 0f) to (-1 to 1),
                        Offset(0f, size.height) to (1 to -1),
                        Offset(size.width, size.height) to (-1 to -1)
                    ).forEach { (p, d) ->
                        drawLine(Color.White, p, Offset(p.x + d.first * l, p.y), sw, StrokeCap.Round)
                        drawLine(Color.White, p, Offset(p.x, p.y + d.second * l), sw, StrokeCap.Round)
                    }
                }
        ) {
            // 4 góc kéo giãn tỉ lệ theo khoảng cách từ tâm đồng hồ tới ngón tay (10% .. 3000%)
            val handleAlignments = listOf(
                Alignment.TopStart to Offset(-18f, -18f),
                Alignment.TopEnd to Offset(18f, -18f),
                Alignment.BottomStart to Offset(-18f, 18f),
                Alignment.BottomEnd to Offset(18f, 18f)
            )
            handleAlignments.forEach { (align, _) ->
                CornerDistanceResizeHandle(
                    modifier = Modifier.align(align),
                    clockCenterInRoot = rootOrigin + currentCenter,
                    currentScalePct = currentScalePct,
                    onScaleStart = { resizingCorner = true },
                    onScaleChange = { localScalePct = it },
                    onScaleCommit = {
                        resizingCorner = false
                        vm.setInt("clock_scale", localScalePct)
                    }
                )
            }
        }

        // Nhãn hiển thị % kích thước hiện tại khi đang kéo
        if (resizingCorner || draggingBody) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 34.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC11131C))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Text(
                    "Kích thước: $localScalePct%",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Pill("Hình nền", Modifier.align(Alignment.TopStart).padding(28.dp)) {
            wallpaperPicker.launch(arrayOf("image/*", "video/*"))
        }
        Pill("Hoàn tất", Modifier.align(Alignment.TopEnd).padding(28.dp)) {
            finishEditing()
        }

        // Bảng tùy chỉnh phía dưới có nút < / > để hạ xuống / kéo lên lại tại đúng 1 vị trí
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(if (sheetCollapsed) 0.42f else 0.78f)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Color(0xEB262629))
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(top = 10.dp, bottom = 10.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Nút < (thu gọn) / > (mở rộng) cố định ở góc trên trái của bảng
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF3A3A3E))
                        .clickable { sheetCollapsed = !sheetCollapsed },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (sheetCollapsed) {
                            Icons.AutoMirrored.Filled.KeyboardArrowRight
                        } else {
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft
                        },
                        contentDescription = if (sheetCollapsed) "Mở rộng bảng chỉnh sửa" else "Thu gọn bảng chỉnh sửa",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (sheetCollapsed) {
                    Text(
                        "Mở bảng chỉnh sửa ($localScalePct%)",
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { sheetCollapsed = false }
                            .padding(horizontal = 12.dp)
                    )
                } else {
                    Row(
                        Modifier.weight(1f).padding(start = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        listOf("Font & Màu", "Kiểu đồng hồ").forEachIndexed { i, t ->
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .background(if (tab == i) Color(0xFF3A3A3E) else Color.Transparent)
                                    .clickable { tab = i },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    t,
                                    color = if (tab == i) Color.White else Color(0xFFB0B0B6),
                                    fontSize = 15.sp,
                                    fontWeight = if (tab == i) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !sheetCollapsed,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column {
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF3C3C41)))
                    Row(Modifier.padding(horizontal = 22.dp, vertical = 16.dp)) {
                        if (tab == 0) FontTab(vm, Modifier.weight(1f), onSystemBarsRehide)
                        else StyleTab(vm, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CornerDistanceResizeHandle(
    modifier: Modifier = Modifier,
    clockCenterInRoot: Offset,
    currentScalePct: Int,
    onScaleStart: () -> Unit,
    onScaleChange: (Int) -> Unit,
    onScaleCommit: () -> Unit
) {
    val latestCenter by rememberUpdatedState(clockCenterInRoot)
    val latestScale by rememberUpdatedState(currentScalePct)
    var handleOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(40.dp)
            .onGloballyPositioned { handleOriginInRoot = it.positionInRoot() }
            .pointerInput(Unit) {
                var startScale = 100
                var startDist = 100f
                var fingerInRoot = Offset.Zero

                detectDragGestures(
                    onDragStart = { localOffset ->
                        onScaleStart()
                        startScale = latestScale
                        fingerInRoot = handleOriginInRoot + localOffset
                        startDist = (fingerInRoot - latestCenter).getDistance().coerceAtLeast(16f)
                    },
                    onDragEnd = { onScaleCommit() },
                    onDragCancel = { onScaleCommit() }
                ) { change, dragAmount ->
                    change.consume()
                    fingerInRoot += dragAmount
                    val curDist = (fingerInRoot - latestCenter).getDistance().coerceAtLeast(4f)
                    val ratio = curDist / startDist
                    val next = (startScale * ratio).roundToInt().coerceIn(10, 3000)
                    onScaleChange(next)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(Color(0xFF1A1E28))
                .border(2.dp, Color.White, CircleShape)
        )
    }
}

@Composable
private fun Pill(t: String, m: Modifier, onClick: () -> Unit) =
    Box(
        m.height(46.dp).clip(CircleShape).background(Color(0xC90E0D12)).clickable { onClick() }.padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(t, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }

@Composable
private fun FontTab(vm: DexViewModel, modifier: Modifier, onSystemBarsRehide: () -> Unit) {
    val ctx = LocalContext.current
    val customFontPath = vm.str("clock_font_path")
    val hasCustomFont = customFontPath.isNotBlank() && File(customFontPath).exists()
    val customFamily = remember(customFontPath) { resolveClockFont(customFontPath) }
    var localWt by remember { mutableIntStateOf(vm.int("clock_wt").coerceIn(300, 700)) }
    LaunchedEffect(vm.int("clock_wt")) { localWt = vm.int("clock_wt").coerceIn(300, 700) }

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        onSystemBarsRehide()
        if (uri != null) {
            val saved = copyUriToInternalFile(
                ctx,
                uri,
                "custom_fonts",
                "clock_font_${System.currentTimeMillis()}.ttf"
            )
            if (saved != null && isValidFontFile(saved)) {
                vm.setStr("clock_font_path", saved.absolutePath)
                Toast.makeText(ctx, "Đã áp dụng font tùy chỉnh", Toast.LENGTH_SHORT).show()
            } else {
                saved?.delete()
                Toast.makeText(ctx, "Vui lòng chọn file font .ttf hoặc .otf hợp lệ", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Row(modifier, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(300, 500, 700).forEach { w ->
                    val sel = !hasCustomFont && localWt == w
                    Box(
                        Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(if (sel) Color(0xFF4271E8) else Color(0xFF333336))
                            .clickable {
                                vm.setStr("clock_font_path", "")
                                localWt = w
                                vm.setInt("clock_wt", w)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (sel) Icon(Icons.Default.Check, null, tint = Color.White)
                        else Text("12", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight(w))
                    }
                }
                Box(
                    Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(if (hasCustomFont) Color(0xFF4271E8) else Color(0xFF333336))
                        .border(
                            width = if (hasCustomFont) 2.dp else 1.dp,
                            color = if (hasCustomFont) Color.White else Color(0x44FFFFFF),
                            shape = CircleShape
                        )
                        .clickable { fontPicker.launch(arrayOf("*/*")) },
                    contentAlignment = Alignment.Center
                ) {
                    if (hasCustomFont) {
                        Text(
                            "Aa",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontFamily = customFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Icon(Icons.Default.Add, contentDescription = "Custom font", tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (hasCustomFont) "Đang dùng Custom Font (chạm Aa để đổi)" else "Tùy chọn 4 (+): thêm font .ttf / .otf",
                    color = Color(0xFFB0B0B6),
                    fontSize = 11.sp
                )
                if (hasCustomFont) {
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF3A3A3E))
                            .clickable { vm.setStr("clock_font_path", "") }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                        Text("Mặc định", color = Color.White, fontSize = 10.sp)
                    }
                }
            }
            Slider(
                value = localWt.toFloat(),
                onValueChange = {
                    localWt = it.toInt()
                    vm.setInt("clock_wt", localWt, saveNow = false)
                },
                onValueChangeFinished = { vm.scheduleSave() },
                valueRange = 300f..700f
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Mảnh", color = Color(0xFFB0B0B6), fontSize = 11.sp)
                Text("Đậm", color = Color(0xFFB0B0B6), fontSize = 11.sp)
            }
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ClockColors.forEachIndexed { i, c ->
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(if (vm.int("clock_col") == i) 2.dp else 0.dp, Color.White, CircleShape)
                        .clickable { vm.setInt("clock_col", i) }
                )
            }
        }
    }
}

@Composable
private fun StyleTab(vm: DexViewModel, modifier: Modifier) = Row(modifier, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
    Row(Modifier.weight(1.3f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf("01\n07", "1:07", "1:07 Sat 7 Dec", "1:07\nSat").forEachIndexed { i, t ->
            val sel = vm.int("clock_style") == i
            Box(
                Modifier.size(82.dp).clip(RoundedCornerShape(24.dp))
                    .background(if (sel) Color(0xFF4271E8) else Color(0xFF333336))
                    .clickable { vm.setInt("clock_style", i) },
                contentAlignment = Alignment.Center
            ) {
                Text(t, color = Color.White, fontSize = if (i == 2) 9.sp else 20.sp, textAlign = TextAlign.Center, lineHeight = 20.sp)
            }
        }
    }
    Column(Modifier.weight(1f)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Hiển thị ngày trên đồng hồ", Modifier.weight(1f), color = Color.White, fontSize = 15.sp)
            DexToggle(vm.flag("clock_dt"), { vm.setFlag("clock_dt", it) }, onColor = Color(0xFF9AA3B8))
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Hiển thị thời tiết", color = Color.White.copy(alpha = 0.55f), fontSize = 15.sp)
                Text("Chưa có nguồn thời tiết thật", color = Color(0xFF9E9EA8), fontSize = 10.sp)
            }
            DexToggle(vm.flag("clock_wx"), { vm.setFlag("clock_wx", it) }, onColor = Color(0xFF9AA3B8))
        }
    }
}
