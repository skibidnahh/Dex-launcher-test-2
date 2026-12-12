package com.example.dexlauncher

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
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
import com.example.dexlauncher.ui.TaskbarOverlayHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Tầng 2 Overlay (KHÔNG cần Trợ năng):
 * Foreground Service (foregroundServiceType="specialUse") vẽ ComposeView qua TYPE_APPLICATION_OVERLAY.
 * Tự động nhường nếu DexAccessibilityService (Tầng 1) đang kết nối để tránh vẽ chồng 2 thanh Taskbar.
 * Theo dõi app đang mở qua UsageStatsManager.queryEvents mỗi ~500ms khi màn hình bật.
 */
class OverlayTaskbarService : Service() {

    private class ServiceComposeOwner(private val service: OverlayTaskbarService) :
        LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
        private val registry = LifecycleRegistry(this)
        private val savedState = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry
        override val viewModelStore: ViewModelStore get() = (service.application as DexApp).viewModelStore

        fun start() {
            savedState.performRestore(null)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun destroy() {
            runCatching {
                registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            }
        }
    }

    private lateinit var vm: DexViewModel
    private lateinit var windowManager: WindowManager
    private var composeOwner: ServiceComposeOwner? = null
    private var rootContainer: FrameLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var pollJob: Job? = null

    private var foregroundPkg by mutableStateOf("")
    private var overlayDrawer by mutableStateOf(false)
    private var overlayQp by mutableStateOf(false)
    private var lastTouchMs by mutableLongStateOf(System.currentTimeMillis())
    private var cascadeCount by mutableIntStateOf(0)

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        vm = DexApp.vm(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        startAsForeground()

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Cần quyền Hiển thị trên ứng dụng khác (Overlay)", Toast.LENGTH_SHORT).show()
            stopSelf()
            return
        }

