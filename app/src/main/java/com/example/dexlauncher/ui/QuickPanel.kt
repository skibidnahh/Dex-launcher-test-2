package com.example.dexlauncher.ui

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dexlauncher.DexViewModel
import com.example.dexlauncher.Screen

private val Glass = Color(0x1FFFFFFF)
private val Lilac = Color(0xFFC2B2F6)

/** Quick panel: Wi-Fi, Bluetooth, 6 nút bật/tắt, âm lượng, Media output, công tắc DeX kéo qua lại. */
@Composable
fun QuickPanel(vm: DexViewModel, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    Column(
        modifier
            .width(313.dp)
            .clip(RoundedCornerShape(21.dp))
            .background(Color(0xEB2E2E4A))
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(15.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Wi-Fi", "Đang kết nối", Icons.Default.Wifi, true, Modifier.weight(1f)) {
                runCatching {
                    val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Settings.Panel.ACTION_INTERNET_CONNECTIVITY
                    } else {
                        Settings.ACTION_WIFI_SETTINGS
                    }
                    ctx.startActivity(Intent(action))
                }.onFailure {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                }
            }
            Pill("Bluetooth", "Thiết bị", Icons.Default.Bluetooth, true, Modifier.weight(1f)) {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
            }
        }
        Spacer(Modifier.height(8.dp))
        val tiles = listOf(
            Triple("qs_vib", "Vibrate", Icons.Default.Vibration), Triple("qs_data", "Mobile data", Icons.Default.SwapVert),
            Triple("qs_dark", "Dark mode", Icons.Default.DarkMode), Triple("qs_rec", "Screen recorder", Icons.Default.ScreenshotMonitor),
            Triple("qs_mir", "Switch to mirroring", Icons.Default.Cast), Triple("lock", "Lock", Icons.Default.Lock)
        )
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(21.dp)).background(Glass).padding(vertical = 8.dp)) {
            tiles.chunked(4).forEach { rowTiles ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    rowTiles.forEach { (key, label, icon) ->
                        Tile(label, icon, vm.flag(key), Modifier.weight(1f)) {
                            if (key == "lock") { onClose(); vm.screen = Screen.LOCK } else vm.toggle(key)
                        }
                    }
                    repeat(4 - rowTiles.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(21.dp)).background(Glass).padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.VolumeUp, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Slider(
                value = vm.int("vol") / 100f,
                onValueChange = {
                    vm.setInt("vol", (it * 100).toInt())
                    runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, (it * am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)).toInt(), 0) }
                },
                colors = SliderDefaults.colors(thumbColor = Color(0xFFE9EEFF), activeTrackColor = Color(0xFFF0F0F4), inactiveTrackColor = Color(0x38FFFFFF))
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Pill("Media output", null, Icons.Default.PlayCircle, false, Modifier.width(130.dp)) {}
            DragSwitch(vm.dexOn, { vm.switchDex(it); onClose() }, "DeX", Modifier.weight(1f))
        }
    }
}

@Composable
private fun Pill(title: String, sub: String?, icon: ImageVector, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(49.dp).clip(CircleShape).background(Glass).clickable { onClick() }.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Circle(icon, on)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, color = Color.White, fontSize = 11.sp, maxLines = 1)
            if (sub != null) Text(sub, color = Color(0xB3FFFFFF), fontSize = 8.sp, maxLines = 1)
        }
    }
}

@Composable
private fun Tile(label: String, icon: ImageVector, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clickable { onClick() }, horizontalAlignment = Alignment.CenterHorizontally) {
        Circle(icon, on)
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color.White, fontSize = 9.sp, textAlign = TextAlign.Center, lineHeight = 10.sp, modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun Circle(icon: ImageVector, on: Boolean) {
    Box(Modifier.size(33.dp).clip(CircleShape).background(if (on) Lilac else Color(0x33FFFFFF)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (on) Color(0xFF2B2358) else Color.White, modifier = Modifier.size(18.dp))
    }
}
