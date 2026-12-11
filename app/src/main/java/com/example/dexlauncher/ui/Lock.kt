package com.example.dexlauncher.ui

import android.graphics.Typeface
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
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
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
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
    val isSfnt = magic == 0x00010000 || // TrueType
        magic == 0x4F54544F ||        // OTTO (OpenType)
        magic == 0x74727565 ||        // 'true'
        magic == 0x74746366           // 'ttcf'
    if (!isSfnt) return false
    return runCatching {
        Typeface.createFromFile(file)
        true
    }.getOrDefault(false)
}

/* ───────── ĐỒNG HỒ (4 kiểu + Custom Font + Scale) ───────── */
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
    val info = (if (showDt) date else "") + (if (showDt && showWx) "   " else "") + (if (showWx) "☁ 29°" else "")
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        when (style) {
            0 -> {
                Text(
                    "%02d\n%02d".format(h, m),
                    color = color,
                    fontFamily = fontFamily,
                    fontWeight = fw,
                    fontSize = (160 * scale).sp,
                    lineHeight = (138 * scale).sp,
                    textAlign = TextAlign.Center,
                    letterSpacing = (-3 * scale).sp
                )
                Info(info, color, scale, fontFamily)
            }
            1 -> {
                Text(
                    "$h12:%02d".format(m),
                    color = color,
                    fontFamily = fontFamily,
                    fontWeight = fw,
                    fontSize = (132 * scale).sp,
                    softWrap = false
                )
                Info(info, color, scale, fontFamily)
            }
            2 -> Text(
                "$h12:%02d  $info".format(m),
                color = color,
                fontFamily = fontFamily,
                fontWeight = fw,
                fontSize = (30 * scale).sp,
                softWrap = false
            )
            else -> Column(Modifier.width((280 * scale).dp)) {
                Text(
                    "$h12:%02d".format(m),
                    color = color,
                    fontFamily = fontFamily,
                    fontWeight = fw,
                    fontSize = (90 * scale).sp,
                    softWrap = false
                )
                Text(info, color = color, fontFamily = fontFamily, fontSize = (22 * scale).sp)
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
            fontSize = (24 * s).sp,
            modifier = Modifier.padding(top = (10 * s).dp)
        )
    }
}

