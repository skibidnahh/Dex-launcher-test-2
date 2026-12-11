package com.example.dexlauncher.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.example.dexlauncher.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private data class DragInfo(val id: String, val x: Float, val y: Float)

private sealed class PopoverTarget {
    data class Item(val id: String) : PopoverTarget()
    data class Empty(val posPx: Offset, val cellC: Int, val cellR: Int) : PopoverTarget()
}

/**
 * Desktop với LƯỚI VÔ HÌNH 14×7:
 *  - Nhấn giữ App hoặc Widget (~360ms): phóng to +0.5 lần (scale 1.5x) và hiện thao tác nhanh bên cạnh.
 *  - Trong lúc vẫn đang giữ: kéo để di chuyển item; thả ra sau khi di chuyển thì hút vào ô trống gần nhất (hoặc gỡ app khi kéo xuống đáy).
 *  - Nếu giữ rồi thả nhưng không di chuyển: giữ nguyên menu thao tác nhanh để bấm; bấm ra ngoài để ẩn.
 *  - Nhấn giữ ở chỗ trống: hiện thao tác nhanh (Thêm ứng dụng, Thêm widget toàn máy, Đổi hình nền, Cài đặt DeX).
 *  - Hỗ trợ host đầy đủ mọi Widget thật của hệ thống & ứng dụng bên thứ 3 trên điện thoại (AppWidgetHost).
 */
