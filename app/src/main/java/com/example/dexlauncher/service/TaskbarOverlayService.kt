package com.example.dexlauncher.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.dexlauncher.DeXApplication
import com.example.dexlauncher.MainActivity
import com.example.dexlauncher.data.repository.AppRepository
import com.example.dexlauncher.data.repository.LauncherSettings
import com.example.dexlauncher.data.repository.SettingsRepository
import com.example.dexlauncher.shizuku.ShizukuManager
import com.example.dexlauncher.ui.taskbar.TaskbarView
import com.example.dexlauncher.ui.theme.DeXLauncherTheme
import com.example.dexlauncher.util.DesktopLaunchMode
import com.example.dexlauncher.util.DesktopWindowHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class TaskbarOverlayService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private var windowManager: WindowManager? = null
    private var overlayView: ComposeView? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private lateinit var appRepository: AppRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var shizukuManager: ShizukuManager
    private var launchCascadeCount = 0

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(Bundle())
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        appRepository = DeXApplication.instance.appRepository
        settingsRepository = DeXApplication.instance.settingsRepository
        shizukuManager = DeXApplication.instance.shizukuManager

        serviceScope.launch {
            appRepository.refreshApps()
        }

        startForegroundNotification()

        if (Settings.canDrawOverlays(this)) {
            showTaskbarOverlay()
        }

        // Chỉ hiển thị lớp phủ Taskbar khi launcher đang ở nền (app khác/toàn màn hình đang mở)
        // để tránh đè trùng lên Taskbar của MainActivity hoặc che màn hình chờ
        serviceScope.launch {
            combine(
                DeXApplication.instance.isLauncherForeground,
                StandbyStateManager.isStandbyActive,
                settingsRepository.settingsFlow
            ) { isLauncherFg, isStandby, settings ->
                !isLauncherFg && !isStandby && !settings.taskbarAutoHide && Settings.canDrawOverlays(this@TaskbarOverlayService)
            }.collect { shouldShow ->
                if (shouldShow && overlayView == null && Settings.canDrawOverlays(this@TaskbarOverlayService)) {
                    showTaskbarOverlay()
                }
                overlayView?.visibility = if (shouldShow) View.VISIBLE else View.GONE
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Settings.canDrawOverlays(this) && overlayView == null) {
            showTaskbarOverlay()
        }
        return START_STICKY
    }

    private fun startForegroundNotification() {
        val launchIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification: Notification = NotificationCompat.Builder(this, DeXApplication.TASKBAR_CHANNEL_ID)
            .setContentTitle("Thanh tác vụ Samsung DeX")
            .setContentText("Đang giữ thanh tác vụ nổi trên ứng dụng")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(1002, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(1002, notification)
            }
        } else {
            startForeground(1002, notification)
        }
    }

    private fun sendActionToMain(extraKey: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
            putExtra(extraKey, true)
        }
        startActivity(intent)
    }

    private fun launchFromOverlay(packageName: String, mode: DesktopLaunchMode, targetDisplayId: Int) {
        launchCascadeCount += 1
        DesktopWindowHelper.launchApp(
            context = this,
            packageName = packageName,
            mode = mode,
            targetDisplayId = targetDisplayId,
            shizukuManager = shizukuManager,
            cascadeIndex = launchCascadeCount
        )
    }

    private fun performOverlayBack() {
        if (shizukuManager.isConnected()) {
            serviceScope.launch(Dispatchers.IO) {
                shizukuManager.executeShell("input keyevent 4")
            }
        } else {
            sendActionToMain("GO_HOME")
        }
    }

    private fun showTaskbarOverlay() {
        if (overlayView != null) return
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.FILL_HORIZONTAL
            height = (56 * resources.displayMetrics.density).toInt()
        }

        val initialVisible = !DeXApplication.instance.isLauncherForeground.value &&
            !StandbyStateManager.isInStandby

        overlayView = ComposeView(this).apply {
            visibility = if (initialVisible) View.VISIBLE else View.GONE
            setViewTreeLifecycleOwner(this@TaskbarOverlayService)
            setViewTreeViewModelStoreOwner(this@TaskbarOverlayService)
            setViewTreeSavedStateRegistryOwner(this@TaskbarOverlayService)

            setContent {
                val settings by settingsRepository.settingsFlow.collectAsState(
                    initial = defaultLauncherSettings()
                )
                DeXLauncherTheme {
                    TaskbarView(
                        appRepository = appRepository,
                        onToggleAppDrawer = { sendActionToMain("OPEN_DRAWER") },
                        onToggleQuickPanel = { sendActionToMain("OPEN_QUICK_PANEL") },
                        onOpenSettings = { sendActionToMain("OPEN_SETTINGS") },
                        onToggleStandby = { sendActionToMain("OPEN_STANDBY") },
                        onLaunchApp = { pkg ->
                            val mode = if (settings.launchInFreeform) {
                                DesktopLaunchMode.FREEFORM
                            } else {
                                DesktopLaunchMode.FULLSCREEN
                            }
                            launchFromOverlay(pkg, mode, settings.targetDisplayId)
                        },
                        onGoHome = { sendActionToMain("GO_HOME") },
                        onBack = { performOverlayBack() },
                        onRecents = { sendActionToMain("OPEN_RECENTS") },
                        isFreeformLaunchMode = settings.launchInFreeform,
                        onLaunchAppWithMode = { pkg, mode ->
                            launchFromOverlay(pkg, mode, settings.targetDisplayId)
                        },
                        shizukuManager = shizukuManager
                    )
                }
            }
        }

        try {
            windowManager?.addView(overlayView, layoutParams)
        } catch (e: Exception) {
            overlayView = null
            e.printStackTrace()
        }
    }

    private fun defaultLauncherSettings() = LauncherSettings(
        desktopWallpaperUri = "",
        desktopWallpaperType = "preset",
        standbyWallpaperUri = "",
        standbyWallpaperType = "preset",
        wallpaperDim = 0.2f,
        wallpaperBlur = 0f,
        clockFont = "Default",
        clockFontPath = "",
        clockColor = android.graphics.Color.WHITE,
        clockScale = 1.0f,
        clockOffsetX = 0.5f,
        clockOffsetY = 0.4f,
        clockOpacity = 1.0f,
        clockBlur = 0f,
        clockWeight = 400,
        clockLetterSpacing = 0f,
        clockShadow = true,
        clockIs24H = true,
        clockShowDate = true,
        clockShowSwipeUp = true,
        clockAlignment = "center",
        iconSize = 64,
        iconLabelSize = 12,
        iconCornerRadius = 16,
        showLabels = true,
        showShadow = true,
        desktopLayoutMode = "grid",
        fullscreenEnabled = true,
        taskbarAutoHide = false,
        animationSpeed = 1.0f,
        hiddenApps = emptySet(),
        launchInFreeform = true,
        targetDisplayId = 0
    )

    override fun onDestroy() {
        super.onDestroy()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        serviceScope.cancel()
        overlayView?.let {
            try {
                windowManager?.removeView(it)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        overlayView = null
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
