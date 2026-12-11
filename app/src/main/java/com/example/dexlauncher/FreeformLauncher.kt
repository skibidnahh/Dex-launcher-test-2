package com.example.dexlauncher

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.view.Display
import android.widget.Toast

enum class LaunchMode(val label: String) {
    FREEFORM("Cửa sổ nổi"),
    SPLIT_LEFT("Chia đôi Trái"),
    SPLIT_RIGHT("Chia đôi Phải"),
    FULLSCREEN("Toàn màn hình")
}

data class DisplayItem(
    val displayId: Int,
    val name: String,
    val width: Int,
    val height: Int,
    val isExternal: Boolean
)

/**
 * Khởi chạy ứng dụng theo chuẩn Open Android DeX:
 * dùng ActivityOptions.setLaunchBounds + reflection setLaunchWindowingMode(5) + setLaunchDisplayId.
 */
object FreeformLauncher {
    private const val WINDOWING_MODE_FULLSCREEN = 1
    private const val WINDOWING_MODE_FREEFORM = 5

    fun getDisplays(context: Context): List<DisplayItem> {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return emptyList()
        return runCatching {
            dm.displays.map { display ->
                val mode = display.mode
                val isExternal = display.displayId != Display.DEFAULT_DISPLAY
                val label = if (isExternal) {
                    display.name.ifBlank { "Màn hình ngoài #${display.displayId}" }
                } else {
                    "Màn hình chính"
                }
                DisplayItem(
                    displayId = display.displayId,
                    name = label,
                    width = mode.physicalWidth,
                    height = mode.physicalHeight,
                    isExternal = isExternal
                )
            }
        }.getOrDefault(emptyList())
    }

    fun computeLaunchBounds(
        context: Context,
        mode: LaunchMode,
        targetDisplayId: Int = Display.DEFAULT_DISPLAY,
        cascadeIndex: Int = 0
    ): Rect {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val targetDisplay = dm?.getDisplay(targetDisplayId) ?: dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = context.resources.displayMetrics
        val screenW = targetDisplay?.mode?.physicalWidth?.takeIf { it > 0 } ?: metrics.widthPixels
        val screenH = targetDisplay?.mode?.physicalHeight?.takeIf { it > 0 } ?: metrics.heightPixels
        val taskbarPx = (42f * metrics.density).toInt()
        val usableH = (screenH - taskbarPx).coerceAtLeast(300)

        return when (mode) {
            LaunchMode.SPLIT_LEFT -> Rect(0, 0, screenW / 2, usableH)
            LaunchMode.SPLIT_RIGHT -> Rect(screenW / 2, 0, screenW, usableH)
            LaunchMode.FULLSCREEN -> Rect(0, 0, screenW, screenH)
            LaunchMode.FREEFORM -> {
                val winW = (screenW * 0.64f).toInt().coerceIn(480.coerceAtMost(screenW), screenW)
                val winH = (usableH * 0.74f).toInt().coerceIn(360.coerceAtMost(usableH), usableH)
                val step = (cascadeIndex % 5) * (28 * metrics.density).toInt()
                val left = ((screenW - winW) / 2 + step).coerceIn(0, (screenW - winW).coerceAtLeast(0))
                val top = ((usableH - winH) / 2 + step).coerceIn(0, (usableH - winH).coerceAtLeast(0))
                Rect(left, top, left + winW, top + winH)
            }
        }
    }

    @SuppressLint("PrivateApi")
    fun launchApp(
        context: Context,
        packageName: String,
        mode: LaunchMode = LaunchMode.FREEFORM,
        targetDisplayId: Int = Display.DEFAULT_DISPLAY,
        cascadeIndex: Int = 0
    ) {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent == null) {
            Toast.makeText(context, "Không thể mở ứng dụng này", Toast.LENGTH_SHORT).show()
            return
        }

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (mode != LaunchMode.FULLSCREEN) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        }

        val bounds = computeLaunchBounds(context, mode, targetDisplayId, cascadeIndex)
        val options = ActivityOptions.makeBasic()
        var windowModeReflectionFailed = false

        try {
            if (mode != LaunchMode.FULLSCREEN) {
                options.setLaunchBounds(bounds)
            }
            val windowMode = if (mode == LaunchMode.FULLSCREEN) {
                WINDOWING_MODE_FULLSCREEN
            } else {
                WINDOWING_MODE_FREEFORM
            }
            val setModeMethod = ActivityOptions::class.java.getMethod(
                "setLaunchWindowingMode",
                Int::class.javaPrimitiveType
            )
            setModeMethod.invoke(options, windowMode)
        } catch (_: Exception) {
            if (mode != LaunchMode.FULLSCREEN) {
                windowModeReflectionFailed = true
            }
        }

        runCatching {
            if (targetDisplayId != Display.DEFAULT_DISPLAY) {
                options.launchDisplayId = targetDisplayId
            }
        }

        val started = runCatching {
            context.startActivity(launchIntent, options.toBundle())
            true
        }.getOrElse {
            runCatching {
                val fallback = context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (fallback != null) {
                    context.startActivity(fallback)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
        }

        if (!started) {
            Toast.makeText(context, "Không khởi chạy được ứng dụng", Toast.LENGTH_SHORT).show()
        } else if (windowModeReflectionFailed) {
            Toast.makeText(
                context,
                "Không ép được Cửa sổ nổi — hãy bật \"Cửa sổ dạng tự do\" trong Tùy chọn nhà phát triển",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun readBatteryPct(context: Context): Int {
        return try {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            if (level >= 0 && scale > 0) (level * 100) / scale else 100
        } catch (_: Exception) {
            100
        }
    }

    fun isWifiConnected(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork
            val caps = cm?.getNetworkCapabilities(network)
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } catch (_: Exception) {
            false
        }
    }

    fun isAudioMuted(context: Context): Boolean {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val ringerMuted = am?.ringerMode != AudioManager.RINGER_MODE_NORMAL
            val mediaMuted = (am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 1) == 0
            mediaMuted || ringerMuted
        } catch (_: Exception) {
            false
        }
    }

    fun readRecentPackages(context: Context, maxCount: Int = 5): List<String> {
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return emptyList()
            val end = System.currentTimeMillis()
            val begin = end - 1000L * 60L * 60L * 6L
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, begin, end)
            stats.orEmpty()
                .filter { it.lastTimeUsed > 0 && it.packageName != context.packageName }
                .sortedByDescending { it.lastTimeUsed }
                .map { it.packageName }
                .distinct()
                .take(maxCount)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun isShizukuInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        } catch (_: Exception) {
            false
        }
    }
}
