package com.example.dexlauncher

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.example.dexlauncher.data.repository.AppRepository
import com.example.dexlauncher.data.repository.SettingsRepository
import com.example.dexlauncher.service.ScreenStateService
import com.example.dexlauncher.service.TaskbarOverlayService
import com.example.dexlauncher.shizuku.ShizukuManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class DeXApplication : Application() {

    val appRepository by lazy { AppRepository(this) }
    val settingsRepository by lazy { SettingsRepository(this) }
    val shizukuManager by lazy { ShizukuManager(this) }

    private val _isLauncherForeground = MutableStateFlow(false)
    val isLauncherForeground: StateFlow<Boolean> = _isLauncherForeground.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannel()
        startScreenStateService()
    }

    fun setLauncherForeground(foreground: Boolean) {
        _isLauncherForeground.value = foreground
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val screenChannel = NotificationChannel(
                CHANNEL_ID,
                "DeX Launcher Screen Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps Standby screen and taskbar overlay responsive"
            }
            val taskbarChannel = NotificationChannel(
                TASKBAR_CHANNEL_ID,
                "DeX Taskbar Overlay",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Giữ thanh tác vụ nổi luôn hiển thị trên các ứng dụng toàn màn hình"
                setShowBadge(false)
            }
            manager.createNotificationChannel(screenChannel)
            manager.createNotificationChannel(taskbarChannel)
        }
    }

    private fun startScreenStateService() {
        try {
            val intent = Intent(this, ScreenStateService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        } catch (_: Exception) {}
    }

    fun syncTaskbarOverlayService() {
        try {
            val intent = Intent(this, TaskbarOverlayService::class.java)
            if (Settings.canDrawOverlays(this)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(intent)
                } else {
                    startService(intent)
                }
            } else {
                stopService(intent)
            }
        } catch (_: Exception) {}
    }

    companion object {
        const val CHANNEL_ID = "dex_launcher_channel"
        const val TASKBAR_CHANNEL_ID = "channel_taskbar"
        lateinit var instance: DeXApplication
            private set
    }
}
