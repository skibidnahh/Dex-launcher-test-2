package com.example.dexlauncher.ui.drawer

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.dexlauncher.data.model.AppInfo
import com.example.dexlauncher.data.repository.AppRepository
import com.example.dexlauncher.ui.desktop.computeDesktopGridMetrics
import com.example.dexlauncher.util.DesktopLaunchMode
import com.example.dexlauncher.util.DesktopWindowHelper
import kotlinx.coroutines.launch
import kotlin.math.floor

private enum class DrawerFilter(val title: String) {
    ALL("Tất cả"),
    PINNED("Đã ghim"),
    USER("Ứng dụng"),
    SYSTEM("Hệ thống")
}

@Composable
fun AppDrawerOverlay(
    visible: Boolean,
    appRepository: AppRepository,
    onDismiss: () -> Unit,
    onStartDragIcon: (AppInfo, Offset) -> Unit = { _, _ -> },
    onLaunchApp: (String) -> Unit = {},
    onDragIconMove: (Offset) -> Unit = {},
    onDragIconEnd: () -> Unit = {},
    isFreeformLaunchMode: Boolean = true,
    onOpenSettings: () -> Unit = {},
    onToggleStandby: () -> Unit = {},
    onLaunchAppWithMode: ((String, DesktopLaunchMode) -> Unit)? = null,
    iconSize: Int = 64,
    iconLabelSize: Int = 12
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val installedApps by appRepository.installedApps.collectAsState()
    val hiddenPackages by appRepository.hiddenPackages.collectAsState()
    val pinnedDesktopApps by appRepository.pinnedDesktopApps.collectAsState()
    val pinnedTaskbarApps by appRepository.pinnedTaskbarApps.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(DrawerFilter.ALL) }
    val scope = rememberCoroutineScope()

    var contextMenuApp by remember { mutableStateOf<AppInfo?>(null) }
    var draggingApp by remember { mutableStateOf<AppInfo?>(null) }
    var dragPosition by remember { mutableStateOf(Offset.Zero) }
    var totalDragDistance by remember { mutableFloatStateOf(0f) }
    var dragVelocityX by remember { mutableFloatStateOf(0f) }
    var containerRootOffset by remember { mutableStateOf(Offset.Zero) }
    val itemCoords = remember { mutableStateMapOf<String, Offset>() }

    // Luôn dọn sạch trạng thái kéo thả khi đóng/mở ngăn ứng dụng để tránh kẹt thẻ nổi
    LaunchedEffect(visible) {
        if (!visible) {
            draggingApp = null
            dragPosition = Offset.Zero
            totalDragDistance = 0f
            dragVelocityX = 0f
            contextMenuApp = null
        }
    }

    val filteredApps = remember(installedApps, hiddenPackages, searchQuery, activeFilter, pinnedDesktopApps, pinnedTaskbarApps) {
        val pinnedSet = (pinnedDesktopApps.map { it.packageName } + pinnedTaskbarApps.map { it.packageName }).toSet()
        installedApps.filter { app ->
            if (hiddenPackages.contains(app.packageName)) return@filter false
            val matchesQuery = searchQuery.isBlank() ||
                app.label.contains(searchQuery, ignoreCase = true) ||
                app.packageName.contains(searchQuery, ignoreCase = true)
            if (!matchesQuery) return@filter false
            when (activeFilter) {
                DrawerFilter.ALL -> true
                DrawerFilter.PINNED -> pinnedSet.contains(app.packageName)
                DrawerFilter.USER -> !app.isSystemApp
                DrawerFilter.SYSTEM -> app.isSystemApp
            }
        }
    }

    val animatedTilt by animateFloatAsState(
        targetValue = (dragVelocityX * 0.14f).coerceIn(-14f, 14f),
        animationSpec = spring(stiffness = 500f, dampingRatio = 0.7f),
        label = "drawerGhostTilt"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut() + scaleOut(targetScale = 0.92f)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    containerRootOffset = coords.positionInRoot()
                }
        ) {
            val containerWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val containerHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val taskbarHeightPx = with(density) { 56.dp.toPx() }
            val desktopOuterPadPx = with(density) { 12.dp.toPx() }

            val gridMetrics = remember(
                configuration.screenWidthDp,
                iconSize,
                iconLabelSize,
                containerWidthPx,
                containerHeightPx
            ) {
                computeDesktopGridMetrics(
                    screenWidthDp = configuration.screenWidthDp.toFloat(),
                    iconSize = iconSize,
                    iconLabelSize = iconLabelSize,
                    density = density,
                    gridContainerWidthPx = (containerWidthPx - desktopOuterPadPx * 2f).coerceAtLeast(1f),
                    gridContainerHeightPx = (containerHeightPx - taskbarHeightPx - desktopOuterPadPx * 2f).coerceAtLeast(1f)
                )
            }

            val isOverTaskbar = draggingApp != null && dragPosition.y >= (containerHeightPx - taskbarHeightPx - with(density) { 8.dp.toPx() })
            val drawerWidthPx = with(density) { 520.dp.toPx() }.coerceAtMost(containerWidthPx * 0.92f)
            val drawerHeightPx = with(density) { 620.dp.toPx() }.coerceAtMost(containerHeightPx * 0.78f)
            val drawerStartX = with(density) { 16.dp.toPx() }
            val drawerBottomMargin = with(density) { 64.dp.toPx() }
            val isDraggingOutside = if (draggingApp == null) {
                false
            } else {
                dragPosition.x > (drawerStartX + drawerWidthPx + 16f) ||
                    dragPosition.y < (containerHeightPx - drawerBottomMargin - drawerHeightPx - 16f)
            }

            val targetCell = if (isOverTaskbar || !isDraggingOutside || dragPosition == Offset.Zero) {
                null
            } else {
                val localX = dragPosition.x - desktopOuterPadPx - gridMetrics.padXPx
                val localY = dragPosition.y - desktopOuterPadPx - gridMetrics.padYPx
                val c = floor(localX / gridMetrics.cellWidthPx).toInt()
                val r = floor(localY / gridMetrics.cellHeightPx).toInt()
                if (c in 0 until gridMetrics.cols && r in 0 until gridMetrics.rows) Pair(c, r) else null
            }

            val animatedDrawerAlpha by animateFloatAsState(
                targetValue = when {
                    draggingApp == null -> 1f
                    isDraggingOutside -> 0.08f
                    else -> 0.85f
                },
                animationSpec = tween(durationMillis = 180),
                label = "drawerAlpha"
            )

            val animatedScrimAlpha by animateFloatAsState(
                targetValue = when {
                    draggingApp == null -> 0.45f
                    isDraggingOutside -> 0.02f
                    else -> 0.25f
                },
                animationSpec = tween(durationMillis = 180),
                label = "scrimAlpha"
            )

            val currentIsOverTaskbar by rememberUpdatedState(isOverTaskbar)
            val currentIsDraggingOutside by rememberUpdatedState(isDraggingOutside)
            val currentTargetCell by rememberUpdatedState(targetCell)
            val currentDragPos by rememberUpdatedState(dragPosition)
            val currentMetrics by rememberUpdatedState(gridMetrics)
            val currentContainerW by rememberUpdatedState(containerWidthPx)
            val currentContainerH by rememberUpdatedState(containerHeightPx)
            val currentContainerRootOffset by rememberUpdatedState(containerRootOffset)

            // Lớp nền & khung Ngăn kéo căn BottomStart riêng biệt
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = animatedScrimAlpha))
                    .clickable {
                        if (draggingApp == null) {
                            onDismiss()
                        }
                    },
                contentAlignment = Alignment.BottomStart
            ) {

            // Start Menu / Ngăn kéo ứng dụng phong cách Open Android DeX
            Surface(
                modifier = Modifier
                    .padding(start = 16.dp, bottom = 64.dp)
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 620.dp)
                    .fillMaxHeight(0.78f)
                    .graphicsLayer {
                        alpha = animatedDrawerAlpha
                    }
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(enabled = true, onClick = {}),
                color = Color(0xF2171D2B),
                tonalElevation = 16.dp,
                border = BorderStroke(1.dp, Color(0x33FFFFFF))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    // Thanh tìm kiếm hỗ trợ Enter để mở nhanh ứng dụng đầu tiên
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                "Tìm ứng dụng (Enter để mở nhanh)...",
                                color = Color.Gray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF00E5FF)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Xóa tìm kiếm", tint = Color.LightGray)
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                val firstApp = filteredApps.firstOrNull()
                                if (firstApp != null) {
                                    onDismiss()
                                    onLaunchApp(firstApp.packageName)
                                }
                            }
                        ),
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF00E5FF),
                            unfocusedBorderColor = Color(0x33FFFFFF),
                            focusedContainerColor = Color(0x22FFFFFF),
                            unfocusedContainerColor = Color(0x14FFFFFF)
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Bộ lọc phân loại ứng dụng
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(DrawerFilter.entries) { filter ->
                            FilterChip(
                                selected = activeFilter == filter,
                                onClick = { activeFilter = filter },
                                label = { Text(filter.title, fontSize = 12.sp) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (filteredApps.isEmpty()) {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Không tìm thấy ứng dụng phù hợp",
                                color = Color.Gray,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 96.dp),
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredApps, key = { it.packageName }) { app ->
                                val iconBitmap = remember(app.packageName) {
                                    appRepository.getAppIconBitmap(app.packageName)
                                }
                                val isPinnedDesktop = pinnedDesktopApps.any { it.packageName == app.packageName }
                                val isItemBeingDragged = draggingApp?.packageName == app.packageName
                                val itemAlpha = if (isItemBeingDragged) 0.25f else 1f

                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .onGloballyPositioned { coords ->
                                            itemCoords[app.packageName] = coords.positionInRoot() - currentContainerRootOffset
                                        }
                                        .pointerInput(app.packageName) {
                                            awaitPointerEventScope {
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                                        contextMenuApp = app
                                                    }
                                                }
                                            }
                                        }
                                        .pointerInput(app.packageName) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { offset ->
                                                    draggingApp = app
                                                    val startLocal = itemCoords[app.packageName] ?: Offset.Zero
                                                    dragPosition = startLocal + offset
                                                    totalDragDistance = 0f
                                                    dragVelocityX = 0f
                                                    onStartDragIcon(app, offset)
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragPosition += dragAmount
                                                    totalDragDistance += dragAmount.getDistance()
                                                    dragVelocityX = dragVelocityX * 0.7f + dragAmount.x * 0.3f
                                                    onDragIconMove(dragAmount)
                                                },
                                                onDragEnd = {
                                                    val overTaskbar = currentIsOverTaskbar
                                                    val outsideDrawer = currentIsDraggingOutside
                                                    val dropCell = currentTargetCell
                                                    val dropPos = currentDragPos
                                                    val wPx = currentContainerW
                                                    val hPx = currentContainerH

                                                    if (totalDragDistance < 20f) {
                                                        draggingApp = null
                                                        contextMenuApp = app
                                                    } else if (overTaskbar) {
                                                        draggingApp = null
                                                        scope.launch {
                                                            appRepository.pinToTaskbar(app.packageName)
                                                        }
                                                        Toast.makeText(context, "Đã ghim ${app.label} vào Taskbar", Toast.LENGTH_SHORT).show()
                                                        onDragIconEnd()
                                                        onDismiss()
                                                    } else if (outsideDrawer) {
                                                        draggingApp = null
                                                        scope.launch {
                                                            appRepository.pinToDesktop(
                                                                packageName = app.packageName,
                                                                targetCol = dropCell?.first,
                                                                targetRow = dropCell?.second
                                                            )
                                                            if (wPx > 0 && hPx > 0) {
                                                                val fx = (dropPos.x / wPx).coerceIn(0.04f, 0.90f)
                                                                val fy = (dropPos.y / hPx).coerceIn(0.04f, 0.86f)
                                                                appRepository.saveDesktopAppPosition(app.packageName, fx, fy)
                                                            }
                                                        }
                                                        Toast.makeText(context, "Đã đặt ${app.label} vào Màn hình chính", Toast.LENGTH_SHORT).show()
                                                        onDragIconEnd()
                                                        onDismiss()
                                                    } else {
                                                        draggingApp = null
                                                        onDragIconEnd()
                                                    }
                                                    totalDragDistance = 0f
                                                    dragVelocityX = 0f
                                                },
                                                onDragCancel = {
                                                    draggingApp = null
                                                    totalDragDistance = 0f
                                                    dragVelocityX = 0f
                                                    onDragIconEnd()
                                                }
                                            )
                                        }
                                        .clickable {
                                            if (draggingApp == null) {
                                                onDismiss()
                                                onLaunchApp(app.packageName)
                                            }
                                        }
                                        .padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(contentAlignment = Alignment.TopEnd) {
                                        if (iconBitmap != null) {
                                            Image(
                                                bitmap = iconBitmap,
                                                contentDescription = app.label,
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .graphicsLayer { alpha = itemAlpha }
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .background(Color.Gray.copy(alpha = itemAlpha), RoundedCornerShape(12.dp))
                                            )
                                        }

                                        if (isPinnedDesktop) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF7BE28A))
                                                    .border(1.5.dp, Color(0xFF171D2B), CircleShape)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = app.label,
                                        color = Color.White.copy(alpha = itemAlpha),
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                    Spacer(modifier = Modifier.height(8.dp))

                    // Thanh chân Start Menu: hướng dẫn + nút nhanh (Làm mới / Cài đặt / Chế độ chờ)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Nhấn giữ để kéo ra Desktop hoặc Taskbar • Chấm xanh: đã ghim",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        appRepository.refreshApps()
                                        Toast.makeText(context, "Đã làm mới danh sách ứng dụng", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Làm mới", tint = Color.LightGray, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    onDismiss()
                                    onOpenSettings()
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = "Cài đặt", tint = Color.LightGray, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    onDismiss()
                                    onToggleStandby()
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = "Màn hình chờ", tint = Color(0xFF00E5FF), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            }

            // Lớp lưới định vị & icon nổi bám theo ngón tay (căn TopStart khớp 1:1 với DesktopScreen)
            if (draggingApp != null && isDraggingOutside && !isOverTaskbar) {
                Box(modifier = Modifier.fillMaxSize().zIndex(80f)) {
                    for (c in 0 until gridMetrics.cols) {
                        for (r in 0 until gridMetrics.rows) {
                            Box(
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            (desktopOuterPadPx + gridMetrics.padXPx + c * gridMetrics.cellWidthPx + with(density) { 4.dp.toPx() }).toInt(),
                                            (desktopOuterPadPx + gridMetrics.padYPx + r * gridMetrics.cellHeightPx + with(density) { 4.dp.toPx() }).toInt()
                                        )
                                    }
                                    .size((gridMetrics.effectiveIconSize + 24).dp, (gridMetrics.effectiveIconSize + 40).dp)
                                    .border(
                                        width = 1.dp,
                                        color = Color.White.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(18.dp)
                                    )
                            )
                        }
                    }

                    if (targetCell != null) {
                        val indX = desktopOuterPadPx + gridMetrics.padXPx + targetCell.first * gridMetrics.cellWidthPx + with(density) { 4.dp.toPx() }
                        val indY = desktopOuterPadPx + gridMetrics.padYPx + targetCell.second * gridMetrics.cellHeightPx + with(density) { 4.dp.toPx() }
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(indX.toInt(), indY.toInt()) }
                                .size((gridMetrics.effectiveIconSize + 24).dp, (gridMetrics.effectiveIconSize + 40).dp)
                                .background(Color(120, 170, 255).copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                                .border(2.dp, Color(120, 170, 255), RoundedCornerShape(18.dp))
                        )
                    }
                }
            }

            // Preview icon nổi gọn gàng bám ngón tay (không còn thẻ hộp thoại vướng tầm nhìn)
            if (draggingApp != null) {
                val appDragged = draggingApp!!
                val dragIconBitmap = remember(appDragged.packageName) {
                    appRepository.getAppIconBitmap(appDragged.packageName)
                }
                val ghostHalfPx = with(density) { (gridMetrics.effectiveIconSize / 2 + 12).dp.toPx() }
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (dragPosition.x - ghostHalfPx).toInt(),
                                (dragPosition.y - ghostHalfPx).toInt()
                            )
                        }
                        .zIndex(100f)
                        .graphicsLayer {
                            scaleX = 1.14f
                            scaleY = 1.14f
                            rotationZ = animatedTilt
                            shadowElevation = 22.dp.toPx()
                        }
                        .width((gridMetrics.effectiveIconSize + 24).dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xE61E2436))
                        .border(
                            width = 2.dp,
                            color = if (isOverTaskbar) Color(0xFF00FF88) else Color(0xFF78AAFF),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (dragIconBitmap != null) {
                            Image(
                                bitmap = dragIconBitmap,
                                contentDescription = appDragged.label,
                                modifier = Modifier.size(gridMetrics.effectiveIconSize.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(gridMetrics.effectiveIconSize.dp)
                                    .background(Color.Gray, RoundedCornerShape(12.dp))
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = appDragged.label,
                            color = Color.White,
                            fontSize = gridMetrics.effectiveLabelSize.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }

    // Context Menu khi nhấn giữ hoặc chuột phải vào app trong Ngăn kéo
    if (contextMenuApp != null) {
        val app = contextMenuApp!!
        val isPinnedDesktop = pinnedDesktopApps.any { it.packageName == app.packageName }
        val isPinnedTaskbar = pinnedTaskbarApps.any { it.packageName == app.packageName }

        AlertDialog(
            onDismissRequest = { contextMenuApp = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val iconBitmap = remember(app.packageName) {
                        appRepository.getAppIconBitmap(app.packageName)
                    }
                    if (iconBitmap != null) {
                        Image(bitmap = iconBitmap, contentDescription = null, modifier = Modifier.size(36.dp))
                    }
                    Column {
                        Text(text = app.label, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(text = app.packageName, fontSize = 11.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            contextMenuApp = null
                            onDismiss()
                            if (onLaunchAppWithMode != null) onLaunchAppWithMode(app.packageName, DesktopLaunchMode.FREEFORM)
                            else DesktopWindowHelper.launchApp(context, app.packageName, DesktopLaunchMode.FREEFORM)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Mở dạng Cửa sổ nổi (Freeform)", modifier = Modifier.fillMaxWidth(), color = Color(0xFF00E5FF))
                    }

                    TextButton(
                        onClick = {
                            contextMenuApp = null
                            onDismiss()
                            if (onLaunchAppWithMode != null) onLaunchAppWithMode(app.packageName, DesktopLaunchMode.FULLSCREEN)
                            else DesktopWindowHelper.launchApp(context, app.packageName, DesktopLaunchMode.FULLSCREEN)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Mở Toàn màn hình", modifier = Modifier.fillMaxWidth())
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

                    TextButton(
                        onClick = {
                            scope.launch {
                                if (isPinnedDesktop) appRepository.unpinFromDesktop(app.packageName)
                                else appRepository.pinToDesktop(app.packageName)
                            }
                            contextMenuApp = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (isPinnedDesktop) "Bỏ ghim khỏi Màn hình chính" else "Ghim ra Màn hình chính (Desktop)",
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    TextButton(
                        onClick = {
                            scope.launch {
                                if (isPinnedTaskbar) appRepository.unpinFromTaskbar(app.packageName)
                                else appRepository.pinToTaskbar(app.packageName)
                            }
                            contextMenuApp = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (isPinnedTaskbar) "Bỏ ghim khỏi Taskbar" else "Ghim vào Thanh tác vụ (Taskbar)",
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    TextButton(
                        onClick = {
                            appRepository.hideApp(app.packageName)
                            contextMenuApp = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Ẩn ứng dụng khỏi Ngăn kéo", modifier = Modifier.fillMaxWidth(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    TextButton(
                        onClick = {
                            try {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", app.packageName, null)
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {}
                            contextMenuApp = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Thông tin ứng dụng", modifier = Modifier.fillMaxWidth(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { contextMenuApp = null }) {
                    Text("Đóng")
                }
            }
        )
    }
}