/* ───────── MÀN KHOÁ: chạm = mở khoá, GIỮ 5 GIÂY ở bất kỳ đâu = vào chế độ chỉnh sửa ───────── */
@Composable
fun LockScreen(vm: DexViewModel) {
    var holding by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(holding) {
        if (holding) {
            delay(450)
            progress.snapTo(0.001f)
            progress.animateTo(1f, tween(4550, easing = LinearEasing))
        } else {
            progress.snapTo(0f)
        }
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                val t0 = System.currentTimeMillis()
                holding = true
                val up = withTimeoutOrNull(5000L) { waitForUpOrCancellation() }
                holding = false
                val dt = System.currentTimeMillis() - t0
                if (up == null && dt >= 4900) vm.screen = Screen.EDIT
                else if (up != null && dt < 450) vm.screen = Screen.DESKTOP
            }
        }
    ) {
        val cwPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val chPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        LockWallpaper(
            wallpaperPath = vm.str("lock_wp_uri"),
            wallpaperType = vm.str("lock_wp_type"),
            preset = vm.int("lock_wallpaper_preset")
        )
        val col = ClockColors[vm.int("clock_col").coerceIn(0, ClockColors.lastIndex)]
        val scale = (vm.int("clock_scale").coerceIn(40, 220)) / 100f
        val ox = (vm.int("clock_ox").coerceIn(80, 920)) / 1000f
        val oy = (vm.int("clock_oy").coerceIn(80, 820)) / 1000f
        var clockSize by remember { mutableStateOf(IntSize.Zero) }

        Box(
            Modifier
                .onSizeChanged { clockSize = it }
                .offset {
                    val maxX = (cwPx - clockSize.width).toInt().coerceAtLeast(0)
                    val maxY = (chPx - clockSize.height).toInt().coerceAtLeast(0)
                    IntOffset(
                        ((ox * cwPx) - clockSize.width / 2f).roundToInt().coerceIn(0, maxX),
                        ((oy * chPx) - clockSize.height / 2f).roundToInt().coerceIn(0, maxY)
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

        // Vòng mờ đếm ngược ở góc trên trái
        Box(Modifier.padding(44.dp).size(62.dp).alpha(if (progress.value > 0f) 0.65f else 0f)) {
            Canvas(Modifier.fillMaxSize()) {
                val st = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
                drawArc(Color(0x33FFFFFF), 0f, 360f, false, style = st)
                drawArc(Color(0xFFE7D0F5), -90f, 360f * progress.value, false, style = st)
            }
            Text(
                ceil(5 - (0.45f + progress.value * 4.55f)).toInt().coerceAtLeast(0).toString(),
                Modifier.align(Alignment.Center),
                color = Color.White,
                fontSize = 24.sp
            )
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 34.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Lock, null, tint = Color.White.copy(.65f), modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(8.dp))
            Text("Chạm để mở khóa · nhấn giữ 5 giây để chỉnh đồng hồ", color = Color.White.copy(.65f), fontSize = 14.sp)
        }
    }
}

/* ───────── CHỈNH SỬA ĐỒNG HỒ (kéo di chuyển + kéo giãn đủ 4 góc + tab Font/Style) ───────── */
@Composable
fun LockEdit(vm: DexViewModel) {
    val ctx = LocalContext.current
    var tab by remember { mutableStateOf(0) }

    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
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
        val editAreaH = (containerH * 0.56f).coerceAtLeast(240f)

        LockWallpaper(
            wallpaperPath = vm.str("lock_wp_uri"),
            wallpaperType = vm.str("lock_wp_type"),
            preset = vm.int("lock_wallpaper_preset")
        )

        val col = ClockColors[vm.int("clock_col").coerceIn(0, ClockColors.lastIndex)]
        val scalePct = vm.int("clock_scale").coerceIn(40, 220)
        val oxInt = vm.int("clock_ox").coerceIn(80, 920)
        val oyInt = vm.int("clock_oy").coerceIn(80, 760)
        val ox = oxInt / 1000f
        val oy = oyInt / 1000f
        val previewScale = (scalePct / 100f) * 0.62f

        // Đường gióng căn giữa nhẹ khi di chuyển gần tâm ngang
        if (abs(ox - 0.5f) < 0.02f) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(1.dp)
                    .align(Alignment.Center)
                    .background(Color(0xAA4271E8))
            )
        }

        val currentScalePct by rememberUpdatedState(scalePct)
        val currentOx by rememberUpdatedState(ox)
        val currentOy by rememberUpdatedState(oy)
        var frameSize by remember { mutableStateOf(IntSize.Zero) }

        Box(
            Modifier
                .onSizeChanged { frameSize = it }
                .offset {
                    val maxX = (containerW - frameSize.width).toInt().coerceAtLeast(0)
                    val maxY = (editAreaH - frameSize.height).toInt().coerceAtLeast(0)
                    IntOffset(
                        ((ox * containerW) - frameSize.width / 2f).roundToInt().coerceIn(0, maxX),
                        ((oy * containerH) - frameSize.height / 2f).roundToInt().coerceIn(0, maxY)
                    )
                }
                .pointerInput(containerW, containerH) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val rawX = (currentOx + dragAmount.x / containerW).coerceIn(0.10f, 0.90f)
                        val rawY = (currentOy + dragAmount.y / containerH).coerceIn(0.10f, 0.52f)
                        val snappedX = if (abs(rawX - 0.5f) < 0.02f) 0.5f else rawX
                        vm.setInt("clock_ox", (snappedX * 1000f).roundToInt())
                        vm.setInt("clock_oy", (rawY * 1000f).roundToInt())
                    }
                }
                .drawBehind {
                    val r = CornerRadius(26.dp.toPx())
                    drawRoundRect(Color(0xB38D8A93), Offset.Zero, size, r, Stroke(2.dp.toPx()))
                    val l = 34.dp.toPx().coerceAtMost(size.minDimension * 0.28f)
                    val sw = 4.5.dp.toPx()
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
                .padding(horizontal = 24.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            ClockBlock(
                style = vm.int("clock_style"),
                color = col,
                weight = vm.int("clock_wt"),
                showWx = vm.flag("clock_wx"),
                showDt = vm.flag("clock_dt"),
                scale = previewScale,
                fontPath = vm.str("clock_font_path")
            )

            // 4 góc kéo giãn đủ hướng (TopStart, TopEnd, BottomStart, BottomEnd)
            CornerResizeHandle(
                modifier = Modifier.align(Alignment.TopStart).offset(x = (-22).dp, y = (-16).dp),
                onDragDelta = { dx, dy ->
                    val delta = (-(dx + dy) * 0.35f).roundToInt()
                    vm.setInt("clock_scale", (currentScalePct + delta).coerceIn(40, 220))
                }
            )
            CornerResizeHandle(
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 22.dp, y = (-16).dp),
                onDragDelta = { dx, dy ->
                    val delta = ((dx - dy) * 0.35f).roundToInt()
                    vm.setInt("clock_scale", (currentScalePct + delta).coerceIn(40, 220))
                }
            )
            CornerResizeHandle(
                modifier = Modifier.align(Alignment.BottomStart).offset(x = (-22).dp, y = 16.dp),
                onDragDelta = { dx, dy ->
                    val delta = ((-dx + dy) * 0.35f).roundToInt()
                    vm.setInt("clock_scale", (currentScalePct + delta).coerceIn(40, 220))
                }
            )
            CornerResizeHandle(
                modifier = Modifier.align(Alignment.BottomEnd).offset(x = 22.dp, y = 16.dp),
                onDragDelta = { dx, dy ->
                    val delta = ((dx + dy) * 0.35f).roundToInt()
                    vm.setInt("clock_scale", (currentScalePct + delta).coerceIn(40, 220))
                }
            )
        }

        Pill("Wallpapers", Modifier.align(Alignment.TopStart).padding(36.dp)) {
            wallpaperPicker.launch(arrayOf("image/*", "video/*"))
        }
        Pill("Done", Modifier.align(Alignment.TopEnd).padding(36.dp)) {
            vm.screen = Screen.LOCK
        }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth(0.75f).heightIn(min = 330.dp)
                .clip(RoundedCornerShape(topStart = 33.dp, topEnd = 33.dp)).background(Color(0xFF262629)).padding(top = 14.dp)
        ) {
            Row(Modifier.padding(horizontal = 27.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf("Font and colour", "Style").forEachIndexed { i, t ->
                    Box(
                        Modifier.weight(1f).height(45.dp).clip(CircleShape)
                            .background(if (tab == i) Color(0xFF3A3A3E) else Color.Transparent).clickable { tab = i },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            t,
                            color = if (tab == i) Color.White else Color(0xFFB0B0B6),
                            fontSize = 19.sp,
                            fontWeight = if (tab == i) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF3C3C41)))
            Row(Modifier.padding(24.dp)) {
                if (tab == 0) FontTab(vm, Modifier.weight(1f)) else StyleTab(vm, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CornerResizeHandle(
    modifier: Modifier = Modifier,
    onDragDelta: (Float, Float) -> Unit
) {
    val latestOnDrag by rememberUpdatedState(onDragDelta)
    Box(
        modifier = modifier
            .size(36.dp)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    latestOnDrag(dragAmount.x, dragAmount.y)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(Color(0xFF1A1E28))
                .border(2.dp, Color.White, CircleShape)
        )
    }
}

@Composable
private fun Pill(t: String, m: Modifier, onClick: () -> Unit) =
    Box(
        m.height(51.dp).clip(CircleShape).background(Color(0xC90E0D12)).clickable { onClick() }.padding(horizontal = 26.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(t, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
    }

@Composable
private fun FontTab(vm: DexViewModel, modifier: Modifier) {
    val ctx = LocalContext.current
    val customFontPath = vm.str("clock_font_path")
    val hasCustomFont = customFontPath.isNotBlank() && File(customFontPath).exists()
    val customFamily = remember(customFontPath) { resolveClockFont(customFontPath) }

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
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
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(300, 500, 700).forEach { w ->
                    val sel = !hasCustomFont && vm.int("clock_wt") == w
                    Box(
                        Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(if (sel) Color(0xFF4271E8) else Color(0xFF333336))
                            .clickable {
                                vm.setStr("clock_font_path", "")
                                vm.setInt("clock_wt", w)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (sel) Icon(Icons.Default.Check, null, tint = Color.White)
                        else Text("12", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight(w))
                    }
                }
                // Tùy chọn thứ 4: Custom Font (chọn file .ttf / .otf từ thiết bị)
                Box(
                    Modifier
                        .size(60.dp)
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
                            fontSize = 22.sp,
                            fontFamily = customFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Icon(Icons.Default.Add, contentDescription = "Custom font", tint = Color.White, modifier = Modifier.size(26.dp))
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
                    if (hasCustomFont) "Đang dùng Custom Font (chạm Aa để đổi file)" else "Tùy chọn 4 (+): thêm file font .ttf / .otf",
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
            Slider(vm.int("clock_wt").toFloat(), { vm.setInt("clock_wt", it.toInt()) }, valueRange = 300f..700f)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Thin", color = Color(0xFFB0B0B6), fontSize = 11.sp)
                Text("Bold", color = Color(0xFFB0B0B6), fontSize = 11.sp)
            }
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ClockColors.forEachIndexed { i, c ->
                Box(
                    Modifier
                        .size(34.dp)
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
    Row(Modifier.weight(1.3f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("01\n07", "1:07", "1:07 Sat 7 Dec", "1:07\nSat").forEachIndexed { i, t ->
            val sel = vm.int("clock_style") == i
            Box(
                Modifier.size(92.dp).clip(RoundedCornerShape(28.dp))
                    .background(if (sel) Color(0xFF4271E8) else Color(0xFF333336))
                    .clickable { vm.setInt("clock_style", i) },
                contentAlignment = Alignment.Center
            ) {
                Text(t, color = Color.White, fontSize = if (i == 2) 9.sp else 22.sp, textAlign = TextAlign.Center, lineHeight = 22.sp)
            }
        }
    }
    Column(Modifier.weight(1f)) {
        listOf("clock_wx" to "Show weather information", "clock_dt" to "Show date above clock").forEach { (k, label) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f), color = Color.White, fontSize = 18.sp)
                DexToggle(vm.flag(k), { vm.setFlag(k, it) }, onColor = Color(0xFF9AA3B8))
            }
        }
    }
}