@Composable
fun DesktopGrid(
    vm: DexViewModel,
    ghost: Ghost?,
    onGhostDone: () -> Unit,
    onOpen: (String) -> Unit,
    onOpenWithMode: (String, LaunchMode) -> Unit = { pkg, _ -> onOpen(pkg) },
    onOpenWallpaper: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onRequestAddPhoneWidget: (PhoneWidgetInfo, Int, Int) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    var heldItemId by remember { mutableStateOf<String?>(null) }
    var popoverTarget by remember { mutableStateOf<PopoverTarget?>(null) }
    var pickAppTargetCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var pickWidgetTargetCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    BackHandler(popoverTarget != null || pickAppTargetCell != null || pickWidgetTargetCell != null) {
        popoverTarget = null
        pickAppTargetCell = null
        pickWidgetTargetCell = null
    }

    val iconSizeDp = vm.int("icon_size").coerceIn(30, 64).dp
    val showLabels = vm.flag("show_labels")
    val labelSp = (9f + (vm.int("fs").coerceIn(0, 100) / 100f) * 5f).sp

    BoxWithConstraints(modifier.onGloballyPositioned { origin = it.positionInRoot() }) {
        val maxW = constraints.maxWidth.toFloat()
        val maxH = constraints.maxHeight.toFloat()
        val cw = maxW / GridSpec.COLS.toFloat()
        val ch = maxH / GridSpec.ROWS.toFloat()
        var drag by remember { mutableStateOf<DragInfo?>(null) }

        fun cellOf(item: DeskItem, x: Float, y: Float) = freeCell(
            vm.items, item,
            (x / cw).roundToInt().coerceIn(0, GridSpec.COLS - item.w),
            (y / ch).roundToInt().coerceIn(0, GridSpec.ROWS - item.h)
        )

        // Nhận icon kéo từ App drawer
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

        // Vùng nền trống: chạm/giữ ở chỗ trống thực sự để mở menu (Thêm ứng dụng, Thêm widget, ...)
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(cw, ch) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        // Nếu chạm nằm trên một item bất kỳ (kể cả Android AppWidgetHostView), bỏ qua giữ chỗ trống
                        val touchedItem = vm.items.any { item ->
                            val left = item.c * cw
                            val right = (item.c + item.w) * cw
                            val top = item.r * ch
                            val bottom = (item.r + item.h) * ch
                            down.position.x in left..right && down.position.y in top..bottom
                        }
                        if (touchedItem) return@awaitEachGesture

                        val touchSlop = viewConfiguration.touchSlop
                        val releasedOrMovedEarly = withTimeoutOrNull(380L) {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
                                if (!change.pressed) return@withTimeoutOrNull true
                                if ((change.position - down.position).getDistance() > touchSlop) {
                                    return@withTimeoutOrNull true
                                }
                            }
                        }
                        if (releasedOrMovedEarly == null) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val c = (down.position.x / cw).toInt().coerceIn(0, GridSpec.COLS - 1)
                            val r = (down.position.y / ch).toInt().coerceIn(0, GridSpec.ROWS - 1)
                            popoverTarget = PopoverTarget.Empty(down.position, c, r)
                        }
                    }
                }
        )

        // Khung nét đứt báo ô sắp rơi vào khi đang kéo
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

        // Các item (App + Built-in Widget + Real Android AppWidget) trên lưới
        for (item in vm.items.toList()) key(item.id) {
            val isDrag = drag?.id == item.id
            val isHeld = heldItemId == item.id
            val isAndroidWidget = item.id.startsWith("aw:")
            val baseAnimated by animateIntOffsetAsState(
                IntOffset((item.c * cw).roundToInt(), (item.r * ch).roundToInt()),
                label = "pos"
            )
            val d = drag
            val visualDeltaX = if (isDrag && d != null) d.x - (item.c * cw) else 0f
            val visualDeltaY = if (isDrag && d != null) d.y - (item.r * ch) else 0f
            val itemScale by animateFloatAsState(
                targetValue = if (isHeld || isDrag) 1.5f else 1f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                label = "holdScale"
            )

            Box(
                Modifier
                    .offset { baseAnimated }
                    .size(with(density) { (item.w * cw).toDp() }, with(density) { (item.h * ch).toDp() })
                    .zIndex(if (isHeld || isDrag) 20f else 1f)
                    .pointerInput(item.id, item.c, item.r, cw, ch, maxH) {
                        awaitEachGesture {
                            // Dùng PointerEventPass.Initial để widget Android vẫn nhận tap/cuộn bình thường khi < 360ms
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            if (!isAndroidWidget) {
                                down.consume()
                            }

                            val touchSlop = viewConfiguration.touchSlop
                            var movedEarly = false
                            // Trả về false nếu nhả sớm (tap), true nếu trượt trước khi giữ xong, null nếu giữ đủ 360ms
                            val preHoldState = withTimeoutOrNull(360L) {
                                while (true) {
                                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
                                    if (!change.pressed) return@withTimeoutOrNull false
                                    if ((change.position - down.position).getDistance() > touchSlop) {
                                        movedEarly = true
                                        return@withTimeoutOrNull true
                                    }
                                }
                            }

                            if (preHoldState == false) {
                                if (popoverTarget != null) {
                                    popoverTarget = null
                                } else if (item.type == ItemType.APP) {
                                    onOpen(item.id)
                                }
                                return@awaitEachGesture
                            }
                            if (preHoldState == true && movedEarly) {
                                // Chưa giữ mà kéo -> bỏ qua (App/Widget đều phải nhấn giữ trước mới kéo)
                                return@awaitEachGesture
                            }

                            // Đã nhấn giữ thành công -> phóng to +0.5 lần (1.5x) & hiện thao tác nhanh bên cạnh
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            heldItemId = item.id
                            popoverTarget = PopoverTarget.Item(item.id)
                            var hasDragged = false
                            var lastDragX = item.c * cw
                            var lastDragY = item.r * ch

                            try {
                                while (true) {
                                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    // Chặn touch xuống AndroidView khi đang ở trạng thái giữ/kéo
                                    change.consume()
                                    val offsetFromStart = change.position - down.position
                                    if (!hasDragged && offsetFromStart.getDistance() > touchSlop) {
                                        hasDragged = true
                                        popoverTarget = null
                                    }
                                    if (hasDragged) {
                                        lastDragX = (item.c * cw) + offsetFromStart.x
                                        lastDragY = (item.r * ch) + offsetFromStart.y
                                        drag = DragInfo(item.id, lastDragX, lastDragY)
                                    }
                                }
                            } finally {
                                heldItemId = null
                                drag = null
                                if (hasDragged) {
                                    popoverTarget = null
                                    if (item.type == ItemType.APP && lastDragY + ch / 2f > maxH) {
                                        vm.removeItem(item.id)
                                    } else {
                                        cellOf(item, lastDragX, lastDragY)?.let {
                                            vm.moveItem(item.id, it.first, it.second)
                                        }
                                    }
                                } else {
                                    // Giữ rồi thả tại chỗ -> giữ nguyên menu thao tác nhanh để bấm
                                    popoverTarget = PopoverTarget.Item(item.id)
                                }
                            }
                        }
                    }
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = visualDeltaX
                            translationY = visualDeltaY
                            scaleX = itemScale
                            scaleY = itemScale
                            if (isHeld || isDrag) {
                                shadowElevation = 28f
                            }
                        }
                ) {
                    when {
                        item.id == "w:cal" -> CalendarWidget(Modifier.fillMaxSize().padding(4.dp))
                        item.id == "w:wx" -> WeatherWidget(Modifier.fillMaxSize().padding(4.dp))
                        isAndroidWidget -> AndroidAppWidgetTile(
                            vm = vm,
                            item = item,
                            cellWpx = cw,
                            cellHpx = ch,
                            blockTouch = isHeld || isDrag
                        )
                        else -> vm.app(item.id)?.let {
                            AppIconCell(
                                app = it,
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                iconSize = iconSizeDp,
                                showLabel = showLabels,
                                labelSize = labelSp
                            )
                        }
                    }
                }
            }
        }

        // Scrim chạm ra ngoài để ẩn menu thao tác nhanh
        if (popoverTarget != null && heldItemId == null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .zIndex(30f)
                    .pointerInput(Unit) {
                        detectTapGestures { popoverTarget = null }
                    }
            )
        }

        // Hiển thị QuickActionPopover bên cạnh item đang giữ / chỗ trống đang giữ
        popoverTarget?.let { target ->
            val actions: List<QuickActionItem>
            val anchorRectLeft: Float
            val anchorRectRight: Float
            val anchorRectTop: Float
            val anchorRectBottom: Float

            when (target) {
                is PopoverTarget.Item -> {
                    val item = vm.items.firstOrNull { it.id == target.id }
                    if (item == null) {
                        popoverTarget = null
                        return@BoxWithConstraints
                    }
                    anchorRectLeft = item.c * cw
                    anchorRectRight = (item.c + item.w) * cw
                    anchorRectTop = item.r * ch
                    anchorRectBottom = (item.r + item.h) * ch

                    actions = buildItemQuickActions(
                        item = item,
                        vm = vm,
                        activity = ctx as? Activity,
                        onDismiss = { popoverTarget = null },
                        onOpenSettings = onOpenSettings,
                        onOpenWallpaper = onOpenWallpaper,
                        onOpenWithMode = onOpenWithMode,
                        openAppInfo = { pkg ->
                            runCatching {
                                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", pkg, null)
                                })
                            }
                        },
                        showToast = { msg -> Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show() }
                    )
                }

                is PopoverTarget.Empty -> {
                    anchorRectLeft = target.posPx.x
                    anchorRectRight = target.posPx.x
                    anchorRectTop = target.posPx.y
                    anchorRectBottom = target.posPx.y

                    actions = listOf(
                        QuickActionItem("Thêm ứng dụng (Icon)", Icons.Default.AddCircleOutline) {
                            popoverTarget = null
                            pickAppTargetCell = target.cellC to target.cellR
                        },
                        QuickActionItem("Thêm widget", Icons.Default.Widgets) {
                            popoverTarget = null
                            pickWidgetTargetCell = target.cellC to target.cellR
                        },
                        QuickActionItem("Đổi hình nền (Ảnh / Video)", Icons.Default.Wallpaper, separatorBefore = true) {
                            popoverTarget = null
                            onOpenWallpaper()
                        },
                        QuickActionItem("Cài đặt Samsung DeX", Icons.Default.Settings) {
                            popoverTarget = null
                            onOpenSettings()
                        }
                    )
                }
            }

            if (actions.isNotEmpty()) {
                val popWpx = with(density) { 232.dp.toPx() }
                val marginPx = with(density) { 10.dp.toPx() }
                val gapPx = with(density) { 14.dp.toPx() }
                val estPopHpx = with(density) { (actions.size * 44f + 12f).dp.toPx() }

                val preferRight = anchorRectRight + gapPx + popWpx <= maxW - marginPx
                val popX = if (preferRight) {
                    (anchorRectRight + gapPx).coerceIn(marginPx, (maxW - popWpx - marginPx).coerceAtLeast(marginPx))
                } else {
                    (anchorRectLeft - popWpx - gapPx).coerceIn(marginPx, (maxW - popWpx - marginPx).coerceAtLeast(marginPx))
                }
                val centerY = (anchorRectTop + anchorRectBottom) / 2f - estPopHpx / 2f
                val popY = centerY.coerceIn(marginPx, (maxH - estPopHpx - marginPx).coerceAtLeast(marginPx))

                QuickActionPopover(
                    actions = actions,
                    modifier = Modifier
                        .zIndex(31f)
                        .offset { IntOffset(popX.roundToInt(), popY.roundToInt()) }
                )
            }
        }

        // Hộp chọn ứng dụng để thêm nhanh vào ô trống trên Desktop
        pickAppTargetCell?.let { (targetC, targetR) ->
            AppPickerOverlay(
                vm = vm,
                onDismiss = { pickAppTargetCell = null },
                onPickApp = { app ->
                    val probe = vm.items.firstOrNull { it.id == app.pkg }
                        ?: DeskItem(app.pkg, ItemType.APP, 0, 0)
                    val cell = freeCell(vm.items, probe, targetC, targetR)
                    if (cell != null) {
                        vm.addApp(app.pkg, cell.first, cell.second)
                    } else {
                        Toast.makeText(ctx, "Desktop đã hết ô trống", Toast.LENGTH_SHORT).show()
                    }
                    pickAppTargetCell = null
                }
            )
        }

        // Bộ chọn TOÀN BỘ Widget trên điện thoại (bao gồm widget tích hợp & tất cả app khác)
        pickWidgetTargetCell?.let { (targetC, targetR) ->
            WidgetPickerOverlay(
                onDismiss = { pickWidgetTargetCell = null },
                onPickBuiltIn = { widgetId, w, h ->
                    val probe = DeskItem(widgetId, ItemType.WIDGET, 0, 0, w, h)
                    val cell = freeCell(vm.items, probe, targetC.coerceIn(0, GridSpec.COLS - w), targetR.coerceIn(0, GridSpec.ROWS - h))
                    if (cell != null) {
                        vm.addWidget(widgetId, cell.first, cell.second, w, h)
                    } else {
                        Toast.makeText(ctx, "Không đủ ô trống cho widget ($w×$h)", Toast.LENGTH_SHORT).show()
                    }
                    pickWidgetTargetCell = null
                },
                onPickPhoneWidget = { pw ->
                    pickWidgetTargetCell = null
                    onRequestAddPhoneWidget(pw, targetC, targetR)
                }
            )
        }
    }
}

