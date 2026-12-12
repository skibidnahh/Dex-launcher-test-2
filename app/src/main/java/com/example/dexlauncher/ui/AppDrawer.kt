package com.example.dexlauncher.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.dexlauncher.*

/**
 * App drawer 8 cột + tìm kiếm.
 *  - chạm = mở app (theo chế độ Open Android DeX Freeform hoặc Toàn màn hình)
 *  - NHẤN GIỮ rồi kéo = kéo icon ra desktop (để cuộn dọc vẫn mượt)
 *  - NHẤN GIỮ tại chỗ = hiện QuickActionPopover bên cạnh icon (hỗ trợ đổi icon bằng ảnh)
 */
@Composable
fun AppDrawer(
    vm: DexViewModel,
    dimmed: Boolean,
    onOpen: (String) -> Unit,
    onGhost: (Ghost?) -> Unit,
    onOpenWithMode: (String, LaunchMode) -> Unit = { pkg, _ -> onOpen(pkg) },
    onCloseDrawer: () -> Unit = {},
    onRequestCustomIcon: ((AppInfo) -> Unit)? = null,
    onSystemBarsRehide: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    var menuAppPkg by remember { mutableStateOf<String?>(null) }
    val list = remember(q, vm.apps.toList(), vm.hiddenApps.toList()) {
        vm.apps.filter { app ->
            !vm.isHidden(app.pkg) && app.label.contains(q, ignoreCase = true)
        }
    }

    Column(
        modifier.alpha(if (dimmed) 0.22f else 1f)
            .clip(RoundedCornerShape(27.dp))
            .background(Color(0xE64A4A60))
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(20.dp)
    ) {
        LazyVerticalGrid(GridCells.Fixed(8), Modifier.weight(1f)) {
            items(list, key = { it.pkg }) { app ->
                Box {
                    DrawerIcon(
                        app = app,
                        customIconPath = vm.customIcons[app.pkg],
                        packIcon = vm.packIcons[app.pkg],
                        onOpen = { onOpen(app.pkg) },
                        onGhost = onGhost,
                        onLongTapMenu = { menuAppPkg = app.pkg }
                    )

                    if (menuAppPkg == app.pkg) {
                        val isPinnedTb = vm.isPinnedTaskbar(app.pkg)
                        val isOnDesktop = vm.items.any { it.id == app.pkg }
                        val hasCustomIcon = vm.customIcons.containsKey(app.pkg)

                        val actions = if (app.pkg != InstalledApps.SETTINGS_ID) {
                            buildList {
                                add(
                                    QuickActionItem("Mở Cửa sổ nổi", Icons.Default.OpenInNew) {
                                        menuAppPkg = null
                                        onSystemBarsRehide()
                                        onCloseDrawer()
                                        onOpenWithMode(app.pkg, LaunchMode.FREEFORM)
                                    }
                                )
                                add(
                                    QuickActionItem("Mở Toàn màn hình", Icons.Default.Fullscreen) {
                                        menuAppPkg = null
                                        onSystemBarsRehide()
                                        onCloseDrawer()
                                        onOpenWithMode(app.pkg, LaunchMode.FULLSCREEN)
                                    }
                                )
                                add(
                                    QuickActionItem(
                                        label = if (isPinnedTb) "Bỏ ghim Taskbar" else "Ghim vào Taskbar",
                                        icon = Icons.Default.PushPin,
                                        separatorBefore = true
                                    ) {
                                        menuAppPkg = null
                                        onSystemBarsRehide()
                                        if (isPinnedTb) {
                                            vm.unpinFromTaskbar(app.pkg)
                                            Toast.makeText(ctx, "Đã bỏ ghim khỏi Taskbar", Toast.LENGTH_SHORT).show()
                                        } else {
                                            vm.pinToTaskbar(app.pkg)
                                            Toast.makeText(ctx, "Đã ghim vào Taskbar", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                                add(
                                    QuickActionItem(
                                        label = if (isOnDesktop) "Gỡ khỏi Desktop" else "Ghim ra Desktop",
                                        icon = if (isOnDesktop) Icons.Default.RemoveCircleOutline else Icons.Default.AddToHomeScreen
                                    ) {
                                        menuAppPkg = null
                                        onSystemBarsRehide()
                                        if (isOnDesktop) {
                                            vm.removeItem(app.pkg)
                                            Toast.makeText(ctx, "Đã gỡ khỏi Desktop", Toast.LENGTH_SHORT).show()
                                        } else {
                                            val cell = freeCell(vm.items, DeskItem(app.pkg, ItemType.APP, 0, 0), 0, 0)
                                            if (cell != null) {
                                                vm.addApp(app.pkg, cell.first, cell.second)
                                                Toast.makeText(ctx, "Đã ghim ra Desktop", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                )
                                if (onRequestCustomIcon != null) {
                                    add(
                                        QuickActionItem("Đổi icon…", Icons.Default.Image, separatorBefore = true) {
                                            menuAppPkg = null
                                            onSystemBarsRehide()
                                            onRequestCustomIcon(app)
                                        }
                                    )
                                }
                                if (hasCustomIcon) {
                                    add(
                                        QuickActionItem("Khôi phục icon gốc", Icons.Default.Restore) {
                                            menuAppPkg = null
                                            onSystemBarsRehide()
                                            vm.clearCustomIcon(app.pkg)
                                            Toast.makeText(ctx, "Đã khôi phục icon gốc", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                                add(
                                    QuickActionItem("Thông tin ứng dụng", Icons.Default.Info, separatorBefore = true) {
                                        menuAppPkg = null
                                        onSystemBarsRehide()
                                        runCatching {
                                            ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = Uri.fromParts("package", app.pkg, null)
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            })
                                        }
                                    }
                                )
                                add(
                                    QuickActionItem(
                                        label = "Ẩn khỏi Ngăn ứng dụng",
                                        icon = Icons.Default.VisibilityOff,
                                        isDestructive = true,
                                        separatorBefore = true
                                    ) {
                                        menuAppPkg = null
                                        onSystemBarsRehide()
                                        vm.toggleHiddenApp(app.pkg)
                                        Toast.makeText(ctx, "Đã ẩn ${app.label}", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        } else {
                            listOf(
                                QuickActionItem("Mở DeX Settings", Icons.Default.Settings) {
                                    menuAppPkg = null
                                    onSystemBarsRehide()
                                    onOpen(app.pkg)
                                }
                            )
                        }

                        Popup(
                            alignment = Alignment.TopEnd,
                            offset = IntOffset(12, 0),
                            onDismissRequest = {
                                menuAppPkg = null
                                onSystemBarsRehide()
                            },
                            properties = PopupProperties(focusable = true)
                        ) {
                            QuickActionPopover(actions = actions)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        BasicTextField(
            q, { q = it }, singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
            modifier = Modifier.fillMaxWidth().height(42.dp).clip(CircleShape)
                .background(Color(0x24FFFFFF)).padding(horizontal = 20.dp, vertical = 12.dp),
            decorationBox = { inner ->
                if (q.isEmpty()) Text("Tìm ứng dụng…", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                inner()
            }
        )
    }
}

@Composable
private fun DrawerIcon(
    app: AppInfo,
    customIconPath: String?,
    packIcon: ImageBitmap?,
    onOpen: () -> Unit,
    onGhost: (Ghost?) -> Unit,
    onLongTapMenu: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var topLeft by remember { mutableStateOf(Offset.Zero) }
    var ghost by remember { mutableStateOf<Ghost?>(null) }
    var dragDist by remember { mutableFloatStateOf(0f) }

    Column(
        Modifier.fillMaxWidth().padding(vertical = 4.dp)
            .onGloballyPositioned { topLeft = it.positionInRoot() }
            .pointerInput(app.pkg) { detectTapGestures(onTap = { onOpen() }) }
            .pointerInput(app.pkg) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { off ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        dragDist = 0f
                        val g = Ghost(app)
                        g.pos = topLeft + off
                        ghost = g
                        onGhost(g)
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        dragDist += amount.getDistance()
                        ghost?.let { it.pos = it.pos + amount }
                    },
                    onDragEnd = {
                        if (dragDist < 18f) {
                            ghost = null
                            onGhost(null)
                            onLongTapMenu()
                        } else {
                            ghost?.released = true
                            ghost = null
                        }
                    },
                    onDragCancel = { ghost = null; onGhost(null) }
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppTile(app, 36.dp, customIconPath = customIconPath, packIcon = packIcon)
        Spacer(Modifier.height(4.dp))
        Text(app.label, color = Color.White, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
