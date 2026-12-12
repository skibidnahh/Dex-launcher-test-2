package com.example.dexlauncher

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.ComposeView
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
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

enum class AccessibilityStatus {
    CONNECTED,
    ENABLED_NOT_CONNECTED,
    DISABLED
}

/**
 * Tầng 1 Overlay: AccessibilityService dựng thanh Taskbar nổi (TYPE_ACCESSIBILITY_OVERLAY) hiển thị trên mọi app khác.
 * - Gán instance trong onServiceConnected; xóa instance trong onUnbind, onDestroy, onInterrupt.
 * - Kiểm tra trạng thái chuẩn bằng ComponentName.unflattenFromString và ACCESSIBILITY_ENABLED == 1.
 * - Chỉ hiện khi dexOn = true, overlay_taskbar_enabled = true, màn hình bật, screen == DESKTOP,
 *   không ở trong launcher và app foreground không nằm trong danh sách loại trừ.
 */
@SuppressLint("AccessibilityPolicy")
class DexAccessibilityService : AccessibilityService() {

    private class ServiceComposeOwner(private val service: DexAccessibilityService) :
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
    private val mainHandler = Handler(Looper.getMainLooper())

    private var foregroundPkg by mutableStateOf("")
    private var overlayDrawer by mutableStateOf(false)
    private var overlayQp by mutableStateOf(false)
    private var lastTouchMs by mutableLongStateOf(System.currentTimeMillis())
    private var cascadeCount by mutableIntStateOf(0)

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        isConnected = true
        isConnectedFlow.value = true

        vm = DexApp.vm(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        composeOwner = ServiceComposeOwner(this).apply { start() }
        attachOverlay()
        vm.overlayEventSignal++
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt().coerceAtLeast(1)

    private fun attachOverlay() {
        detachOverlayView()
        val owner = composeOwner ?: return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            dpToPx(42),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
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

        runCatching { windowManager.addView(container, params) }
        syncOverlayLayout()
    }

    private fun detachOverlayView() {
        runCatching { rootContainer?.let { windowManager.removeViewImmediate(it) } }
        rootContainer = null
    }

    private fun shouldDisplayOverlay(): Boolean {
        if (!::vm.isInitialized) return false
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
        val autoSec = vm.int("overlay_autohide_sec").coerceAtLeast(0)
        val effectiveAutoSec = when {
            autoSec > 0 -> autoSec
            vm.flag("autohide") -> 4
            else -> 0
        }

        LaunchedEffect(shouldShow, isExpanded, collapsed, vm.overlayEventSignal) {
            if (!shouldShow && (overlayDrawer || overlayQp)) {
                overlayDrawer = false
                overlayQp = false
            }
            syncOverlayLayout()
        }

        // Tự ẩn sau N giây không chạm vào taskbar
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
                performGlobalAction(GLOBAL_ACTION_RECENTS)
            },
            onHome = {
                overlayDrawer = false
                overlayQp = false
                performHome(this@DexAccessibilityService)
            },
            onBack = {
                performGlobalAction(GLOBAL_ACTION_BACK)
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
                putExtra(EXTRA_OPEN_SETTINGS, true)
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

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val type = event?.eventType ?: return
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == "com.android.systemui" || pkg == "android") return
        mainHandler.post {
            foregroundPkg = pkg
            if (::vm.isInitialized) {
                vm.foregroundPkg = pkg
            }
            lastTouchMs = System.currentTimeMillis()
            syncOverlayLayout()
        }
    }

    override fun onInterrupt() {
        if (instance === this) {
            instance = null
            isConnected = false
            isConnectedFlow.value = false
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (instance === this) {
            instance = null
            isConnected = false
            isConnectedFlow.value = false
        }
        detachOverlayView()
        if (::vm.isInitialized) vm.overlayEventSignal++
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
            isConnected = false
            isConnectedFlow.value = false
        }
        detachOverlayView()
        composeOwner?.destroy()
        composeOwner = null
        if (::vm.isInitialized) vm.overlayEventSignal++
    }