/* ───────── HOST WIDGET THẬT CỦA HỆ THỐNG & APP BÊN THỨ 3 ───────── */
@Composable
private fun AndroidAppWidgetTile(
    vm: DexViewModel,
    item: DeskItem,
    cellWpx: Float,
    cellHpx: Float,
    blockTouch: Boolean
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val appWidgetId = remember(item.id) { item.id.removePrefix("aw:").toIntOrNull() }
    val info = remember(appWidgetId) {
        appWidgetId?.let { runCatching { vm.appWidgetManager.getAppWidgetInfo(it) }.getOrNull() }
    }

    if (appWidgetId == null || info == null) {
        // Nếu app chứa widget đã bị gỡ, tự dọn sạch ô khỏi desktop
        LaunchedEffect(item.id) { vm.removeItem(item.id) }
        return
    }

    val widthDp = with(density) { (item.w * cellWpx).toDp().value.toInt().coerceAtLeast(48) }
    val heightDp = with(density) { (item.h * cellHpx).toDp().value.toInt().coerceAtLeast(48) }

    Box(
        Modifier
            .fillMaxSize()
            .padding(4.dp)
            .clip(RoundedCornerShape(18.dp))
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                vm.appWidgetHost.createView(context.applicationContext, appWidgetId, info).apply {
                    setAppWidget(appWidgetId, info)
                    updateAppWidgetSize(null, widthDp, heightDp, widthDp, heightDp)
                }
            },
            update = { hostView ->
                runCatching {
                    hostView.updateAppWidgetSize(null, widthDp, heightDp, widthDp, heightDp)
                }
            }
        )
        if (blockTouch) {
            Box(Modifier.fillMaxSize().background(Color.Transparent))
        }
    }
}

