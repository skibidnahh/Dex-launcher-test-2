package com.example.dexlauncher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dexlauncher.AppInfo
import kotlin.math.roundToInt

/* ───────── 1) CÔNG TẮC BẬT/TẮT (copy riêng được) ───────── */
@Composable
fun DexToggle(
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onColor: Color = Color(0xFF7BA3F7)
) {
    val x by animateDpAsState(if (checked) 18.dp else 3.dp, label = "knob")
    val bg by animateColorAsState(if (checked) onColor else Color(0xFF3C4250), label = "bg")
    Box(
        modifier.size(38.dp, 23.dp).clip(RoundedCornerShape(12.dp)).background(bg)
            .clickable { onChange(!checked) }
    ) {
        Box(
            Modifier.offset(x, 3.dp).size(17.dp).clip(CircleShape)
                .background(if (checked) Color.White else Color(0xFF9AA0AD))
        )
    }
}

/* ───────── 2) CÔNG TẮC KÉO QUA LẠI (DeX on/off) – kéo hoặc chạm ───────── */
@Composable
fun DragSwitch(checked: Boolean, onChange: (Boolean) -> Unit, label: String, modifier: Modifier = Modifier) {
    val knob = 41.dp
    BoxWithConstraints(modifier.height(49.dp).clip(CircleShape).background(Color(0x1FFFFFFF))) {
        val travel = with(LocalDensity.current) { (maxWidth - knob - 8.dp).toPx() }
        var drag by remember { mutableFloatStateOf(0f) }
        var dragging by remember { mutableStateOf(false) }
        val base = if (checked) travel else 0f
        val target = (base + drag).coerceIn(0f, travel)
        val pos by animateFloatAsState(target, if (dragging) snap() else spring(), label = "pos")
        Text(label, Modifier.align(Alignment.CenterStart).padding(start = 14.dp), color = Color.White, fontSize = 12.sp)
        Box(
            Modifier
                .offset { IntOffset(pos.roundToInt() + 4.dp.roundToPx(), 4.dp.roundToPx()) }
                .size(knob).clip(CircleShape)
                .background(if (checked) Color(0xFFC2B2F6) else Color(0x66FFFFFF))
                .pointerInput(checked) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = {
                            dragging = false
                            val on = (base + drag) > travel / 2
                            drag = 0f
                            if (on != checked) onChange(on)
                        },
                        onDragCancel = { dragging = false; drag = 0f }
                    ) { change, amount -> change.consume(); drag += amount }
                }
                .pointerInput(checked) { detectTapGestures { onChange(!checked) } },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Computer, null, tint = if (checked) Color(0xFF2B2358) else Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

/* ───────── 3) ICON APP (icon thật, hoặc chữ cái nếu không có) ───────── */
@Composable
fun AppTile(app: AppInfo, size: Dp = 42.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.28f)), contentAlignment = Alignment.Center) {
        if (app.icon != null) {
            Image(app.icon, app.label, Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().background(Color.hsv((app.label.hashCode().mod(360)).toFloat(), 0.5f, 0.6f)))
            Text(app.label.take(2), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp)
        }
    }
}

@Composable
fun AppIconCell(app: AppInfo, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        AppTile(app, 42.dp)
        Spacer(Modifier.height(5.dp))
        Text(app.label, color = Color.White, fontSize = 11.sp, maxLines = 1)
    }
}

/* ───────── 4) HÌNH NỀN ───────── */
@Composable
fun DesktopWallpaper(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        drawRect(Brush.horizontalGradient(listOf(Color(0xFF7479C2), Color(0xFF8DB5A5), Color(0xFF6B7EB6))))
        val navy = Path().apply { moveTo(0f, h * 0.315f); lineTo(w * 0.396f, h * 0.315f); lineTo(w * 0.633f, h); lineTo(0f, h); close() }
        drawPath(navy, Brush.horizontalGradient(listOf(Color(0xFF1B1950), Color(0xFF242C74), Color(0xFF5F7AAA)), 0f, w * 0.633f))
        val band = Path().apply { moveTo(w * 0.859f, 0f); lineTo(w, 0f); lineTo(w, h); lineTo(w * 0.633f, h); close() }
        drawPath(band, Color(0xD94A5A98))
    }
}

@Composable
fun LockWallpaper(modifier: Modifier = Modifier) {
    val dots = remember { List(60) { Offset((0.12f + Math.random().toFloat() * 0.55f), (0.2f + Math.random().toFloat() * 0.6f)) } }
    Canvas(modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        drawRect(Brush.linearGradient(listOf(Color(0xFF4C4A55), Color(0xFF1B1923), Color(0xFF0C0A12)), Offset(0f, 0f), Offset(w * 0.6f, h)))
        val wedge = Path().apply { moveTo(0f, h * 0.45f); lineTo(w * 0.6f, 0f); lineTo(w, h * 0.3f); lineTo(w, h * 0.75f); lineTo(w * 0.35f, h * 0.75f); close() }
        drawPath(wedge, Brush.verticalGradient(listOf(Color(0x4D8A8780), Color.Transparent)))
        dots.forEach { drawCircle(Color(0x66FFFFFF), 1.5f, Offset(it.x * w, it.y * h)) }
    }
}
