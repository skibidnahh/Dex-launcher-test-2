package com.example.dexlauncher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dexlauncher.DexViewModel
import com.example.dexlauncher.Screen
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil

val ClockColors = listOf(0xFFC9A8DE, 0xFFF3C6D2, 0xFF9EDCF7, 0xFFF8A9B8, 0xFFF6E27F, 0xFFA8E6A1, 0xFFFFFFFF).map { Color(it) }

/* ───────── ĐỒNG HỒ (4 kiểu) – copy riêng được ───────── */
@Composable
fun ClockBlock(style: Int, color: Color, weight: Int, showWx: Boolean, showDt: Boolean, scale: Float = 1f) {
    val now by produceState(LocalDateTime.now()) { while (true) { value = LocalDateTime.now(); delay(1000) } }
    val h = now.hour; val m = now.minute; val h12 = if (h % 12 == 0) 12 else h % 12
    val date = now.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH))
    val fw = FontWeight(weight.coerceIn(100, 900))
    val info = (if (showDt) date else "") + (if (showDt && showWx) "   " else "") + (if (showWx) "☁ 29°" else "")
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        when (style) {
            0 -> { Text("%02d\n%02d".format(h, m), color = color, fontWeight = fw, fontSize = (188 * scale).sp, lineHeight = (160 * scale).sp, textAlign = TextAlign.Center, letterSpacing = (-3).sp); Info(info, color, scale) }
            1 -> { Text("$h12:%02d".format(m), color = color, fontWeight = fw, fontSize = (150 * scale).sp); Info(info, color, scale) }
            2 -> Text("$h12:%02d  $info".format(m), color = color, fontWeight = fw, fontSize = (30 * scale).sp)
            else -> Column(Modifier.width((300 * scale).dp)) {
                Text("$h12:%02d".format(m), color = color, fontWeight = fw, fontSize = (96 * scale).sp)
                Text(info, color = color, fontSize = (24 * scale).sp)
            }
        }
    }
}

@Composable private fun Info(t: String, c: Color, s: Float) {
    if (t.isNotBlank()) Text(t, color = c, fontSize = (26 * s).sp, modifier = Modifier.padding(top = (12 * s).dp))
}

/* ───────── MÀN KHOÁ: chạm = mở khoá, GIỮ 5 GIÂY ở bất kỳ đâu = vào chế độ chỉnh sửa ───────── */
@Composable
fun LockScreen(vm: DexViewModel) {
    var holding by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(holding) {
        if (holding) { delay(450); progress.snapTo(0.001f); progress.animateTo(1f, tween(4550, easing = LinearEasing)) }
        else progress.snapTo(0f)
    }
    Box(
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
        LockWallpaper()
        val col = ClockColors[vm.int("clock_col").coerceIn(0, ClockColors.lastIndex)]
        Box(Modifier.align(Alignment.TopCenter).padding(top = 90.dp)) {
            ClockBlock(vm.int("clock_style"), col, vm.int("clock_wt"), vm.flag("clock_wx"), vm.flag("clock_dt"))
        }
        // Vòng mờ đếm ngược ở góc trên trái
        Box(Modifier.padding(44.dp).size(62.dp).alpha(if (progress.value > 0f) 0.65f else 0f)) {
            Canvas(Modifier.fillMaxSize()) {
                val st = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
                drawArc(Color(0x33FFFFFF), 0f, 360f, false, style = st)
                drawArc(Color(0xFFE7D0F5), -90f, 360f * progress.value, false, style = st)
            }
            Text(ceil(5 - (0.45f + progress.value * 4.55f)).toInt().coerceAtLeast(0).toString(), Modifier.align(Alignment.Center), color = Color.White, fontSize = 24.sp)
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 34.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Lock, null, tint = Color.White.copy(.65f), modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(8.dp))
            Text("Chạm để mở khóa · nhấn giữ 5 giây để chỉnh đồng hồ", color = Color.White.copy(.65f), fontSize = 14.sp)
        }
    }
}

