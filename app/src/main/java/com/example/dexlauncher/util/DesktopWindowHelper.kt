package com.example.dexlauncher.util

import android.app.ActivityOptions
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.view.Display
import android.widget.Toast
import com.example.dexlauncher.DeXApplication
import com.example.dexlauncher.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.Inet4Address

enum class DesktopLaunchMode(val label: String) {
    FREEFORM("Cửa sổ nổi"),
    SPLIT_LEFT("Chia đôi Trái"),
    SPLIT_RIGHT("Chia đôi Phải"),
    FULLSCREEN("Toàn màn hình")
}

data class DisplayDeviceInfo(
    val displayId: Int,
    val name: String,
    val width: Int,
    val height: Int,
    val isExternal: Boolean
)

data class SystemTelemetry(
    val batteryPct: Int,
    val isCharging: Boolean,
    val isWifiConnected: Boolean,
    val isBluetoothOn: Boolean,
    val volumePct: Float,
    val isMuted: Boolean,
    val externalDisplayCount: Int
)

data class WifiDetailInfo(
    val isWifiEnabled: Boolean,
    val isConnected: Boolean,
    val ssid: String,
    val ipAddress: String,
    val linkSpeedMbps: Int,
    val frequencyMhz: Int,
    val signalLevel: Int
)

object DesktopWindowHelper {

    private const val WINDOWING_MODE_FULLSCREEN = 1
    private const val WINDOWING_MODE_FREEFORM = 5

    fun getDisplays(context: Context): List<DisplayDeviceInfo> {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return emptyList()
        return dm.displays.map { display ->
            val mode = display.mode
            val isExternal = display.displayId != Display.DEFAULT_DISPLAY
            val label = if (isExternal) {
                display.name.ifBlank { "Màn hình ngoài #${display.displayId}" }
            } else {
                "Màn hình chính"
            }
            DisplayDeviceInfo(
                displayId = display.displayId,
                name = label,
                width = mode.physicalWidth,
                height = mode.physicalHeight,
                isExternal = isExternal
            )
        }
    }

    fun computeLaunchBounds(
        context: Context,
        mode: DesktopLaunchMode,
        targetDisplayId: Int = Display.DEFAULT_DISPLAY,
        cascadeIndex: Int = 0
    ): Rect {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val targetDisplay = dm?.getDisplay(targetDisplayId) ?: dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = context.resources.displayMetrics
        val screenW = targetDisplay?.mode?.physicalWidth?.takeIf { it > 0 } ?: metrics.widthPixels
        val screenH = targetDisplay?.mode?.physicalHeight?.takeIf { it > 0 } ?: metrics.heightPixels
        val taskbarPx = (56f * metrics.density).toInt()
        val usableH = (screenH - taskbarPx).coerceAtLeast(300)

        return when (mode) {
            DesktopLaunchMode.SPLIT_LEFT -> Rect(0, 0, screenW / 2, usableH)
            DesktopLaunchMode.SPLIT_RIGHT -> Rect(screenW / 2, 0, screenW, usableH)
            DesktopLaunchMode.FULLSCREEN -> Rect(0, 0, screenW, screenH)
            DesktopLaunchMode.FREEFORM -> {
                val winW = (screenW * 0.62f).toInt().coerceIn(480.coerceAtMost(screenW), screenW)
                val winH = (usableH * 0.72f).toInt().coerceIn(360.coerceAtMost(usableH), usableH)
                val step = (cascadeIndex % 5) * (28 * metrics.density).toInt()
                val left = ((screenW - winW) / 2 + step).coerceIn(0, (screenW - winW).coerceAtLeast(0))
                val top = ((usableH - winH) / 2 + step).coerceIn(0, (usableH - winH).coerceAtLeast(0))
                Rect(left, top, left + winW, top + winH)
            }
        }
    }

