package com.example.dexlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.dexlauncher.DexViewModel
import com.example.dexlauncher.LaunchMode

/**
 * Giao diện Taskbar Overlay dùng chung cho cả Tầng 1 (DexAccessibilityService)
 * và Tầng 2 (OverlayTaskbarService):
 *  - Trạng thái thu gọn: tay nắm mỏng 6dp trong suốt một phần ở đáy màn hình (chạm hoặc vuốt lên để mở).
 *  - Trạng thái mở: Taskbar 42dp có nút thu gọn nhỏ "⌄" ở mép và hỗ trợ vuốt xuống để ẩn.
 *  - Nới toàn màn hình có scrim khi mở AppDrawer hoặc QuickPanel ngay từ overlay.
 */
@Composable
fun TaskbarOverlayHost(
    vm: DexViewModel,
    drawerOpen: Boolean,
    qpOpen: Boolean,
    collapsed: Boolean,
    onSetDrawer: (Boolean) -> Unit,
    onSetQp: (Boolean) -> Unit,
    onSetCollapsed: (Boolean) -> Unit,
    onUserTouch: () -> Unit,
    onLaunchApp: (String, LaunchMode?) -> Unit,
    onOpenSettings: () -> Unit,
    onRecents: () -> Unit,
    onHome: () -> Unit,
    onBack: () -> Unit
) {
    val isExpanded = drawerOpen || qpOpen

    if (collapsed && !isExpanded) {
        var pullUpAccum by remember { mutableFloatStateOf(0f) }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable {
                    onUserTouch()
                    onSetCollapsed(false)
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { pullUpAccum = 0f },
                        onVerticalDrag = { _, dy ->
                            pullUpAccum += dy
                            if (pullUpAccum < -14f) {
                                onUserTouch()
                                onSetCollapsed(false)
                                pullUpAccum = 0f
                            }
                        },
                        onDragEnd = { pullUpAccum = 0f },
                        onDragCancel = { pullUpAccum = 0f }
                    )
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                Modifier
                    .padding(bottom = 2.dp)
                    .width(120.dp)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Color(0x73FFFFFF))
                    .border(0.75.dp, Color(0x6617184A), CircleShape)
            )
        }
        return
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    onUserTouch()
                }
            }
    ) {
        if (isExpanded) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x36000000))
                    .pointerInput(Unit) {
                        detectTapGestures {
                            onSetDrawer(false)
                            onSetQp(false)
                        }
                    }
            )
        }

        if (drawerOpen) {
            AppDrawer(
                vm = vm,
                dimmed = false,
                onOpen = { pkg -> onLaunchApp(pkg, null) },
                onGhost = {},
                onOpenWithMode = { pkg, mode -> onLaunchApp(pkg, mode) },
                onCloseDrawer = { onSetDrawer(false) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 54.dp)
                    .widthIn(max = 567.dp)
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 460.dp)
            )
        }

        if (qpOpen) {
            QuickPanel(
                vm = vm,
                onClose = { onSetQp(false) },
                onOpenSettings = {
                    onSetQp(false)
                    onOpenSettings()
                },
                anchoredTop = false,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 15.dp, bottom = 50.dp)
            )
        }

        var swipeDownAccum by remember { mutableFloatStateOf(0f) }
        Taskbar(
            vm = vm,
            onDrawer = {
                onUserTouch()
                onSetDrawer(!drawerOpen)
                onSetQp(false)
            },
            onTray = {
                onUserTouch()
                onSetQp(!qpOpen)
                onSetDrawer(false)
            },
            onBack = {
                onUserTouch()
                if (isExpanded) {
                    onSetDrawer(false)
                    onSetQp(false)
                } else {
                    onBack()
                }
            },
            onHome = {
                onUserTouch()
                onSetDrawer(false)
                onSetQp(false)
                onHome()
            },
            onRecents = {
                onUserTouch()
                onSetDrawer(false)
                onSetQp(false)
                onRecents()
            },
            onOpen = { pkg -> onLaunchApp(pkg, null) },
            onOpenWithMode = { pkg, mode -> onLaunchApp(pkg, mode) },
            onCollapseOverlay = {
                onSetDrawer(false)
                onSetQp(false)
                onSetCollapsed(true)
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { swipeDownAccum = 0f },
                        onVerticalDrag = { _, dy ->
                            swipeDownAccum += dy
                            if (swipeDownAccum > 24f && !isExpanded) {
                                onSetCollapsed(true)
                                swipeDownAccum = 0f
                            }
                        },
                        onDragEnd = { swipeDownAccum = 0f },
                        onDragCancel = { swipeDownAccum = 0f }
                    )
                }
        )
    }
}
