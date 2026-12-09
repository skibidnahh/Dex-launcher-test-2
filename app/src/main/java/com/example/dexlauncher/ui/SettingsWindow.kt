package com.example.dexlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dexlauncher.DexViewModel

private val CardBg = Color(0xFF141923)
private val Blue = Color(0xFF7BA3F7)
private val SubBlue = Color(0xFF8FB0FF)

/** Cửa sổ "Samsung DeX" settings: trang chính + 5 trang con, mọi công tắc/thanh trượt đều lưu lại. */
@Composable
fun SettingsWindow(vm: DexViewModel, onClose: () -> Unit, modifier: Modifier = Modifier) {
    var page by remember { mutableStateOf("main") }
    BackHandler(page != "main") { page = "main" }
    Column(modifier.widthIn(max = 570.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.Black)) {
        // thanh tiêu đề
        Row(Modifier.fillMaxWidth().height(39.dp).background(Color(0xFF0B0D12)).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White, modifier = Modifier.size(20.dp).clickable { if (page == "main") onClose() else page = "main" })
            Spacer(Modifier.weight(1f))
            listOf(Icons.Default.PictureInPicture, Icons.Default.PushPin, Icons.Default.Remove, Icons.Default.OpenInFull, Icons.Default.Close).forEachIndexed { i, ic ->
                Icon(ic, null, tint = Color.White, modifier = Modifier.padding(start = 20.dp).size(18.dp).clickable { if (i >= 2 && i != 3) onClose() })
            }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 31.dp, vertical = 12.dp)) {
            val title = when (page) { "main" -> "Samsung DeX"; "taskbar" -> "Taskbar"; "keyboard" -> "Keyboard"; "mouse" -> "Mouse and trackpad"; "display" -> "Display"; else -> "Screen timeout for connected display" }
            Row(Modifier.padding(bottom = 14.dp).clickable { if (page == "main") onClose() else page = "main" }, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.ChevronLeft, null, tint = Color(0xFFB5C9FF)); Spacer(Modifier.width(8.dp))
                Text(title, color = Color(0xFFB5C9FF), fontSize = 17.sp, fontWeight = FontWeight.Medium)
            }
            when (page) {
                "main" -> {
                    SCard {
                        SRow("Font size", onClick = { page = "display" }); SRow("Screen zoom", onClick = { page = "display" })
                        SRow("Screen timeout for connected display", "After ${vm.str("to")} of inactivity.", { page = "timeout" })
                        SRow("Wallpaper"); SRow("Display resolution", vm.str("res"), { page = "display" })
                        ToggleRow(vm, "App icon badges", "badge", last = true)
                    }
                    SCard { SRow("Taskbar", onClick = { page = "taskbar" }, last = true) }
                    SCard { SRow("Keyboard", onClick = { page = "keyboard" }); SRow("Mouse and trackpad", onClick = { page = "mouse" }, last = true) }
                    SCard {
                        ToggleRow(vm, "Set default audio output", "audio", "Play sounds through the connected TV or monitor by default when Samsung DeX starts.")
                        SRow("How to use Samsung DeX", last = true)
                    }
                    SCard { SRow("About Samsung DeX"); SRow("Contact us"); SRow("Reset desktop layout", onClick = { vm.resetLayout() }, last = true) }
                }
                "taskbar" -> { SCard { ToggleRow(vm, "Show app drawer button", "drawerBtn"); ToggleRow(vm, "Show pinned apps", "pinned"); ToggleRow(vm, "Show recent apps", "recents"); ToggleRow(vm, "Auto-hide taskbar", "autohide"); ToggleRow(vm, "Lock taskbar", "lockbar", last = true) } }
                "keyboard" -> { SCard { ToggleRow(vm, "Show on-screen keyboard", "kbd"); ToggleRow(vm, "Auto-capitalize", "cap"); ToggleRow(vm, "Key repeat", "rep"); ToggleRow(vm, "Show keyboard shortcuts", "short", last = true) } }
                "mouse" -> {
                    SCard { ToggleRow(vm, "Tap to click", "tap"); ToggleRow(vm, "Natural scrolling", "nat"); ToggleRow(vm, "Swap primary button", "swap"); ToggleRow(vm, "Show pointer trail", "trail", last = true) }
                    SCard { SliderRow(vm, "Pointer speed", "ps"); SliderRow(vm, "Scroll speed", "ss", last = true) }
                }
                "display" -> {
                    SCard { SliderRow(vm, "Font size", "fs"); SliderRow(vm, "Screen zoom", "zm", last = true) }
                    SCard { listOf("HD", "FHD", "WQHD").forEachIndexed { i, r -> RadioRow(vm, r, "res", last = i == 2) } }
                }
                else -> SCard { listOf("1 minute", "5 minutes", "10 minutes", "30 minutes", "Never").forEachIndexed { i, r -> RadioRow(vm, r, "to", last = i == 4) } }
            }
        }
    }
}

/* ───────── các dòng dùng lại được ───────── */
@Composable private fun SCard(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(19.dp)).background(CardBg), content = content)

@Composable
fun SRow(title: String, sub: String? = null, onClick: (() -> Unit)? = null, last: Boolean = false, trailing: @Composable () -> Unit = {}) {
    Column {
        Row(
            Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { onClick() } else Modifier).padding(horizontal = 18.dp, vertical = 11.dp).heightIn(min = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 12.sp)
                if (sub != null) Text(sub, color = SubBlue, fontSize = 9.sp)
            }
            trailing()
        }
        if (!last) HorizontalDivider(color = Color(0xFF2A303C))
    }
}

@Composable
fun ToggleRow(vm: DexViewModel, title: String, key: String, sub: String? = null, last: Boolean = false) =
    SRow(title, sub, { vm.toggle(key) }, last) { DexToggle(vm.flag(key), { vm.setFlag(key, it) }) }

@Composable
fun SliderRow(vm: DexViewModel, title: String, key: String, last: Boolean = false) {
    Column {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
            Text(title, color = Color.White, fontSize = 12.sp)
            Slider(vm.int(key) / 100f, { vm.setInt(key, (it * 100).toInt()) })
        }
        if (!last) HorizontalDivider(color = Color(0xFF2A303C))
    }
}

@Composable
fun RadioRow(vm: DexViewModel, title: String, key: String, last: Boolean = false) =
    SRow(title, null, { vm.setStr(key, title) }, last) { if (vm.str(key) == title) Icon(Icons.Default.Check, null, tint = Blue, modifier = Modifier.size(16.dp)) }
