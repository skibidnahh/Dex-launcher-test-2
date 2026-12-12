package com.example.dexlauncher.ui

import android.Manifest
import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.database.ContentObserver
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.telephony.TelephonyManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import com.example.dexlauncher.DexAccessibilityService
import com.example.dexlauncher.DexViewModel
import com.example.dexlauncher.FreeformLauncher
import com.example.dexlauncher.ShizukuBridge
import com.example.dexlauncher.ShizukuStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Glass = Color(0x1FFFFFFF)
private val Lilac = Color(0xFFC2B2F6)
private val BlueAccent = Color(0xFF7BA3F7)

private data class QuickTileDef(val key: String, val label: String, val icon: ImageVector)

private val AllQuickTiles = listOf(
    QuickTileDef("qs_flash", "Đèn pin", Icons.Default.FlashlightOn),
    QuickTileDef("qs_rot", "Tự xoay", Icons.Default.ScreenRotation),
    QuickTileDef("qs_dnd", "Không làm phiền", Icons.Default.DoNotDisturbOn),
    QuickTileDef("qs_vib", "Chuông / Rung", Icons.Default.Vibration),
    QuickTileDef("qs_overlay", "Taskbar nổi", Icons.Default.Layers),
    QuickTileDef("qs_wifi", "Wi-Fi", Icons.Default.Wifi),
    QuickTileDef("qs_data", "Dữ liệu di động", Icons.Default.SwapVert),
    QuickTileDef("qs_bt", "Bluetooth", Icons.Default.Bluetooth),
    QuickTileDef("qs_airplane", "Chế độ máy bay", Icons.Default.AirplanemodeActive),
    QuickTileDef("qs_location", "Vị trí", Icons.Default.LocationOn),
    QuickTileDef("qs_nfc", "NFC", Icons.Default.Nfc),
    QuickTileDef("qs_hotspot", "Điểm phát sóng", Icons.Default.WifiTethering),
    QuickTileDef("qs_saver", "Tiết kiệm pin", Icons.Default.BatterySaver),
    QuickTileDef("qs_dark", "Chế độ tối", Icons.Default.DarkMode),
    QuickTileDef("qs_mir", "Phản chiếu", Icons.Default.Cast),
    QuickTileDef("qs_rec", "Quay màn hình", Icons.Default.ScreenshotMonitor),
    QuickTileDef("qs_lock", "Khóa màn hình", Icons.Default.Lock),
    QuickTileDef("qs_freeform", "Freeform", Icons.Default.OpenInNew),
    QuickTileDef("qs_settings", "Cài đặt DeX", Icons.Default.Settings)
)

private val SectionLabels = mapOf(
    "wifi_bt" to ("Kết nối & Chế độ chuông" to "qs_show_wifi"),
    "tiles" to ("Lưới nút bật nhanh" to "qs_show_tiles"),
    "sliders" to ("Âm lượng & Độ sáng" to "qs_show_sliders"),
    "media" to ("Đầu ra âm thanh (Media)" to "qs_show_media")
)

private data class SystemQuickState(
    val mediaVol: Int = 0,
    val mediaMax: Int = 15,
    val ringVol: Int = 0,
    val ringMax: Int = 7,
    val notifVol: Int = 0,
    val notifMax: Int = 7,
    val alarmVol: Int = 0,
    val alarmMax: Int = 7,
    val ringerMode: Int = AudioManager.RINGER_MODE_NORMAL,
    val brightness: Int = 128,
    val autoBrightness: Boolean = false,
    val autoRotate: Boolean = false,
    val dndOn: Boolean = false,
    val wifiOn: Boolean = false,
    val wifiConnected: Boolean = false,
    val mobileDataOn: Boolean = false,
    val btOn: Boolean = false,
    val airplaneOn: Boolean = false,
    val locationOn: Boolean = false,
    val nfcOn: Boolean = false,
    val hotspotOn: Boolean = false,
    val powerSaverOn: Boolean = false,
    val darkModeOn: Boolean = false
)