        composeOwner = ServiceComposeOwner(this).apply { start() }
        attachOverlay()
        startForegroundPolling()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this) || !vm.dexOn || !vm.flag("overlay_taskbar_enabled")) {
            stopSelf()
            return START_NOT_STICKY
        }
        syncOverlayLayout()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startAsForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.overlay_channel_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        nm.createNotificationChannel(channel)

        val tapIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Taskbar DeX đang bật")
            .setContentText("Hiển thị thanh tác vụ nổi trên ứng dụng toàn màn hình")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pi)
            .build()

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIF_ID, notification, fgsType)
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt().coerceAtLeast(1)

    private fun attachOverlay() {
        val owner = composeOwner ?: return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            dpToPx(42),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.START
        }
        layoutParams = params

        val container = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    if (overlayDrawer || overlayQp) {
                        overlayDrawer = false
                        overlayQp = false
                        return true
                    }
                }
                return super.dispatchKeyEvent(event)
            }
        }

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setContent {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    OverlayContent()
                }
            }
        }
        container.addView(composeView)
        rootContainer = container

        runCatching { windowManager.addView(container, params) }.onFailure {
            Toast.makeText(this, "Không thể tạo Taskbar nổi: ${it.message}", Toast.LENGTH_SHORT).show()
            stopSelf()
        }
        syncOverlayLayout()
    }

    private fun startForegroundPolling() {
        pollJob?.cancel()
        pollJob = serviceScope.launch {
            while (isActive) {
                if (vm.isScreenActive &&
                    vm.dexOn &&
                    vm.flag("overlay_taskbar_enabled") &&
                    vm.screen == Screen.DESKTOP &&
                    DexAccessibilityService.instance == null
                ) {
                    val detected = withContext(Dispatchers.IO) { queryForegroundPackage() }
                    if (!detected.isNullOrBlank() && detected != foregroundPkg) {
                        foregroundPkg = detected
                        vm.foregroundPkg = detected
                        lastTouchMs = System.currentTimeMillis()
                    }
                    syncOverlayLayout()
                } else {
                    syncOverlayLayout()
                }
                delay(500L)
            }
        }
    }

    private fun queryForegroundPackage(): String? {
        return runCatching {
            val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
            val now = System.currentTimeMillis()
            val events = usm.queryEvents(now - 8_000L, now)
            val event = UsageEvents.Event()
            var latestPkg: String? = null
            var latestTs = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val isFg = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                        event.eventType == UsageEvents.Event.ACTIVITY_RESUMED)
                if (isFg && event.timeStamp >= latestTs) {
                    val pkg = event.packageName
                    if (!pkg.isNullOrBlank() && pkg != "com.android.systemui" && pkg != "android") {
                        latestTs = event.timeStamp
                        latestPkg = pkg
                    }
                }
            }
            latestPkg
        }.getOrNull()
    }

    private fun shouldDisplayOverlay(): Boolean {
        if (!::vm.isInitialized) return false
        // Tầng 1 Accessibility đang hoạt động -> Tầng 2 tự nhường để không vẽ trùng
        if (DexAccessibilityService.instance != null) return false
        val pkg = foregroundPkg
        return vm.dexOn &&
            vm.flag("overlay_taskbar_enabled") &&
            vm.screen == Screen.DESKTOP &&
            vm.isScreenActive &&
            !vm.isLauncherForeground &&
            pkg.isNotBlank() &&
            pkg != packageName &&
            !vm.isAppExcludedFromOverlay(pkg)
    }

    private fun effectiveCollapsed(): Boolean {
        val pkg = foregroundPkg
        if (pkg.isBlank()) return false
        return vm.isOverlayCollapsedFor(pkg)
    }

    @Composable
    private fun OverlayContent() {
        val shouldShow = shouldDisplayOverlay()
        val collapsed = effectiveCollapsed()
        val isExpanded = overlayDrawer || overlayQp
        val accConnected = DexAccessibilityService.isConnected
        val autoSec = vm.int("overlay_autohide_sec").coerceAtLeast(0)
        val effectiveAutoSec = when {
            autoSec > 0 -> autoSec
            vm.flag("autohide") -> 4
            else -> 0
        }

        LaunchedEffect(shouldShow, isExpanded, collapsed, accConnected, vm.overlayEventSignal) {
            if (!shouldShow && (overlayDrawer || overlayQp)) {
                overlayDrawer = false
                overlayQp = false
            }
            syncOverlayLayout()
        }

        LaunchedEffect(shouldShow, collapsed, isExpanded, effectiveAutoSec, foregroundPkg) {
            if (!shouldShow || collapsed || isExpanded || effectiveAutoSec <= 0) return@LaunchedEffect
            val pkgAtStart = foregroundPkg
            while (shouldDisplayOverlay() && !effectiveCollapsed() && !overlayDrawer && !overlayQp && foregroundPkg == pkgAtStart) {
                delay(500L)
                if (System.currentTimeMillis() - lastTouchMs >= effectiveAutoSec * 1000L) {
                    vm.setOverlayCollapsedFor(pkgAtStart, true)
                    break
                }
            }
        }

        if (!shouldShow) return

        TaskbarOverlayHost(
            vm = vm,
            drawerOpen = overlayDrawer,
            qpOpen = overlayQp,
            collapsed = collapsed,
            onSetDrawer = {
                overlayDrawer = it
                syncOverlayLayout()
            },
            onSetQp = {
                overlayQp = it
                syncOverlayLayout()
            },
            onSetCollapsed = { next ->
                val pkg = foregroundPkg
                if (pkg.isNotBlank()) vm.setOverlayCollapsedFor(pkg, next)
                if (!next) lastTouchMs = System.currentTimeMillis()
                syncOverlayLayout()
            },
            onUserTouch = { lastTouchMs = System.currentTimeMillis() },
            onLaunchApp = { pkg, mode -> launchFromOverlay(pkg, mode) },
            onOpenSettings = { openLauncherSettingsFromOverlay() },
            onRecents = {
                overlayDrawer = false
                overlayQp = false
                DexAccessibilityService.performRecents(this@OverlayTaskbarService)
            },
            onHome = {
                overlayDrawer = false
                overlayQp = false
                DexAccessibilityService.performHome(this@OverlayTaskbarService)
            },
            onBack = {
                DexAccessibilityService.performBack(this@OverlayTaskbarService)
            }
        )
    }

    private fun launchFromOverlay(pkg: String, explicitMode: LaunchMode?) {
        overlayDrawer = false
        overlayQp = false
        if (pkg == InstalledApps.SETTINGS_ID) {
            openLauncherSettingsFromOverlay()
            return
        }
        val mode = explicitMode ?: if (vm.flag("launch_freeform")) LaunchMode.FREEFORM else LaunchMode.FULLSCREEN
        cascadeCount += 1
        FreeformLauncher.launchApp(
            context = this,
            packageName = pkg,
            mode = mode,
            targetDisplayId = vm.int("target_display"),
            cascadeIndex = cascadeCount
        )
    }

    private fun openLauncherSettingsFromOverlay() {
        runCatching {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(MainActivity.EXTRA_OPEN_SETTINGS, true)
            }
            startActivity(intent)
        }
    }

    private fun syncOverlayLayout() {
        val container = rootContainer ?: return
        val params = layoutParams ?: return
        val shouldShow = shouldDisplayOverlay()

        if (!shouldShow) {
            container.visibility = View.GONE
            params.width = 0
            params.height = 0
            params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        } else {
            container.visibility = View.VISIBLE
            val isExpanded = overlayDrawer || overlayQp
            val collapsed = effectiveCollapsed() && !isExpanded
            if (isExpanded) {
                params.width = WindowManager.LayoutParams.MATCH_PARENT
                params.height = WindowManager.LayoutParams.MATCH_PARENT
                params.gravity = Gravity.BOTTOM or Gravity.START
                params.flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            } else if (collapsed) {
                params.width = dpToPx(140)
                params.height = dpToPx(18)
                params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            } else {
                params.width = WindowManager.LayoutParams.MATCH_PARENT
                params.height = dpToPx(42)
                params.gravity = Gravity.BOTTOM or Gravity.START
                params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            }
        }
        runCatching { windowManager.updateViewLayout(container, params) }
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        pollJob?.cancel()
        serviceScope.cancel()
        runCatching { rootContainer?.let { windowManager.removeViewImmediate(it) } }
        rootContainer = null
        composeOwner?.destroy()
        composeOwner = null
    }

    companion object {
        private const val CHANNEL_ID = "dex_overlay_taskbar"
        private const val NOTIF_ID = 2042

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, OverlayTaskbarService::class.java)
            runCatching {
                context.startForegroundService(intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, OverlayTaskbarService::class.java))
            }
        }

        fun syncServiceState(context: Context, vm: DexViewModel) {
            if (vm.dexOn && vm.flag("overlay_taskbar_enabled")) {
                if (Settings.canDrawOverlays(context)) {
                    start(context)
                }
            } else {
                stop(context)
            }
        }
    }
}