/* ───────── HỘP CHỌN WIDGET TOÀN MÁY (GIỐNG ANDROID / ONE UI) ───────── */
@Composable
private fun WidgetPickerOverlay(
    onDismiss: () -> Unit,
    onPickBuiltIn: (String, Int, Int) -> Unit,
    onPickPhoneWidget: (PhoneWidgetInfo) -> Unit
) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    var expandedPkg by remember { mutableStateOf<String?>(null) }

    val groups by produceState<List<AppWidgetGroup>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { WidgetHostHelper.loadInstalledWidgetGroups(ctx) }
    }

    val filteredGroups = remember(groups, query) {
        val list = groups ?: return@remember emptyList()
        val q = query.trim()
        if (q.isEmpty()) list
        else list.mapNotNull { g ->
            val appMatches = g.appLabel.contains(q, ignoreCase = true)
            val matchedWidgets = if (appMatches) g.widgets else g.widgets.filter { it.widgetLabel.contains(q, ignoreCase = true) }
            if (matchedWidgets.isEmpty()) null else g.copy(widgets = matchedWidgets)
        }
    }

    val showBuiltIn = query.isBlank() ||
        "dex launcher".contains(query, true) ||
        "lịch".contains(query, true) ||
        "thời tiết".contains(query, true) ||
        "calendar".contains(query, true) ||
        "weather".contains(query, true)

    Box(
        Modifier
            .fillMaxSize()
            .zIndex(40f)
            .background(Color(0x70000000))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth(0.90f)
                .heightIn(max = 490.dp)
                .pointerInput(Unit) { detectTapGestures { } },
            shape = RoundedCornerShape(24.dp),
            color = Color(0xF5171A24),
            border = BorderStroke(1.dp, Color(0x2EFFFFFF)),
            shadowElevation = 28.dp
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            "Widget trên thiết bị",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        val countText = groups?.sumOf { it.widgets.size }?.let { "$it widget từ ${groups?.size ?: 0} ứng dụng" }
                            ?: "Đang tải danh sách widget..."
                        Text(countText, color = Color(0xFF9FB4EA), fontSize = 11.sp)
                    }
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(0x22FFFFFF))
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Đóng", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Thanh tìm kiếm widget
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(Color(0x1FFFFFFF))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) {
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                if (query.isEmpty()) Text("Tìm widget hoặc tên ứng dụng...", color = Color(0x88FFFFFF), fontSize = 13.sp)
                                inner()
                            }
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            Icons.Default.Clear,
                            contentDescription = "Xóa",
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp).clickable { query = "" }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showBuiltIn) {
                        item(key = "builtin_dex") {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xFF212636))
                                    .padding(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF4271E8)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Widgets, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text("DeX Launcher (Tích hợp sẵn)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(Modifier.height(10.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    item {
                                        Column(
                                            Modifier
                                                .width(126.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color(0x18FFFFFF))
                                                .clickable { onPickBuiltIn("w:cal", 2, 2) }
                                                .padding(10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            CalendarWidget(Modifier.size(96.dp, 86.dp))
                                            Spacer(Modifier.height(6.dp))
                                            Text("Lịch DeX (2×2)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                    item {
                                        Column(
                                            Modifier
                                                .width(196.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color(0x18FFFFFF))
                                                .clickable { onPickBuiltIn("w:wx", 4, 2) }
                                                .padding(10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            WeatherWidget(Modifier.size(176.dp, 86.dp))
                                            Spacer(Modifier.height(6.dp))
                                            Text("Thời tiết & Giờ (4×2)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (groups == null) {
                        item(key = "loading") {
                            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("Đang quét các widget trên điện thoại...", color = Color(0xFFB0B8CC), fontSize = 12.sp)
                            }
                        }
                    } else if (filteredGroups.isEmpty() && !showBuiltIn) {
                        item(key = "empty") {
                            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("Không tìm thấy widget phù hợp", color = Color(0xFFB0B8CC), fontSize = 12.sp)
                            }
                        }
                    } else {
                        items(filteredGroups, key = { it.pkg }) { group ->
                            val isExpanded = query.isNotBlank() || expandedPkg == group.pkg || filteredGroups.size <= 3
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xFF212636))
                            ) {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedPkg = if (expandedPkg == group.pkg) null else group.pkg
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (group.appIcon != null) {
                                        Image(
                                            bitmap = group.appIcon,
                                            contentDescription = group.appLabel,
                                            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
                                        )
                                    } else {
                                        Box(
                                            Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF39425A)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Widgets, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            group.appLabel,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${group.widgets.size} widget",
                                            color = Color(0xFF9FB4EA),
                                            fontSize = 10.sp
                                        )
                                    }
                                    Icon(
                                        if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.7f)
                                    )
                                }

                                AnimatedVisibility(visible = isExpanded) {
                                    Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                                        HorizontalDivider(color = Color(0x1FFFFFFF), modifier = Modifier.padding(bottom = 10.dp))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            items(group.widgets, key = { it.info.provider.flattenToShortString() }) { pw ->
                                                Column(
                                                    modifier = Modifier
                                                        .width(156.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(Color(0x1AFFFFFF))
                                                        .clickable { onPickPhoneWidget(pw) }
                                                        .padding(10.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Text(
                                                        pw.widgetLabel,
                                                        color = Color.White,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        "${pw.spanW} × ${pw.spanH}",
                                                        color = Color(0xFF9FB4EA),
                                                        fontSize = 10.sp
                                                    )
                                                    Spacer(Modifier.height(8.dp))
                                                    Box(
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .height(78.dp)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .background(Color(0x14000000)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        if (pw.preview != null) {
                                                            Image(
                                                                bitmap = pw.preview,
                                                                contentDescription = pw.widgetLabel,
                                                                contentScale = ContentScale.Fit,
                                                                modifier = Modifier.fillMaxSize().padding(6.dp)
                                                            )
                                                        } else {
                                                            Icon(Icons.Default.Widgets, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(32.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppPickerOverlay(
    vm: DexViewModel,
    onDismiss: () -> Unit,
    onPickApp: (AppInfo) -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .zIndex(40f)
            .background(Color(0x66000000))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth(0.86f)
                .heightIn(max = 420.dp)
                .pointerInput(Unit) { detectTapGestures { } },
            shape = RoundedCornerShape(22.dp),
            color = Color(0xF21A1D28),
            border = BorderStroke(1.dp, Color(0x33FFFFFF)),
            shadowElevation = 24.dp
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Chọn ứng dụng thêm ra Desktop",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Đóng",
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier
                            .size(22.dp)
                            .clickable { onDismiss() }
                    )
                }
                Spacer(Modifier.height(12.dp))
                val availApps = remember(vm.apps, vm.hiddenApps.toList()) {
                    vm.apps.filter { !vm.isHidden(it.pkg) }
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 72.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(availApps, key = { it.pkg }) { app ->
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPickApp(app) }
                                .padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AppTile(app, 38.dp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                app.label,
                                color = Color.White,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildItemQuickActions(
    item: DeskItem,
    vm: DexViewModel,
    activity: Activity?,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWallpaper: () -> Unit,
    onOpenWithMode: (String, LaunchMode) -> Unit,
    openAppInfo: (String) -> Unit,
    showToast: (String) -> Unit
): List<QuickActionItem> {
    if (item.type == ItemType.WIDGET) {
        val list = mutableListOf<QuickActionItem>()
        if (item.id.startsWith("aw:") && activity != null) {
            val awId = item.id.removePrefix("aw:").toIntOrNull()
            val info = awId?.let { runCatching { vm.appWidgetManager.getAppWidgetInfo(it) }.getOrNull() }
            if (awId != null && info != null && WidgetHostHelper.isReconfigurable(info)) {
                list += QuickActionItem("Cấu hình Widget", Icons.Default.Tune) {
                    onDismiss()
                    runCatching {
                        vm.appWidgetHost.startAppWidgetConfigureActivityForResult(
                            activity,
                            awId,
                            0,
                            WidgetHostHelper.REQUEST_CONFIGURE_WIDGET,
                            null
                        )
                    }
                }
            }
        }
        list += QuickActionItem("Mở rộng ngang (+1 ô)", Icons.Default.OpenInFull) {
            onDismiss()
            if (!vm.resizeItem(item.id, item.w + 1, item.h)) {
                showToast("Không đủ ô trống xung quanh để mở rộng")
            }
        }
        if (item.w > 1) {
            list += QuickActionItem("Thu hẹp ngang (-1 ô)", Icons.Default.CloseFullscreen) {
                onDismiss()
                vm.resizeItem(item.id, item.w - 1, item.h)
            }
        }
        list += QuickActionItem("Tăng chiều cao (+1 ô)", Icons.Default.Height) {
            onDismiss()
            if (!vm.resizeItem(item.id, item.w, item.h + 1)) {
                showToast("Không đủ ô trống phía dưới để tăng chiều cao")
            }
        }
        if (item.h > 1) {
            list += QuickActionItem("Giảm chiều cao (-1 ô)", Icons.Default.Compress) {
                onDismiss()
                vm.resizeItem(item.id, item.w, item.h - 1)
            }
        }
        list += QuickActionItem("Đổi hình nền (Ảnh / Video)", Icons.Default.Wallpaper, separatorBefore = true) {
            onDismiss()
            onOpenWallpaper()
        }
        list += QuickActionItem("Gỡ Widget khỏi màn hình", Icons.Default.DeleteOutline, isDestructive = true, separatorBefore = true) {
            onDismiss()
            vm.removeItem(item.id)
        }
        return list
    }

    if (item.id == InstalledApps.SETTINGS_ID) {
        return listOf(
            QuickActionItem("Mở Cài đặt Samsung DeX", Icons.Default.Settings) {
                onDismiss()
                onOpenSettings()
            },
            QuickActionItem("Gỡ khỏi Màn hình", Icons.Default.DeleteOutline, isDestructive = true, separatorBefore = true) {
                onDismiss()
                vm.removeItem(item.id)
            }
        )
    }

    val isPinnedTb = vm.isPinnedTaskbar(item.id)
    return listOf(
        QuickActionItem("Mở Cửa sổ nổi", Icons.Default.OpenInNew) {
            onDismiss()
            onOpenWithMode(item.id, LaunchMode.FREEFORM)
        },
        QuickActionItem("Mở Toàn màn hình", Icons.Default.Fullscreen) {
            onDismiss()
            onOpenWithMode(item.id, LaunchMode.FULLSCREEN)
        },
        QuickActionItem("Chia đôi màn hình", Icons.Default.VerticalSplit) {
            onDismiss()
            onOpenWithMode(item.id, LaunchMode.SPLIT_LEFT)
        },
        QuickActionItem(
            label = if (isPinnedTb) "Bỏ ghim Taskbar" else "Ghim vào Taskbar",
            icon = Icons.Default.PushPin,
            separatorBefore = true
        ) {
            onDismiss()
            if (isPinnedTb) vm.unpinFromTaskbar(item.id) else vm.pinToTaskbar(item.id)
        },
        QuickActionItem("Thông tin ứng dụng", Icons.Default.Info) {
            onDismiss()
            openAppInfo(item.id)
        },
        QuickActionItem("Gỡ khỏi Màn hình", Icons.Default.DeleteOutline, isDestructive = true, separatorBefore = true) {
            onDismiss()
            vm.removeItem(item.id)
        }
    )
}

/* ───────── WIDGET TÍCH HỢP: responsive, không bị cắt chữ hay chồng đè như ảnh 8219 ───────── */
@Composable
fun CalendarWidget(modifier: Modifier = Modifier) {
    val now = LocalDate.now()
    BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF0E1428))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        val h = maxHeight.value.coerceAtLeast(60f)
        val monthSp = (h * 0.12f).coerceIn(10f, 15f).sp
        val daySp = (h * 0.42f).coerceIn(22f, 48f).sp
        val dowSp = (h * 0.12f).coerceIn(10f, 14f).sp

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = now.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)).uppercase(),
                color = Color.White.copy(alpha = 0.92f),
                fontSize = monthSp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = now.dayOfMonth.toString(),
                    color = Color.White,
                    fontSize = daySp,
                    lineHeight = daySp * 0.92f,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = now.format(DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)).uppercase(),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = dowSp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        }
    }
}

@Composable
fun WeatherWidget(modifier: Modifier = Modifier) {
    val now by produceState(LocalDateTime.now()) { while (true) { value = LocalDateTime.now(); delay(10_000) } }
    BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF2F68B8), Color(0xFF4F8CCF))))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        val h = maxHeight.value.coerceAtLeast(64f)
        val tempSp = (h * 0.23f).coerceIn(17f, 28f).sp
        val subSp = (h * 0.095f).coerceIn(9f, 11.5f).sp
        val timeSp = (h * 0.25f).coerceIn(18f, 34f).sp
        val iconDp = (h * 0.26f).coerceIn(20f, 34f).dp

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1.1f).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        "28°",
                        color = Color.White,
                        fontSize = tempSp,
                        lineHeight = tempSp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, null, tint = Color.White, modifier = Modifier.size(11.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("Ved Vihar", color = Color.White, fontSize = subSp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(
                    "Thunderstorms likely to continue",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = subSp,
                    lineHeight = subSp * 1.2f,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(8.dp))

            Column(
                modifier = Modifier.weight(0.9f).fillMaxHeight(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(Icons.Default.Cloud, null, tint = Color.White, modifier = Modifier.size(iconDp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        now.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)),
                        color = Color.White.copy(alpha = 0.95f),
                        fontSize = subSp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        now.format(DateTimeFormatter.ofPattern("h:mm")),
                        color = Color.White,
                        fontSize = timeSp,
                        lineHeight = timeSp * 0.95f,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