    companion object {
        const val EXTRA_OPEN_SETTINGS = "extra_open_settings"
        private val fallbackScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

        @Volatile
        var instance: DexAccessibilityService? = null
            private set

        val isConnectedFlow = MutableStateFlow(false)
        var isConnected by mutableStateOf(false)
            private set

        fun getStatus(context: Context): AccessibilityStatus {
            if (instance != null) return AccessibilityStatus.CONNECTED
            val listed = isListedAndEnabledInSettings(context)
            return if (listed) AccessibilityStatus.ENABLED_NOT_CONNECTED else AccessibilityStatus.DISABLED
        }

        private fun isListedAndEnabledInSettings(context: Context): Boolean {
            return runCatching {
                val accOn = Settings.Secure.getInt(
                    context.contentResolver,
                    Settings.Secure.ACCESSIBILITY_ENABLED,
                    0
                ) == 1
                if (!accOn) return false
                val enabledRaw = Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ) ?: return false
                val targetCn = ComponentName(context, DexAccessibilityService::class.java)
                enabledRaw.split(':').any { token ->
                    val trimmed = token.trim()
                    if (trimmed.isEmpty()) false
                    else ComponentName.unflattenFromString(trimmed) == targetCn
                }
            }.getOrDefault(false)
        }

        fun isEnabled(context: Context): Boolean = getStatus(context) == AccessibilityStatus.CONNECTED

        fun openAccessibilitySettings(context: Context, toastMsg: String? = null) {
            if (!toastMsg.isNullOrBlank()) {
                Toast.makeText(context, toastMsg, Toast.LENGTH_LONG).show()
            }
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }.onFailure {
                Toast.makeText(context, "Không thể mở Cài đặt Trợ năng trên thiết bị này", Toast.LENGTH_SHORT).show()
            }
        }

        /** Nút Trang chủ (□): luôn chạy bằng Intent HOME, KHÔNG phụ thuộc Trợ năng. */
        fun performHome(context: Context): Boolean {
            val startedOwnHome = runCatching {
                val intent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    setPackage(context.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (startedOwnHome) return true

            val startedAnyHome = runCatching {
                val intent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (startedAnyHome) return true

            return instance?.performGlobalAction(GLOBAL_ACTION_HOME) ?: false
        }

        /** Nút Đa nhiệm (|||): ưu tiên Trợ năng; fallback Shizuku `input keyevent 187`. */
        fun performRecents(context: Context): Boolean {
            val svc = instance
            if (svc != null) {
                return svc.performGlobalAction(GLOBAL_ACTION_RECENTS)
            }
            if (ShizukuBridge.isReady(context)) {
                fallbackScope.launch {
                    val res = ShizukuBridge.runShell(context, "input keyevent 187")
                    if (!res.ok) {
                        Toast.makeText(context, "Lỗi Đa nhiệm qua Shizuku: ${res.output}", Toast.LENGTH_SHORT).show()
                    }
                }
                return true
            }
            openAccessibilitySettings(
                context,
                "Hãy bật Dịch vụ Taskbar trong Trợ năng hoặc cấp quyền Shizuku để dùng nút Đa nhiệm"
            )
            return false
        }

        /** Nút Quay lại (◁): ưu tiên Trợ năng; fallback Shizuku `input keyevent 4`. */
        fun performBack(context: Context): Boolean {
            val svc = instance
            if (svc != null) {
                return svc.performGlobalAction(GLOBAL_ACTION_BACK)
            }
            if (ShizukuBridge.isReady(context)) {
                fallbackScope.launch {
                    val res = ShizukuBridge.runShell(context, "input keyevent 4")
                    if (!res.ok) {
                        Toast.makeText(context, "Lỗi Quay lại qua Shizuku: ${res.output}", Toast.LENGTH_SHORT).show()
                    }
                }
                return true
            }
            openAccessibilitySettings(
                context,
                "Hãy bật Dịch vụ Taskbar trong Trợ năng hoặc cấp quyền Shizuku để dùng nút Quay lại"
            )
            return false
        }
    }
}