private fun readSystemQuickState(ctx: Context): SystemQuickState {
    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    val mediaMax = runCatching { am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) }.getOrNull() ?: 15
    val ringMax = runCatching { am?.getStreamMaxVolume(AudioManager.STREAM_RING)?.coerceAtLeast(1) }.getOrNull() ?: 7
    val notifMax = runCatching { am?.getStreamMaxVolume(AudioManager.STREAM_NOTIFICATION)?.coerceAtLeast(1) }.getOrNull() ?: 7
    val alarmMax = runCatching { am?.getStreamMaxVolume(AudioManager.STREAM_ALARM)?.coerceAtLeast(1) }.getOrNull() ?: 7

    val btEnabled = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            false
        } else {
            val bm = ctx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            bm?.adapter?.isEnabled == true
        }
    }.getOrDefault(false)

    val mobileData = runCatching {
        val activeCaps = cm?.getNetworkCapabilities(cm.activeNetwork)
        val viaNet = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val viaTm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { tm?.isDataEnabled == true }.getOrDefault(false)
        } else false
        viaNet || viaTm
    }.getOrDefault(false)

    val hotspotEnabled = runCatching {
        val m = wm?.javaClass?.getDeclaredMethod("isWifiApEnabled")
        m?.isAccessible = true
        (m?.invoke(wm) as? Boolean) == true
    }.getOrDefault(false)

    val locationEnabled = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lm?.isLocationEnabled == true
        } else {
            @Suppress("DEPRECATION")
            Settings.Secure.getInt(ctx.contentResolver, Settings.Secure.LOCATION_MODE, 0) != 0
        }
    }.getOrDefault(false)

    return SystemQuickState(
        mediaVol = runCatching { am?.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrNull() ?: 0,
        mediaMax = mediaMax,
        ringVol = runCatching { am?.getStreamVolume(AudioManager.STREAM_RING) }.getOrNull() ?: 0,
        ringMax = ringMax,
        notifVol = runCatching { am?.getStreamVolume(AudioManager.STREAM_NOTIFICATION) }.getOrNull() ?: 0,
        notifMax = notifMax,
        alarmVol = runCatching { am?.getStreamVolume(AudioManager.STREAM_ALARM) }.getOrNull() ?: 0,
        alarmMax = alarmMax,
        ringerMode = runCatching { am?.ringerMode }.getOrNull() ?: AudioManager.RINGER_MODE_NORMAL,
        brightness = runCatching { Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) }.getOrDefault(128).coerceIn(0, 255),
        autoBrightness = runCatching { Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) }.getOrDefault(0) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
        autoRotate = runCatching { Settings.System.getInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) }.getOrDefault(0) == 1,
        dndOn = runCatching { nm != null && nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL }.getOrDefault(false),
        wifiOn = runCatching { wm?.isWifiEnabled == true }.getOrDefault(false),
        wifiConnected = FreeformLauncher.isWifiConnected(ctx),
        mobileDataOn = mobileData,
        btOn = btEnabled,
        airplaneOn = runCatching { Settings.Global.getInt(ctx.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) }.getOrDefault(0) == 1,
        locationOn = locationEnabled,
        nfcOn = runCatching { NfcAdapter.getDefaultAdapter(ctx)?.isEnabled == true }.getOrDefault(false),
        hotspotOn = hotspotEnabled,
        powerSaverOn = runCatching { pm?.isPowerSaveMode == true }.getOrDefault(false),
        darkModeOn = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    )
}

/**
 * Quick Panel đồng bộ trực tiếp với API hệ thống Android:
 *  - Âm lượng Media / Chuông / Thông báo / Báo thức + Độ sáng màn hình & Tự động
 *  - Chế độ chuông (Âm thanh / Rung / Im lặng), Đèn pin (CameraManager), Tự xoay, DND, Wi-Fi, Dữ liệu, Bluetooth, Máy bay, Vị trí, NFC, Hotspot, Tiết kiệm pin, Tối, Cast, Quay màn hình...
 *  - Chỉnh sửa bố cục bằng nút bút: kéo-thả đổi vị trí nút (kèm < >), ẩn/hiện & sắp xếp từng khối.
 */