/* ───────── CHỈNH SỬA ĐỒNG HỒ (ngang): tab Font and colour / Style ───────── */
@Composable
fun LockEdit(vm: DexViewModel) {
    var tab by remember { mutableStateOf(0) }
    Box(Modifier.fillMaxSize()) {
        LockWallpaper()
        val col = ClockColors[vm.int("clock_col").coerceIn(0, ClockColors.lastIndex)]
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = 34.dp).width(300.dp)
                .drawBehind {
                    val r = CornerRadius(26.dp.toPx())
                    drawRoundRect(Color(0xB38D8A93), Offset.Zero, size, r, Stroke(2.dp.toPx()))
                    val l = 44.dp.toPx(); val sw = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
                    listOf(Offset(0f, 0f) to (1 to 1), Offset(size.width, 0f) to (-1 to 1), Offset(0f, size.height) to (1 to -1), Offset(size.width, size.height) to (-1 to -1)).forEach { (p, d) ->
                        drawLine(Color.White, p, Offset(p.x + d.first * l, p.y), sw.width, StrokeCap.Round)
                        drawLine(Color.White, p, Offset(p.x, p.y + d.second * l), sw.width, StrokeCap.Round)
                    }
                }
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) { ClockBlock(vm.int("clock_style"), col, vm.int("clock_wt"), vm.flag("clock_wx"), vm.flag("clock_dt"), 0.62f) }

        Pill("Wallpapers", Modifier.align(Alignment.TopStart).padding(36.dp)) {}
        Pill("Done", Modifier.align(Alignment.TopEnd).padding(36.dp)) { vm.screen = Screen.LOCK }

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
                    ) { Text(t, color = if (tab == i) Color.White else Color(0xFFB0B0B6), fontSize = 19.sp, fontWeight = if (tab == i) FontWeight.SemiBold else FontWeight.Normal) }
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

@Composable private fun Pill(t: String, m: Modifier, onClick: () -> Unit) =
    Box(m.height(51.dp).clip(CircleShape).background(Color(0xC90E0D12)).clickable { onClick() }.padding(horizontal = 26.dp), contentAlignment = Alignment.Center) {
        Text(t, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
    }

@Composable
private fun FontTab(vm: DexViewModel, modifier: Modifier) = Row(modifier, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
    Column(Modifier.weight(1f)) {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            listOf(300, 500, 700).forEach { w ->
                val sel = vm.int("clock_wt") == w
                Box(Modifier.size(63.dp).clip(CircleShape).background(if (sel) Color(0xFF4271E8) else Color(0xFF333336)).clickable { vm.setInt("clock_wt", w) }, contentAlignment = Alignment.Center) {
                    if (sel) Icon(Icons.Default.Check, null, tint = Color.White) else Text("12", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight(w))
                }
            }
        }
        Slider(vm.int("clock_wt").toFloat(), { vm.setInt("clock_wt", it.toInt()) }, valueRange = 300f..700f)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Thin", color = Color(0xFFB0B0B6), fontSize = 11.sp); Text("Bold", color = Color(0xFFB0B0B6), fontSize = 11.sp)
        }
    }
    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ClockColors.forEachIndexed { i, c ->
            Box(Modifier.size(34.dp).clip(CircleShape).background(c).border(if (vm.int("clock_col") == i) 2.dp else 0.dp, Color.White, CircleShape).clickable { vm.setInt("clock_col", i) })
        }
    }
}

@Composable
private fun StyleTab(vm: DexViewModel, modifier: Modifier) = Row(modifier, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
    Row(Modifier.weight(1.3f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("01\n07", "1:07", "1:07 Sat 7 Dec", "1:07\nSat").forEachIndexed { i, t ->
            val sel = vm.int("clock_style") == i
            Box(Modifier.size(92.dp).clip(RoundedCornerShape(28.dp)).background(if (sel) Color(0xFF4271E8) else Color(0xFF333336)).clickable { vm.setInt("clock_style", i) }, contentAlignment = Alignment.Center) {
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