    /**
     * Khởi chạy ứng dụng theo phong cách Open Android DeX (không cần root):
     * - Dùng ActivityOptions với setLaunchBounds + reflection setLaunchWindowingMode(5) + setLaunchDisplayId
     * - Hỗ trợ bổ sung qua Shizuku nếu người dùng đã kết nối
     */
    fun launchApp(
        context: Context,
        packageName: String,
        mode: DesktopLaunchMode = DesktopLaunchMode.FREEFORM,
        targetDisplayId: Int = Display.DEFAULT_DISPLAY,
        shizukuManager: ShizukuManager? = null,
        cascadeIndex: Int = 0
    ): Boolean {
        return try {
            val pm = context.packageManager
            val intent = pm.getLaunchIntentForPackage(packageName) ?: return false

            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (mode != DesktopLaunchMode.FULLSCREEN) {
                intent.addFlags(Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                if (mode == DesktopLaunchMode.SPLIT_LEFT || mode == DesktopLaunchMode.SPLIT_RIGHT) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
                }
            }

            val options = ActivityOptions.makeBasic()
            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val validDisplayId = if (dm?.getDisplay(targetDisplayId) != null) targetDisplayId else Display.DEFAULT_DISPLAY

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && validDisplayId != Display.DEFAULT_DISPLAY) {
                options.launchDisplayId = validDisplayId
            }

            val bounds = computeLaunchBounds(context, mode, validDisplayId, cascadeIndex)
            if (mode != DesktopLaunchMode.FULLSCREEN) {
                options.setLaunchBounds(bounds)
                applyWindowingModeReflection(options, WINDOWING_MODE_FREEFORM)
            } else {
                applyWindowingModeReflection(options, WINDOWING_MODE_FULLSCREEN)
            }

            // Nếu đã kết nối Shizuku và đang ở chế độ Freeform trên màn hình chính, có thể ưu tiên khởi chạy qua shell windowingMode 5 nếu muốn,
            // tuy nhiên ActivityOptions + setLaunchBounds bảo toàn tọa độ cửa sổ tốt hơn; ta vẫn fallback qua Shizuku nếu startActivity thất bại.
            try {
                context.startActivity(intent, options.toBundle())
            } catch (_: Exception) {
                if (shizukuManager?.isConnected() == true && mode != DesktopLaunchMode.FULLSCREEN) {
                    shizukuManager.launchFreeformWindow(packageName, bounds)
                } else {
                    context.startActivity(intent)
                }
            }

            DeXApplication.instance.appRepository.markAppStarted(packageName)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun applyWindowingModeReflection(options: ActivityOptions, windowingMode: Int) {
        try {
            val method = ActivityOptions::class.java.getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType)
            method.invoke(options, windowingMode)
        } catch (_: Exception) {
            // Một số bản ROM khóa hidden API reflection; setLaunchBounds vẫn hoạt động bình thường
        }
    }

    fun readSystemTelemetry(context: Context): SystemTelemetry {
        var batteryPct = -1
        var isCharging = false
        try {
            val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (level >= 0 && scale > 0) {
                batteryPct = (level * 100) / scale
            }
            val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        } catch (_: Exception) {}

        var isWifiConnected = false
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork
            val caps = if (network != null) cm.getNetworkCapabilities(network) else null
            isWifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } catch (_: Exception) {}

        var isBluetoothOn = false
        try {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            isBluetoothOn = bm?.adapter?.isEnabled == true
        } catch (_: Exception) {}