@Composable
fun QuickPanel(
    vm: DexViewModel,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit = {},
    anchoredTop: Boolean = false,
    onSystemBarsRehide: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val nm = remember { ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager }
    val camMgr = remember { ctx.getSystemService(Context.CAMERA_SERVICE) as? CameraManager }
    val connMgr = remember { ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }
    val scope = rememberCoroutineScope()

    var isEditMode by remember { mutableStateOf(false) }
    var state by remember { mutableStateOf(readSystemQuickState(ctx)) }
    var torchOn by remember { mutableStateOf(false) }
    var swipeCloseAccum by remember { mutableFloatStateOf(0f) }
    val busyKeys = remember { mutableStateMapOf<String, Boolean>() }
    val shizukuStatus = ShizukuBridge.status
    val shizukuReady = shizukuStatus == ShizukuStatus.READY

    val torchCameraId = remember {
        runCatching {
            camMgr?.cameraIdList?.firstOrNull { id ->
                val chars = camMgr.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val lensFacing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && lensFacing == CameraCharacteristics.LENS_FACING_BACK
            } ?: camMgr?.cameraIdList?.firstOrNull { id ->
                camMgr.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    // Đăng ký Receiver + ContentObserver + NetworkCallback + TorchCallback liên tục khi QuickPanel mở; dọn sạch khi đóng
    DisposableEffect(ctx) {
        state = readSystemQuickState(ctx)
        ShizukuBridge.refreshStatus(ctx)
        val mainHandler = Handler(Looper.getMainLooper())

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                state = readSystemQuickState(ctx)
            }
        }
        val filter = IntentFilter().apply {
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            @Suppress("DEPRECATION")
            addAction(ConnectivityManager.CONNECTIVITY_ACTION)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(LocationManager.PROVIDERS_CHANGED_ACTION)
            addAction(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                addAction(NotificationManager.ACTION_NOTIFICATION_POLICY_ACCESS_GRANTED_CHANGED)
            }
            addAction("android.bluetooth.adapter.action.STATE_CHANGED")
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ctx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                ctx.registerReceiver(receiver, filter)
            }
        }

        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                mainHandler.post { state = readSystemQuickState(ctx) }
            }
            override fun onLost(network: Network) {
                mainHandler.post { state = readSystemQuickState(ctx) }
            }
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                mainHandler.post { state = readSystemQuickState(ctx) }
            }
        }
        runCatching { connMgr?.registerDefaultNetworkCallback(networkCallback) }

        val observer = object : ContentObserver(mainHandler) {
            override fun onChange(selfChange: Boolean) {
                state = readSystemQuickState(ctx)
            }
        }
        runCatching {
            ctx.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        }

        val torchCallback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == torchCameraId) torchOn = enabled
            }
        }
        runCatching { camMgr?.registerTorchCallback(torchCallback, mainHandler) }

        onDispose {
            runCatching { ctx.unregisterReceiver(receiver) }
            runCatching { connMgr?.unregisterNetworkCallback(networkCallback) }
            runCatching { ctx.contentResolver.unregisterContentObserver(observer) }
            runCatching { camMgr?.unregisterTorchCallback(torchCallback) }
        }
    }

    fun refreshState() {
        state = readSystemQuickState(ctx)
    }

    fun runQuickShell(key: String, command: String, failMsg: String, fallback: (() -> Unit)? = null) {
        if (busyKeys[key] == true) return
        scope.launch {
            busyKeys[key] = true
            val res = ShizukuBridge.runShell(ctx, command)
            delay(350L)
            refreshState()
            busyKeys[key] = false
            if (!res.ok) {
                if (fallback != null) {
                    Toast.makeText(ctx, "$failMsg (${res.output.ifBlank { "mã ${res.exitCode}" }}) — mở cài đặt", Toast.LENGTH_SHORT).show()
                    fallback()
                } else {
                    Toast.makeText(ctx, "$failMsg: ${res.output.ifBlank { "Lỗi mã ${res.exitCode}" }}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun openSystemActivity(intent: Intent, fallbackMsg: String) {
        val ok = runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!ok) Toast.makeText(ctx, fallbackMsg, Toast.LENGTH_SHORT).show()
    }

    fun ensureWriteSettings(): Boolean {
        if (Settings.System.canWrite(ctx)) return true
        Toast.makeText(ctx, "Hãy cấp quyền Ghi cài đặt hệ thống để chỉnh trực tiếp", Toast.LENGTH_SHORT).show()
        openSystemActivity(
            Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}")),
            "Không thể mở trang cấp quyền Ghi cài đặt"
        )
        return false
    }

    fun ensureDndPolicy(): Boolean {
        if (nm != null && nm.isNotificationPolicyAccessGranted) return true
        Toast.makeText(ctx, "Hãy cấp quyền Không làm phiền (DND) để bật chế độ Im lặng", Toast.LENGTH_SHORT).show()
        openSystemActivity(
            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
            "Không thể mở cài đặt Không làm phiền"
        )
        return false
    }

    fun setStreamVol(stream: Int, pctFraction: Float, maxVol: Int) {
        val target = (pctFraction * maxVol).toInt().coerceIn(0, maxVol)
        runCatching {
            am?.setStreamVolume(stream, target, 0)
            refreshState()
        }.onFailure {
            Toast.makeText(ctx, "Không điều chỉnh được mức âm lượng này", Toast.LENGTH_SHORT).show()
        }
    }

    fun applyRingerMode(mode: Int) {
        if (mode == AudioManager.RINGER_MODE_SILENT && !ensureDndPolicy()) return
        runCatching {
            am?.ringerMode = mode
            refreshState()
        }.onFailure {
            Toast.makeText(ctx, "Không thể đổi chế độ chuông", Toast.LENGTH_SHORT).show()
        }
    }

    fun handleTileClick(key: String) {
        when (key) {
            "qs_flash" -> {
                val id = torchCameraId
                if (id == null || camMgr == null) {
                    Toast.makeText(ctx, "Thiết bị không có đèn flash", Toast.LENGTH_SHORT).show()
                } else {
                    runCatching {
                        camMgr.setTorchMode(id, !torchOn)
                    }.onFailure {
                        Toast.makeText(ctx, "Không thể bật/tắt đèn pin lúc này", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            "qs_rot" -> {
                if (Settings.System.canWrite(ctx)) {
                    runCatching {
                        Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (state.autoRotate) 0 else 1)
                        refreshState()
                    }.onFailure { Toast.makeText(ctx, "Không thể đổi tự xoay", Toast.LENGTH_SHORT).show() }
                } else if (shizukuReady) {
                    val next = if (state.autoRotate) 0 else 1
                    runQuickShell("qs_rot", "settings put system accelerometer_rotation $next", "Không thể đổi tự xoay")
                } else {
                    ensureWriteSettings()
                }
            }
            "qs_dnd" -> {
                if (nm != null && nm.isNotificationPolicyAccessGranted) {
                    runCatching {
                        val next = if (state.dndOn) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY
                        nm.setInterruptionFilter(next)
                        refreshState()
                    }.onFailure { Toast.makeText(ctx, "Không thể bật/tắt Không làm phiền", Toast.LENGTH_SHORT).show() }
                } else if (shizukuReady) {
                    val cmd = if (state.dndOn) "cmd notification set_dnd off" else "cmd notification set_dnd priority"
                    runQuickShell("qs_dnd", cmd, "Không thể bật/tắt Không làm phiền")
                } else {
                    ensureDndPolicy()
                }
            }
            "qs_vib" -> {
                val next = when (state.ringerMode) {
                    AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                    AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
                    else -> AudioManager.RINGER_MODE_NORMAL
                }
                applyRingerMode(next)
            }
            "qs_overlay" -> {
                val next = !vm.flag("overlay_taskbar_enabled")
                vm.setFlag("overlay_taskbar_enabled", next)
                if (next && !Settings.canDrawOverlays(ctx) && DexAccessibilityService.instance == null) {
                    Toast.makeText(ctx, "Hãy cấp quyền Hiển thị trên ứng dụng khác (Overlay) hoặc bật Trợ năng", Toast.LENGTH_LONG).show()
                    openSystemActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")),
                        "Không mở được trang cấp quyền Overlay"
                    )
                } else {
                    Toast.makeText(ctx, if (next) "Đã bật Taskbar nổi trên mọi app" else "Đã tắt Taskbar nổi", Toast.LENGTH_SHORT).show()
                }
            }
            "qs_wifi" -> {
                if (shizukuReady) {
                    runQuickShell("qs_wifi", if (state.wifiOn) "svc wifi disable" else "svc wifi enable", "Không thể bật/tắt Wi-Fi")
                } else {
                    Toast.makeText(ctx, "Cài Shizuku để bật/tắt Wi-Fi ngay tại đây", Toast.LENGTH_SHORT).show()
                    val act = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS
                    openSystemActivity(Intent(act), "Không mở được bảng Wi-Fi")
                }
            }
            "qs_data" -> {
                if (shizukuReady) {
                    runQuickShell("qs_data", if (state.mobileDataOn) "svc data disable" else "svc data enable", "Không thể bật/tắt Dữ liệu di động")
                } else {
                    Toast.makeText(ctx, "Cài Shizuku để bật/tắt Dữ liệu di động ngay tại đây", Toast.LENGTH_SHORT).show()
                    val act = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_INTERNET_CONNECTIVITY else Settings.ACTION_DATA_ROAMING_SETTINGS
                    openSystemActivity(Intent(act), "Không mở được cài đặt Dữ liệu di động")
                }
            }
            "qs_bt" -> {
                if (shizukuReady) {
                    runQuickShell("qs_bt", if (state.btOn) "svc bluetooth disable" else "svc bluetooth enable", "Không thể bật/tắt Bluetooth")
                } else {
                    Toast.makeText(ctx, "Cài Shizuku để bật/tắt Bluetooth ngay tại đây", Toast.LENGTH_SHORT).show()
                    openSystemActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "Không mở được cài đặt Bluetooth")
                }
            }
            "qs_airplane" -> {
                if (shizukuReady) {
                    val cmd = if (state.airplaneOn) "cmd connectivity airplane-mode disable" else "cmd connectivity airplane-mode enable"
                    runQuickShell("qs_airplane", cmd, "Không thể đổi Chế độ máy bay")
                } else {
                    Toast.makeText(ctx, "Cài Shizuku để bật/tắt Chế độ máy bay ngay tại đây", Toast.LENGTH_SHORT).show()
                    openSystemActivity(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS), "Không mở được Chế độ máy bay")
                }
            }
            "qs_location" -> {
                if (shizukuReady) {
                    val cmd = "cmd location set-location-enabled ${!state.locationOn}"
                    runQuickShell("qs_location", cmd, "Không thể bật/tắt Vị trí")
                } else {
                    openSystemActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS), "Không mở được cài đặt Vị trí")
                }
            }
            "qs_nfc" -> {
                if (NfcAdapter.getDefaultAdapter(ctx) == null) {
                    Toast.makeText(ctx, "Thiết bị không hỗ trợ NFC", Toast.LENGTH_SHORT).show()
                } else if (shizukuReady) {
                    runQuickShell("qs_nfc", if (state.nfcOn) "svc nfc disable" else "svc nfc enable", "Không thể bật/tắt NFC")
                } else {
                    openSystemActivity(Intent(Settings.ACTION_NFC_SETTINGS), "Không mở được cài đặt NFC")
                }
            }
            "qs_hotspot" -> {
                val openTether = {
                    val started = runCatching {
                        ctx.startActivity(Intent("android.settings.TETHER_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        true
                    }.getOrDefault(false)
                    if (!started) openSystemActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS), "Không mở được cài đặt Điểm phát sóng")
                }
                if (shizukuReady) {
                    val cmd = if (state.hotspotOn) "cmd wifi stop-softap" else "cmd wifi start-softap dexlauncher open"
                    runQuickShell("qs_hotspot", cmd, "Không bật/tắt trực tiếp được Hotspot", fallback = openTether)
                } else {
                    openTether()
                }
            }
            "qs_saver" -> {
                if (shizukuReady) {
                    val next = if (state.powerSaverOn) 0 else 1
                    runQuickShell("qs_saver", "settings put global low_power $next", "Không thể đổi Tiết kiệm pin")
                } else {
                    openSystemActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS), "Không mở được cài đặt Tiết kiệm pin")
                }
            }
            "qs_dark" -> {
                if (shizukuReady) {
                    val cmd = if (state.darkModeOn) "cmd uimode night no" else "cmd uimode night yes"
                    runQuickShell("qs_dark", cmd, "Không thể đổi Chế độ tối")
                } else {
                    openSystemActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS), "Không mở được cài đặt Hiển thị / Chế độ tối")
                }
            }
            "qs_mir" -> openSystemActivity(Intent(Settings.ACTION_CAST_SETTINGS), "Thiết bị không có cài đặt Phản chiếu / Cast")
            "qs_rec" -> {
                val candidates = listOf(
                    Intent("android.intent.action.SCREEN_RECORD"),
                    Intent().setComponent(ComponentName("com.android.systemui", "com.android.systemui.screenrecord.ScreenRecordDialogActivity")),
                    Intent().setComponent(ComponentName("com.samsung.android.app.smartcapture", "com.samsung.android.app.smartcapture.screenrecorder.ScreenRecorderActivity"))
                )
                val ok = candidates.any { intent ->
                    runCatching {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        ctx.startActivity(intent)
                        true
                    }.getOrDefault(false)
                }
                if (!ok) {
                    Toast.makeText(ctx, "Hãy dùng nút Quay màn hình trong thanh thông báo hệ thống Android", Toast.LENGTH_SHORT).show()
                }
            }
            "qs_lock" -> {
                onClose()
                onSystemBarsRehide()
                vm.lockNow()
            }
            "qs_freeform" -> vm.toggle("launch_freeform")
            "qs_settings" -> {
                onClose()
                onOpenSettings()
            }
        }
    }

    fun tileVisualState(key: String): Pair<Boolean, String> {
        val label = AllQuickTiles.firstOrNull { it.key == key }?.label ?: key
        val active = when (key) {
            "qs_flash" -> torchOn
            "qs_rot" -> state.autoRotate
            "qs_dnd" -> state.dndOn
            "qs_vib" -> state.ringerMode != AudioManager.RINGER_MODE_NORMAL
            "qs_overlay" -> vm.flag("overlay_taskbar_enabled")
            "qs_wifi" -> state.wifiOn
            "qs_data" -> state.mobileDataOn
            "qs_bt" -> state.btOn
            "qs_airplane" -> state.airplaneOn
            "qs_location" -> state.locationOn
            "qs_nfc" -> state.nfcOn
            "qs_hotspot" -> state.hotspotOn
            "qs_saver" -> state.powerSaverOn
            "qs_dark" -> state.darkModeOn
            "qs_freeform" -> vm.flag("launch_freeform")
            else -> false
        }
        val dynamicLabel = if (key == "qs_vib") {
            when (state.ringerMode) {
                AudioManager.RINGER_MODE_VIBRATE -> "Đang Rung"
                AudioManager.RINGER_MODE_SILENT -> "Im lặng"
                else -> "Chuông"
            }
        } else label
        return active to dynamicLabel
    }

    Box(
        modifier
            .width(342.dp)
            .heightIn(max = 580.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xF2292942))
            .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(22.dp))
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            if (anchoredTop) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = { swipeCloseAccum = 0f },
                                onVerticalDrag = { _, dy -> swipeCloseAccum += dy },
                                onDragEnd = {
                                    if (swipeCloseAccum < -40f) {
                                        onClose()
                                        onSystemBarsRehide()
                                    }
                                    swipeCloseAccum = 0f
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.width(42.dp).height(4.dp).clip(CircleShape).background(Color(0x55FFFFFF)))
                }
            }

            // Tiêu đề Quick Panel + nút Bút chỉnh sửa
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isEditMode) "Chỉnh sửa Quick Panel" else "Bảng điều khiển nhanh",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isEditMode) {
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(Color(0x28FFFFFF))
                                .clickable {
                                    vm.resetQuickPanel()
                                    Toast.makeText(ctx, "Đã đặt lại Quick Panel", Toast.LENGTH_SHORT).show()
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Đặt lại", color = Color.White, fontSize = 10.sp)
                        }
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(Lilac)
                                .clickable { isEditMode = false }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Hoàn tất", color = Color(0xFF231C4A), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(0x1FFFFFFF))
                                .clickable { isEditMode = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Chỉnh sửa Quick Panel", tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }

            if (!isEditMode) {
                vm.quickSections.forEach { sectionKey ->
                    val enabled = SectionLabels[sectionKey]?.second?.let { vm.flag(it) } ?: true
                    if (!enabled) return@forEach

                    when (sectionKey) {
                        "wifi_bt" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Pill(
                                        title = "Wi-Fi",
                                        sub = when {
                                            busyKeys["qs_wifi"] == true -> "Đang xử lý…"
                                            state.wifiConnected -> "Đã kết nối"
                                            state.wifiOn -> "Đang bật"
                                            !shizukuReady -> "Mở bảng (cần Shizuku)"
                                            else -> "Đã tắt"
                                        },
                                        icon = if (state.wifiOn) Icons.Default.Wifi else Icons.Default.WifiOff,
                                        on = state.wifiOn || state.wifiConnected,
                                        busy = busyKeys["qs_wifi"] == true,
                                        modifier = Modifier.weight(1f)
                                    ) { handleTileClick("qs_wifi") }

                                    Pill(
                                        title = "Bluetooth",
                                        sub = when {
                                            busyKeys["qs_bt"] == true -> "Đang xử lý…"
                                            state.btOn -> "Đang bật"
                                            !shizukuReady -> "Mở bảng (cần Shizuku)"
                                            else -> "Đã tắt"
                                        },
                                        icon = Icons.Default.Bluetooth,
                                        on = state.btOn,
                                        busy = busyKeys["qs_bt"] == true,
                                        modifier = Modifier.weight(1f)
                                    ) { handleTileClick("qs_bt") }
                                }
                                if (!shizukuReady) {
                                    Text(
                                        text = when (shizukuStatus) {
                                            ShizukuStatus.NOT_INSTALLED -> "Cài Shizuku để bật/tắt Wi-Fi, Bluetooth, Dữ liệu ngay tại đây"
                                            ShizukuStatus.NOT_RUNNING -> "Mở ứng dụng Shizuku để bật/tắt trực tiếp Wi-Fi, Bluetooth, Dữ liệu"
                                            ShizukuStatus.PERMISSION_REQUIRED -> "Cấp quyền Shizuku trong Cài đặt để bật/tắt trực tiếp"
                                            ShizukuStatus.READY -> ""
                                        },
                                        color = Color(0x99CBD5E1),
                                        fontSize = 8.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }

                                // Chế độ chuông thật: Âm thanh / Rung / Im lặng
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(CircleShape)
                                        .background(Glass)
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(
                                        Triple(AudioManager.RINGER_MODE_NORMAL, "Âm thanh", Icons.AutoMirrored.Filled.VolumeUp),
                                        Triple(AudioManager.RINGER_MODE_VIBRATE, "Rung", Icons.Default.Vibration),
                                        Triple(AudioManager.RINGER_MODE_SILENT, "Im lặng", Icons.AutoMirrored.Filled.VolumeOff)
                                    ).forEach { (mode, label, icon) ->
                                        val selected = state.ringerMode == mode
                                        Row(
                                            Modifier
                                                .weight(1f)
                                                .height(32.dp)
                                                .clip(CircleShape)
                                                .background(if (selected) Lilac else Color.Transparent)
                                                .clickable { applyRingerMode(mode) }
                                                .padding(horizontal = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(icon, null, tint = if (selected) Color(0xFF2B2358) else Color.White, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                label,
                                                color = if (selected) Color(0xFF2B2358) else Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }

                        "tiles" -> {
                            val activeKeys = vm.quickTiles.toList()
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Glass)
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                            ) {
                                activeKeys.chunked(4).forEach { rowKeys ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                        rowKeys.forEach { key ->
                                            val icon = AllQuickTiles.firstOrNull { it.key == key }?.icon ?: Icons.Default.Widgets
                                            val (isOn, label) = tileVisualState(key)
                                            Tile(label, icon, isOn, busyKeys[key] == true, Modifier.weight(1f)) {
                                                handleTileClick(key)
                                            }
                                        }
                                        repeat(4 - rowKeys.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }

                        "sliders" -> {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Glass)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                RealSystemSlider(
                                    icon = Icons.Default.MusicNote,
                                    label = "Media",
                                    fraction = state.mediaVol.toFloat() / state.mediaMax,
                                    pctText = "${(state.mediaVol * 100 / state.mediaMax)}%"
                                ) { setStreamVol(AudioManager.STREAM_MUSIC, it, state.mediaMax) }

                                RealSystemSlider(
                                    icon = Icons.Default.NotificationsActive,
                                    label = "Chuông",
                                    fraction = state.ringVol.toFloat() / state.ringMax,
                                    pctText = "${(state.ringVol * 100 / state.ringMax)}%"
                                ) { setStreamVol(AudioManager.STREAM_RING, it, state.ringMax) }

                                RealSystemSlider(
                                    icon = Icons.Default.Notifications,
                                    label = "Thông báo",
                                    fraction = state.notifVol.toFloat() / state.notifMax,
                                    pctText = "${(state.notifVol * 100 / state.notifMax)}%"
                                ) { setStreamVol(AudioManager.STREAM_NOTIFICATION, it, state.notifMax) }

                                RealSystemSlider(
                                    icon = Icons.Default.Alarm,
                                    label = "Báo thức",
                                    fraction = state.alarmVol.toFloat() / state.alarmMax,
                                    pctText = "${(state.alarmVol * 100 / state.alarmMax)}%"
                                ) { setStreamVol(AudioManager.STREAM_ALARM, it, state.alarmMax) }

                                HorizontalDivider(color = Color(0x1FFFFFFF), modifier = Modifier.padding(vertical = 4.dp))

                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Brightness6, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Độ sáng (${state.brightness * 100 / 255}%)", color = Color.White, fontSize = 10.5.sp)
                                    }
                                    Row(
                                        Modifier
                                            .clip(CircleShape)
                                            .background(if (state.autoBrightness) Lilac else Color(0x28FFFFFF))
                                            .clickable {
                                                val nextMode = if (state.autoBrightness) {
                                                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                                                } else {
                                                    Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                                                }
                                                if (Settings.System.canWrite(ctx)) {
                                                    runCatching {
                                                        Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, nextMode)
                                                        refreshState()
                                                    }.onFailure { Toast.makeText(ctx, "Không đổi được chế độ độ sáng", Toast.LENGTH_SHORT).show() }
                                                } else if (shizukuReady) {
                                                    runQuickShell("qs_autobright", "settings put system screen_brightness_mode $nextMode", "Không đổi được độ sáng tự động")
                                                } else {
                                                    ensureWriteSettings()
                                                }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Tự động",
                                            color = if (state.autoBrightness) Color(0xFF2B2358) else Color.White,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Slider(
                                    value = state.brightness / 255f,
                                    onValueChange = { frac ->
                                        val b = (frac * 255f).toInt().coerceIn(5, 255)
                                        if (Settings.System.canWrite(ctx)) {
                                            runCatching {
                                                Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                                                Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, b)
                                                state = state.copy(brightness = b, autoBrightness = false)
                                            }
                                        } else if (shizukuReady) {
                                            state = state.copy(brightness = b, autoBrightness = false)
                                        }
                                    },
                                    onValueChangeFinished = {
                                        if (!Settings.System.canWrite(ctx)) {
                                            if (shizukuReady) {
                                                val b = state.brightness.coerceIn(5, 255)
                                                runQuickShell(
                                                    "qs_bright",
                                                    "settings put system screen_brightness_mode 0 && settings put system screen_brightness $b",
                                                    "Không thể chỉnh độ sáng"
                                                )
                                            } else {
                                                ensureWriteSettings()
                                            }
                                        }
                                    },
                                    modifier = Modifier.height(28.dp),
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color(0xFFE9EEFF),
                                        activeTrackColor = Lilac,
                                        inactiveTrackColor = Color(0x38FFFFFF)
                                    )
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                        }

                        "media" -> {
                            Pill(
                                title = "Đầu ra phương tiện (Âm thanh hệ thống)",
                                sub = "Chạm để mở bảng điều chỉnh âm thanh Android",
                                icon = Icons.Default.PlayCircle,
                                on = false,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val act = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_VOLUME else Settings.ACTION_SOUND_SETTINGS
                                openSystemActivity(Intent(act), "Không mở được bảng âm thanh")
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            } else {
                // ───────── CHẾ ĐỘ CHỈNH SỬA QUICK PANEL (kéo-thả đổi vị trí + ẩn/hiện & xếp khối) ─────────
                QuickPanelEditBody(vm = vm, ctx = ctx)
            }

            if (!anchoredTop) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = { swipeCloseAccum = 0f },
                                onVerticalDrag = { _, dy -> swipeCloseAccum += dy },
                                onDragEnd = {
                                    if (swipeCloseAccum > 40f) {
                                        onClose()
                                        onSystemBarsRehide()
                                    }
                                    swipeCloseAccum = 0f
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.width(42.dp).height(4.dp).clip(CircleShape).background(Color(0x55FFFFFF)))
                }
            }
        }
    }
}

@Composable
private fun QuickPanelEditBody(vm: DexViewModel, ctx: Context) {
    val haptic = LocalHapticFeedback.current
    val activeDefs = remember(vm.quickTiles.toList()) {
        vm.quickTiles.mapNotNull { key -> AllQuickTiles.firstOrNull { it.key == key } }
    }
    val availableDefs = remember(vm.quickTiles.toList()) {
        AllQuickTiles.filter { def -> !vm.quickTiles.contains(def.key) }
    }

    // Hỗ trợ kéo-thả (nhấn giữ rồi kéo) đổi vị trí nút trong QuickPanel
    val cellBounds = remember { mutableStateMapOf<String, Rect>() }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }

    Text(
        "Nút đang bật (giữ & kéo để đổi vị trí, hoặc dùng < > / -)",
        color = Lilac,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium
    )
    Spacer(Modifier.height(6.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Glass)
            .padding(8.dp)
    ) {
        activeDefs.chunked(4).forEach { rowTiles ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                rowTiles.forEach { def ->
                    val idx = vm.quickTiles.indexOf(def.key)
                    val isDragging = draggingKey == def.key
                    Box(
                        Modifier
                            .weight(1f)
                            .zIndex(if (isDragging) 10f else 0f)
                            .onGloballyPositioned { cellBounds[def.key] = it.boundsInWindow() }
                            .graphicsLayer {
                                if (isDragging) {
                                    translationX = dragDelta.x
                                    translationY = dragDelta.y
                                    scaleX = 1.15f
                                    scaleY = 1.15f
                                }
                            }
                            .pointerInput(def.key) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        draggingKey = def.key
                                        dragDelta = Offset.Zero
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragDelta += amount
                                        val curBounds = cellBounds[def.key]
                                        if (curBounds != null) {
                                            val center = curBounds.center + dragDelta
                                            val hit = cellBounds.entries.firstOrNull { (k, rect) ->
                                                k != def.key && rect.contains(center)
                                            }?.key
                                            if (hit != null) {
                                                vm.swapQuickTiles(def.key, hit)
                                                dragDelta = Offset.Zero
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        draggingKey = null
                                        dragDelta = Offset.Zero
                                    },
                                    onDragCancel = {
                                        draggingKey = null
                                        dragDelta = Offset.Zero
                                    }
                                )
                            }
                    ) {
                        EditTileCell(
                            label = def.label,
                            icon = def.icon,
                            isAdd = false,
                            canLeft = idx > 0,
                            canRight = idx in 0 until vm.quickTiles.lastIndex,
                            onAction = {
                                if (vm.quickTiles.size > 1) vm.removeQuickTile(def.key)
                                else Toast.makeText(ctx, "Cần giữ lại ít nhất 1 nút", Toast.LENGTH_SHORT).show()
                            },
                            onMoveLeft = { vm.moveQuickTile(def.key, -1) },
                            onMoveRight = { vm.moveQuickTile(def.key, +1) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                repeat(4 - rowTiles.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }

    if (availableDefs.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        Text("Thêm nút có sẵn (bấm + để thêm)", color = BlueAccent, fontSize = 10.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0x14FFFFFF))
                .padding(8.dp)
        ) {
            availableDefs.chunked(4).forEach { rowTiles ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    rowTiles.forEach { def ->
                        EditTileCell(
                            label = def.label,
                            icon = def.icon,
                            isAdd = true,
                            canLeft = false,
                            canRight = false,
                            onAction = { vm.addQuickTile(def.key) },
                            onMoveLeft = {},
                            onMoveRight = {},
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(4 - rowTiles.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }

    Spacer(Modifier.height(10.dp))
    Text("Thứ tự & Hiển thị các khối trong Quick Panel", color = Color.White.copy(alpha = 0.88f), fontSize = 10.sp, fontWeight = FontWeight.Medium)
    Spacer(Modifier.height(6.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Glass)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        vm.quickSections.forEachIndexed { idx, key ->
            val (label, flagKey) = SectionLabels[key] ?: return@forEachIndexed
            if (idx > 0) HorizontalDivider(color = Color(0x1FFFFFFF))
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.KeyboardArrowUp,
                    contentDescription = "Lên",
                    tint = if (idx > 0) Lilac else Color.White.copy(alpha = 0.2f),
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .then(if (idx > 0) Modifier.clickable { vm.moveQuickSection(key, -1) } else Modifier)
                )
                Icon(
                    Icons.Default.KeyboardArrowDown,
                    contentDescription = "Xuống",
                    tint = if (idx < vm.quickSections.lastIndex) Lilac else Color.White.copy(alpha = 0.2f),
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .then(if (idx < vm.quickSections.lastIndex) Modifier.clickable { vm.moveQuickSection(key, +1) } else Modifier)
                )
                Spacer(Modifier.width(6.dp))
                Text(label, color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f))
                DexToggle(checked = vm.flag(flagKey), onChange = { vm.toggle(flagKey) })
            }
        }
    }
}

@Composable
private fun RealSystemSlider(
    icon: ImageVector,
    label: String,
    fraction: Float,
    pctText: String,
    onFractionChange: (Float) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().height(34.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, fontSize = 10.sp, modifier = Modifier.width(54.dp), maxLines = 1)
        Slider(
            value = fraction.coerceIn(0f, 1f),
            onValueChange = onFractionChange,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFFE9EEFF),
                activeTrackColor = Lilac,
                inactiveTrackColor = Color(0x38FFFFFF)
            )
        )
        Spacer(Modifier.width(4.dp))
        Text(pctText, color = Color.White.copy(alpha = 0.78f), fontSize = 9.5.sp, modifier = Modifier.width(28.dp), textAlign = TextAlign.End)
    }
}

@Composable
private fun EditTileCell(
    label: String,
    icon: ImageVector,
    isAdd: Boolean,
    canLeft: Boolean,
    canRight: Boolean,
    onAction: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (isAdd) Color(0x28FFFFFF) else Color(0x45C2B2F6))
                    .clickable { onAction() },
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(17.dp))
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(if (isAdd) Color(0xFF4ADE80) else Color(0xFFF87171))
                    .clickable { onAction() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isAdd) Icons.Default.Add else Icons.Default.Remove,
                    contentDescription = if (isAdd) "Thêm" else "Gỡ",
                    tint = Color(0xFF10131C),
                    modifier = Modifier.size(11.dp)
                )
            }
        }
        Text(
            label,
            color = Color.White,
            fontSize = 8.5.sp,
            textAlign = TextAlign.Center,
            lineHeight = 10.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.height(21.dp)
        )
        if (!isAdd) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "<",
                    color = if (canLeft) Lilac else Color.White.copy(alpha = 0.2f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .then(if (canLeft) Modifier.clickable { onMoveLeft() } else Modifier)
                        .padding(horizontal = 4.dp)
                )
                Text(
                    ">",
                    color = if (canRight) Lilac else Color.White.copy(alpha = 0.2f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .then(if (canRight) Modifier.clickable { onMoveRight() } else Modifier)
                        .padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun Pill(
    title: String,
    sub: String?,
    icon: ImageVector,
    on: Boolean,
    busy: Boolean = false,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier.height(49.dp).clip(CircleShape).background(Glass).clickable { onClick() }.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Circle(icon, on, busy)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, color = Color(0xB3FFFFFF), fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Tile(
    label: String,
    icon: ImageVector,
    on: Boolean,
    busy: Boolean = false,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Column(modifier.clickable { onClick() }, horizontalAlignment = Alignment.CenterHorizontally) {
        Circle(icon, on, busy)
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            color = Color.White,
            fontSize = 9.sp,
            textAlign = TextAlign.Center,
            lineHeight = 10.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.height(24.dp)
        )
    }
}

@Composable
private fun Circle(icon: ImageVector, on: Boolean, busy: Boolean = false) {
    Box(Modifier.size(33.dp).clip(CircleShape).background(if (on) Lilac else Color(0x33FFFFFF)), contentAlignment = Alignment.Center) {
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = if (on) Color(0xFF2B2358) else Color.White
            )
        } else {
            Icon(icon, null, tint = if (on) Color(0xFF2B2358) else Color.White, modifier = Modifier.size(18.dp))
        }
    }
}
