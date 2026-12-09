package com.example.dexlauncher.ui

import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.dexlauncher.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private data class DragInfo(val id: String, val x: Float, val y: Float)

/**
 * Desktop với LƯỚI VÔ HÌNH 14×7:
 *  - nhấn + kéo là item đi theo ngón tay ngay
 *  - thả ra tự hút vào ô trống gần nhất (freeCell)
 *  - kéo app xuống sát taskbar = gỡ khỏi desktop
 *  - nhận icon kéo ra từ App drawer thông qua `ghost`
 */
@Composable
fun DesktopGrid(
    vm: DexViewModel,
    ghost: Ghost?,
    onGhostDone: () -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(modifier.onGloballyPositioned { origin = it.positionInRoot() }) {
        val cw = constraints.maxWidth / GridSpec.COLS.toFloat()
        val ch = constraints.maxHeight / GridSpec.ROWS.toFloat()
        val maxH = constraints.maxHeight
        var drag by remember { mutableStateOf<DragInfo?>(null) }

        fun cellOf(item: DeskItem, x: Float, y: Float) = freeCell(
            vm.items, item,
            (x / cw).roundToInt().coerceIn(0, GridSpec.COLS - item.w),
            (y / ch).roundToInt().coerceIn(0, GridSpec.ROWS - item.h)
        )

        // Thả icon từ App drawer
        LaunchedEffect(ghost?.released) {
            val g = ghost ?: return@LaunchedEffect
            if (!g.released) return@LaunchedEffect
            val local = g.pos - origin
            if (local.y < maxH && local.y > 0) {
                val tmp = vm.items.firstOrNull { it.id == g.app.pkg } ?: DeskItem(g.app.pkg, ItemType.APP, 0, 0)
                cellOf(tmp, local.x - cw / 2, local.y - ch / 2)?.let { vm.addApp(g.app.pkg, it.first, it.second) }
            }
            onGhostDone()
        }

        // Khung nét đứt báo ô sắp rơi vào (KHÔNG vẽ lưới)
        val placeholder: Pair<Pair<Int, Int>, DeskItem>? =
            drag?.let { d -> vm.items.firstOrNull { it.id == d.id }?.let { it2 -> cellOf(it2, d.x, d.y)?.let { c -> c to it2 } } }
                ?: ghost?.takeIf { !it.released }?.let { g ->
                    val tmp = vm.items.firstOrNull { it.id == g.app.pkg } ?: DeskItem(g.app.pkg, ItemType.APP, 0, 0)
                    val l = g.pos - origin
                    cellOf(tmp, l.x - cw / 2, l.y - ch / 2)?.let { c -> c to tmp }
                }
        placeholder?.let { (cell, it2) ->
            Box(
                Modifier
                    .offset { IntOffset((cell.first * cw).roundToInt(), (cell.second * ch).roundToInt()) }
                    .size(with(density) { (it2.w * cw).toDp() }, with(density) { (it2.h * ch).toDp() })
                    .padding(4.dp)
                    .background(Color.White.copy(alpha = .08f), RoundedCornerShape(16.dp))
                    .border(2.dp, Color.White.copy(alpha = .8f), RoundedCornerShape(16.dp))
            )
        }

        for (item in vm.items.toList()) key(item.id) {
            val isDrag = drag?.id == item.id
            val animated by animateIntOffsetAsState(
                IntOffset((item.c * cw).roundToInt(), (item.r * ch).roundToInt()), label = "pos"
            )
            val d = drag
            val off = if (isDrag && d != null) IntOffset(d.x.roundToInt(), d.y.roundToInt()) else animated
            Box(
                Modifier
                    .offset { off }
                    .size(with(density) { (item.w * cw).toDp() }, with(density) { (item.h * ch).toDp() })
                    .zIndex(if (isDrag) 10f else 0f)
                    .graphicsLayer { if (isDrag) { scaleX = 1.06f; scaleY = 1.06f; shadowElevation = 40f } }
                    .pointerInput(item) { detectTapGestures(onTap = { if (item.type == ItemType.APP) onOpen(item.id) }) }
                    .pointerInput(item, cw, ch) {
                        detectDragGestures(
                            onDragStart = { drag = DragInfo(item.id, item.c * cw, item.r * ch) },
                            onDrag = { change, amount ->
                                change.consume()
                                drag = drag?.let { it.copy(x = it.x + amount.x, y = it.y + amount.y) }
                            },
                            onDragEnd = {
                                val di = drag; drag = null
                                if (di != null) {
                                    if (item.type == ItemType.APP && di.y + ch / 2 > maxH) vm.removeItem(item.id)
                                    else cellOf(item, di.x, di.y)?.let { vm.moveItem(item.id, it.first, it.second) }
                                }
                            },
                            onDragCancel = { drag = null }
                        )
                    }
            ) {
                when {
                    item.id == "w:cal" -> CalendarWidget(Modifier.fillMaxSize().padding(4.dp))
                    item.id == "w:wx" -> WeatherWidget(Modifier.fillMaxSize().padding(4.dp))
                    else -> vm.app(item.id)?.let { AppIconCell(it, Modifier.fillMaxWidth().padding(top = 8.dp)) }
                }
            }
        }
    }
}

/* ───────── WIDGET: copy riêng được ───────── */
@Composable
fun CalendarWidget(modifier: Modifier = Modifier) {
    val now = LocalDate.now()
    Box(modifier.clip(RoundedCornerShape(22.dp)).background(Color(0xFF0E1428)).padding(12.dp)) {
        Column {
            Text(now.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)).uppercase(), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(now.dayOfMonth.toString(), color = Color.White, fontSize = 62.sp, fontWeight = FontWeight.Bold)
        }
        Text(now.format(DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)).uppercase(), Modifier.align(Alignment.BottomEnd), color = Color.White, fontSize = 15.sp)
    }
}

@Composable
fun WeatherWidget(modifier: Modifier = Modifier) {
    val now by produceState(LocalDateTime.now()) { while (true) { value = LocalDateTime.now(); delay(10_000) } }
    Box(
        modifier.clip(RoundedCornerShape(18.dp))
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF2F68B8), Color(0xFF4F8CCF))))
            .padding(14.dp)
    ) {
        Column {
            Text("28°", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, null, tint = Color.White, modifier = Modifier.size(12.dp))
                Text(" Ved Vihar", color = Color.White, fontSize = 11.sp)
            }
        }
        Icon(Icons.Default.Cloud, null, tint = Color.White, modifier = Modifier.align(Alignment.TopEnd).size(44.dp))
        Text("Thunderstorms likely to continue", Modifier.align(Alignment.BottomStart).width(130.dp), color = Color.White, fontSize = 11.sp)
        Column(Modifier.align(Alignment.BottomEnd), horizontalAlignment = Alignment.End) {
            Text(now.format(DateTimeFormatter.ofPattern("EEE, MMMM d", Locale.ENGLISH)), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text(now.format(DateTimeFormatter.ofPattern("h:mm")), color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