        var volumePct = 0.5f
        var isMuted = false
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (am != null) {
                val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                val curVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                volumePct = curVol.toFloat() / maxVol.toFloat()
                isMuted = curVol == 0 || am.isStreamMute(AudioManager.STREAM_MUSIC)
            }
        } catch (_: Exception) {}

        val externalCount = try {
            getDisplays(context).count { it.isExternal }
        } catch (_: Exception) {
            0
        }

        return SystemTelemetry(
            batteryPct = batteryPct,
            isCharging = isCharging,
            isWifiConnected = isWifiConnected,
            isBluetoothOn = isBluetoothOn,
            volumePct = volumePct,
            isMuted = isMuted,
            externalDisplayCount = externalCount
        )
    }

    fun setMediaVolume(context: Context, fraction: Float) {
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val targetVol = (fraction.coerceIn(0f, 1f) * maxVol).toInt().coerceIn(0, maxVol)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
        } catch (_: Exception) {}
    }

    fun toggleMute(context: Context): Boolean {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
            val curVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val isCurrentlyMuted = curVol == 0 || am.isStreamMute(AudioManager.STREAM_MUSIC)
            if (isCurrentlyMuted) {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
                if (am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
                    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, (maxVol * 0.4f).toInt().coerceAtLeast(1), 0)
                }
                false
            } else {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private tailrec fun findActivity(context: Context): android.app.Activity? = when (context) {
        is android.app.Activity -> context
        is android.content.ContextWrapper -> findActivity(context.baseContext)
        else -> null
    }

    fun readBrightness(context: Context): Float {
        val windowBrightness = findActivity(context)?.window?.attributes?.screenBrightness ?: -1f
        if (windowBrightness in 0f..1f) return windowBrightness
        return try {
            val sysVal = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
            (sysVal / 255f).coerceIn(0.05f, 1f)
        } catch (_: Exception) {
            0.6f
        }
    }

    fun setBrightness(context: Context, fraction: Float) {
        val clamped = fraction.coerceIn(0.05f, 1f)
        try {
            findActivity(context)?.window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = clamped
                win.attributes = lp
            }
        } catch (_: Exception) {}
        try {
            if (Settings.System.canWrite(context)) {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                    (clamped * 255f).toInt().coerceIn(10, 255)
                )
            }
        } catch (_: Exception) {}
    }

    fun isAutoRotateEnabled(context: Context): Boolean {
        return try {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        } catch (_: Exception) {
            false
        }
    }

    fun toggleAutoRotate(context: Context): Boolean {
        val current = isAutoRotateEnabled(context)
        return try {
            if (Settings.System.canWrite(context)) {
                val next = !current
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.ACCELEROMETER_ROTATION,
                    if (next) 1 else 0
                )
                next
            } else {
                openDisplaySettings(context)
                current
            }
        } catch (_: Exception) {
            openDisplaySettings(context)
            current
        }
    }

    fun readWifiDetails(context: Context): WifiDetailInfo {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val isWifiEnabled = try { wm?.isWifiEnabled == true } catch (_: Exception) { false }
        val activeNetwork = try { cm?.activeNetwork } catch (_: Exception) { null }
        val caps = try { if (activeNetwork != null) cm?.getNetworkCapabilities(activeNetwork) else null } catch (_: Exception) { null }
        val isConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        var ssid = ""
        var linkSpeed = 0
        var frequency = 0
        var signalLevel = 0
        var ipAddress = ""

        try {
            @Suppress("DEPRECATION")
            val info = wm?.connectionInfo
            if (info != null) {
                val rawSsid = info.ssid?.trim()?.removePrefix("\"")?.removeSuffix("\"") ?: ""
                if (rawSsid.isNotBlank() && !rawSsid.equals("<unknown ssid>", ignoreCase = true)) {
                    ssid = rawSsid
                }
                linkSpeed = info.linkSpeed.coerceAtLeast(0)
                frequency = info.frequency.coerceAtLeast(0)
                signalLevel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    wm.calculateSignalLevel(info.rssi).coerceIn(0, 4)
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.calculateSignalLevel(info.rssi, 5).coerceIn(0, 4)
                }
                val ipInt = info.ipAddress
                if (ipInt != 0) {
                    ipAddress = String.format(
                        java.util.Locale.US,
                        "%d.%d.%d.%d",
                        ipInt and 0xff,
                        ipInt shr 8 and 0xff,
                        ipInt shr 16 and 0xff,
                        ipInt shr 24 and 0xff
                    )
                }
            }
        } catch (_: Exception) {}

        if (ipAddress.isBlank() && activeNetwork != null) {
            try {
                val linkProps = cm?.getLinkProperties(activeNetwork)
                val v4 = linkProps?.linkAddresses?.firstOrNull { it.address is Inet4Address }?.address?.hostAddress
                if (!v4.isNullOrBlank()) ipAddress = v4
            } catch (_: Exception) {}
        }

        return WifiDetailInfo(
            isWifiEnabled = isWifiEnabled,
            isConnected = isConnected,
            ssid = ssid,
            ipAddress = ipAddress,
            linkSpeedMbps = linkSpeed,
            frequencyMhz = frequency,
            signalLevel = signalLevel
        )
    }

    suspend fun toggleWifiInLauncher(
        context: Context,
        shizukuManager: ShizukuManager?,
        enable: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        if (shizukuManager?.isConnected() == true) {
            try {
                val cmd = if (enable) "svc wifi enable" else "svc wifi disable"
                shizukuManager.executeShell(cmd)
                delay(350L)
                return@withContext true
            } catch (_: Exception) {}
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            try {
                val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                @Suppress("DEPRECATION")
                return@withContext wm?.setWifiEnabled(enable) == true
            } catch (_: Exception) {}
        }
        false
    }

    fun openInternetPanel(context: Context) {
        try {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            } else {
                Intent(Settings.ACTION_WIFI_SETTINGS)
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {}
        }
    }

    fun openBluetoothSettings(context: Context) {
        try {
            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {}
    }

    fun openDisplaySettings(context: Context) {
        try {
            context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {}
    }

    fun openAppInfo(context: Context, packageName: String) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    suspend fun enableSystemFreeformViaShizuku(shizukuManager: ShizukuManager): Boolean =
        withContext(Dispatchers.IO) {
            if (!shizukuManager.isConnected()) return@withContext false
            try {
                shizukuManager.executeShell("settings put global enable_freeform_support 1")
                shizukuManager.executeShell("settings put global force_resizable_activities 1")
                shizukuManager.executeShell("settings put global enable_non_resizable_multi_window 1")
                true
            } catch (_: Exception) {
                false
            }
        }

    suspend fun triggerScreenshotViaShizuku(context: Context, shizukuManager: ShizukuManager?): Boolean =
        withContext(Dispatchers.IO) {
            if (shizukuManager?.isConnected() == true) {
                try {
                    shizukuManager.executeShell("input keyevent 120")
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Đã chụp ảnh màn hình", Toast.LENGTH_SHORT).show()
                    }
                    return@withContext true
                } catch (_: Exception) {}
            }
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Cần kết nối Shizuku để chụp màn hình nhanh", Toast.LENGTH_SHORT).show()
            }
            false
        }
}
