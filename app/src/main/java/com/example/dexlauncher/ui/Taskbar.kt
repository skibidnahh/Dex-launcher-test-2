package com.example.dexlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dexlauncher.DexViewModel
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Taskbar 42dp. Các công tắc trong Settings > Taskbar ẩn/hiện nút thật sự. */
@Composable
fun Taskbar(vm: DexViewModel, onDrawer: () -> Unit, onTray: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val now by produceState(LocalDateTime.now()) { while (true) { value = LocalDateTime.now(); delay(1000) } }
    Box(modifier.fillMaxWidth().height(42.dp).background(Color(0xA01D1C57))) {
        Row(Modifier.align(Alignment.CenterStart).padding(start = 33.dp), horizontalArrangement = Arrangement.spacedBy(19.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { repeat(3) { Box(Modifier.size(2.dp, 16.dp).background(Color.White)) } }
            Box(Modifier.size(16.dp).border(2.dp, Color.White, RoundedCornerShape(6.dp)))
            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White, modifier = Modifier.size(18.dp).clickable { onBack() })
        }
        Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Search, null, tint = Color.White, modifier = Modifier.size(20.dp).clickable { onDrawer() })
            if (vm.flag("drawerBtn")) Icon(Icons.Default.Apps, null, tint = Color.White, modifier = Modifier.size(22.dp).clickable { onDrawer() })
            if (vm.flag("pinned")) listOf(0xFF1CB86A, 0xFFFFFFFF, 0xFF6C4DF6, 0xFFD6D6DC, 0xFFD6249F, 0xFFF5123A).forEach {
                Box(Modifier.size(26.dp).clip(CircleShape).background(Color(it)))
            }
        }
        Row(Modifier.align(Alignment.CenterEnd).padding(end = 24.dp).clickable { onTray() }, horizontalArrangement = Arrangement.spacedBy(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.ScreenshotMonitor, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Icon(Icons.Default.VolumeOff, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Icon(Icons.Default.ChatBubble, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Icon(Icons.Default.Wifi, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Icon(Icons.Default.SignalCellularAlt, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xEAE4E4EE)).padding(horizontal = 9.dp, vertical = 2.dp)) {
                Text("51", color = Color(0xFF2B2B3A), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(
                now.format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)) + "\n" + now.format(DateTimeFormatter.ofPattern("EEE, M/d", Locale.ENGLISH)),
                color = Color.White, fontSize = 11.sp, lineHeight = 13.sp, textAlign = TextAlign.End
            )
        }
    }
}

/** Thanh trạng thái khi DeX tắt (chế độ tablet). */
@Composable
fun TabletStatusBar(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val now by produceState(LocalDateTime.now()) { while (true) { value = LocalDateTime.now(); delay(1000) } }
    Row(modifier.fillMaxWidth().height(32.dp).clickable { onClick() }.padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(now.format(DateTimeFormatter.ofPattern("h:mm  EEE, M/d", Locale.ENGLISH)), color = Color.White, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        Icon(Icons.Default.Wifi, null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(10.dp))
        Icon(Icons.Default.SignalCellularAlt, null, tint = Color.White, modifier = Modifier.size(16.dp))
    }
}
