package com.example.dexlauncher.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.dexlauncher.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Hộp thoại chọn icon cho 1 ứng dụng từ 3 nguồn:
 *  1) Duyệt toàn bộ drawable trong Icon Pack (có tìm kiếm)
 *  2) Chọn icon của bất kỳ ứng dụng đã cài khác
 *  3) Ảnh từ thư viện (crop vuông, 192px PNG) + nút Khôi phục icon gốc
 */
@Composable
fun CustomIconPickerDialog(
    vm: DexViewModel,
    targetApp: AppInfo,
    onPickGalleryImage: () -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }

    val installedPacks by produceState<List<IconPackInfo>>(emptyList()) {
        value = withContext(Dispatchers.IO) { IconPackHelper.findIconPacks(ctx) }
    }
    var selectedPackPkg by remember(vm.str("icon_pack_pkg"), installedPacks) {
        mutableStateOf(
            vm.str("icon_pack_pkg").takeIf { it.isNotBlank() }
                ?: installedPacks.firstOrNull()?.pkg.orEmpty()
        )
    }

    val packMeta by produceState<IconPackMeta?>(null, selectedPackPkg) {
        value = if (selectedPackPkg.isBlank()) null
        else withContext(Dispatchers.IO) { IconPackHelper.getPackMeta(ctx, selectedPackPkg) }
    }

    val filteredDrawables = remember(packMeta, search) {
        val list = packMeta?.allDrawables ?: emptyList()
        val q = search.trim()
        val matching = if (q.isEmpty()) list else list.filter { it.contains(q, ignoreCase = true) }
        matching.take(240)
    }

    val filteredApps = remember(vm.apps.toList(), search) {
        val q = search.trim()
        vm.apps.filter {
            it.pkg != InstalledApps.SETTINGS_ID &&
                (q.isEmpty() || it.label.contains(q, ignoreCase = true) || it.pkg.contains(q, ignoreCase = true))
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .zIndex(50f)
            .background(Color(0x88000000))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(0.92f)
                .heightIn(max = 520.dp)
                .pointerInput(Unit) { detectTapGestures { } },
            shape = RoundedCornerShape(24.dp),
            color = Color(0xF7161924),
            border = BorderStroke(1.dp, Color(0x30FFFFFF)),
            shadowElevation = 28.dp
        ) {
            Column(Modifier.padding(18.dp)) {
                // Tiêu đề + Icon hiện tại của ứng dụng
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        AppTile(
                            app = targetApp,
                            size = 38.dp,
                            customIconPath = vm.customIcons[targetApp.pkg],
                            packIcon = vm.packIcons[targetApp.pkg]
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                "Đổi icon: ${targetApp.label}",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                vm.customIconSources[targetApp.pkg] ?: "Đang dùng icon mặc định / gói icon",
                                color = Color(0xFF9FB4EA),
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (vm.customIcons.containsKey(targetApp.pkg)) {
                            Box(
                                Modifier
                                    .clip(CircleShape)
                                    .background(Color(0x28F87171))
                                    .clickable {
                                        vm.clearCustomIcon(targetApp.pkg)
                                        Toast.makeText(ctx, "Đã khôi phục icon gốc", Toast.LENGTH_SHORT).show()
                                        onDismiss()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("Khôi phục gốc", color = Color(0xFFFCA5A5), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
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
                }

                Spacer(Modifier.height(12.dp))

                // 3 nguồn chọn icon
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(Color(0x1FFFFFFF))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("Gói icon", "Từ ứng dụng", "Ảnh thư viện").forEachIndexed { idx, label ->
                        val active = tab == idx
                        Box(
                            Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(CircleShape)
                                .background(if (active) Color(0xFF7BA3F7) else Color.Transparent)
                                .clickable { tab = idx },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                label,
                                color = if (active) Color(0xFF101322) else Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                if (tab != 2) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(Color(0x1CFFFFFF))
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Search, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f)) {
                            BasicTextField(
                                value = search,
                                onValueChange = { search = it },
                                singleLine = true,
                                textStyle = TextStyle(color = Color.White, fontSize = 12.5.sp),
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { inner ->
                                    if (search.isEmpty()) {
                                        Text(
                                            if (tab == 0) "Tìm tên icon trong gói…" else "Tìm ứng dụng nguồn…",
                                            color = Color(0x88FFFFFF),
                                            fontSize = 12.5.sp
                                        )
                                    }
                                    inner()
                                }
                            )
                        }
                        if (search.isNotEmpty()) {
                            Icon(
                                Icons.Default.Clear,
                                contentDescription = "Xoá",
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp).clickable { search = "" }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                when (tab) {
                    0 -> {
                        if (installedPacks.isEmpty()) {
                            Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    "Chưa phát hiện gói Icon Pack nào trên máy.\nHãy cài Icon Pack từ Play Store (hỗ trợ chuẩn Nova/ADW) hoặc chuyển sang tab \"Từ ứng dụng\" / \"Ảnh thư viện\".",
                                    color = Color(0xFFB0B8CC),
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(bottom = 10.dp)
                            ) {
                                items(installedPacks, key = { it.pkg }) { pack ->
                                    val selected = selectedPackPkg == pack.pkg
                                    Row(
                                        Modifier
                                            .clip(CircleShape)
                                            .background(if (selected) Color(0xFF4271E8) else Color(0x22FFFFFF))
                                            .clickable { selectedPackPkg = pack.pkg }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        pack.icon?.let { bmp ->
                                            Image(bmp, pack.label, Modifier.size(18.dp).clip(RoundedCornerShape(4.dp)))
                                            Spacer(Modifier.width(6.dp))
                                        }
                                        Text(pack.label, color = Color.White, fontSize = 11.sp, maxLines = 1)
                                    }
                                }
                            }

                            if (packMeta == null) {
                                Box(Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.Center) {
                                    Text("Đang đọc danh sách icon của gói…", color = Color(0xFFB0B8CC), fontSize = 12.sp)
                                }
                            } else if (filteredDrawables.isEmpty()) {
                                Box(Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.Center) {
                                    Text("Không tìm thấy icon khớp từ khoá", color = Color(0xFFB0B8CC), fontSize = 12.sp)
                                }
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 68.dp),
                                    modifier = Modifier.fillMaxWidth().weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(filteredDrawables, key = { "$selectedPackPkg:$it" }) { dName ->
                                        val bmp by produceState<ImageBitmap?>(null, selectedPackPkg, dName) {
                                            value = withContext(Dispatchers.IO) {
                                                IconPackHelper.loadDrawableBitmap(ctx, selectedPackPkg, dName)
                                            }
                                        }
                                        Column(
                                            Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0x16FFFFFF))
                                                .clickable {
                                                    val ok = vm.setCustomIconFromPack(targetApp.pkg, selectedPackPkg, dName)
                                                    Toast.makeText(
                                                        ctx,
                                                        if (ok) "Đã áp dụng icon từ gói" else "Không thể tải icon này",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                    if (ok) onDismiss()
                                                }
                                                .padding(6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                                                if (bmp != null) {
                                                    Image(bmp!!, dName, Modifier.fillMaxSize())
                                                } else {
                                                    Box(Modifier.size(28.dp).clip(CircleShape).background(Color(0x22FFFFFF)))
                                                }
                                            }
                                            Spacer(Modifier.height(3.dp))
                                            Text(dName, color = Color(0xFFD0D6E4), fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 74.dp),
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredApps, key = { it.pkg }) { srcApp ->
                                Column(
                                    Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0x14FFFFFF))
                                        .clickable {
                                            val ok = vm.setCustomIconFromApp(targetApp.pkg, srcApp.pkg)
                                            Toast.makeText(
                                                ctx,
                                                if (ok) "Đã lấy icon của ${srcApp.label}" else "Không thể sao chép icon",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            if (ok) onDismiss()
                                        }
                                        .padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    AppTile(srcApp, 38.dp, packIcon = vm.packIcons[srcApp.pkg])
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        srcApp.label,
                                        color = Color.White,
                                        fontSize = 9.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0x1EFFFFFF))
                                    .border(1.dp, Color(0x38FFFFFF), RoundedCornerShape(20.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                AppTile(
                                    app = targetApp,
                                    size = 56.dp,
                                    customIconPath = vm.customIcons[targetApp.pkg],
                                    packIcon = vm.packIcons[targetApp.pkg]
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                "Chọn ảnh từ thiết bị — tự động cắt vuông & lưu 192×192 PNG",
                                color = Color(0xFFB4BCD0),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    onDismiss()
                                    onPickGalleryImage()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7BA3F7))
                            ) {
                                Icon(Icons.Default.PhotoLibrary, null, tint = Color(0xFF101322), modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Chọn ảnh từ Thư viện / Tệp", color = Color(0xFF101322), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
