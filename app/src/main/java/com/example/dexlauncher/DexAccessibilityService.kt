package com.example.dexlauncher

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.dexlauncher.ui.AppDrawer
import com.example.dexlauncher.ui.QuickPanel
import com.example.dexlauncher.ui.Taskbar

/**
 * AccessibilityService dựng thanh Taskbar nổi (TYPE_ACCESSIBILITY_OVERLAY) hiển thị trên mọi app khác:
 *  - Tự ẩn khi ở trong Launcher hoặc khi màn hình khóa (LOCK/EDIT) hoặc khi tắt DeX.
 *  - Tự mở rộng toàn màn hình có scrim khi mở App Drawer hoặc Quick Panel ngay từ overlay.
 *  - Thực thi GLOBAL_ACTION_RECENTS, Home về Launcher, GLOBAL_ACTION_BACK cho 3 nút góc.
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
    private lateinit var composeOwner: ServiceComposeOwner
    private var rootContainer: FrameLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private var foregroundPkg by mutableStateOf("")
    private var overlayDrawer by mutableStateOf(false)
    private var overlayQp by mutableStateOf(false)
    private var overlayRevealed by mutableStateOf(false)
    private var cascadeCount by mutableIntStateOf(0)

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        vm = DexApp.vm(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        composeOwner = ServiceComposeOwner(this).apply { start() }
        attachOverlay()
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    private fun attachOverlay() {
        val barHeight = dpToPx(42)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            barHeight,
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
            setViewTreeLifecycleOwner(composeOwner)
            setViewTreeSavedStateRegistryOwner(composeOwner)
            setViewTreeViewModelStoreOwner(composeOwner)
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

    @Composable
    private fun OverlayContent() {
        val shouldShowOverlay = vm.dexOn &&
            vm.screen == Screen.DESKTOP &&
            !vm.isLauncherForeground &&
            foregroundPkg != packageName &&
            vm.isScreenActive

        val autoHide = vm.flag("autohide")
        val isExpanded = overlayDrawer || overlayQp

        LaunchedEffect(shouldShowOverlay, isExpanded, autoHide, overlayRevealed, vm.overlayEventSignal) {
            if (!shouldShowOverlay && (overlayDrawer || overlayQp)) {
                overlayDrawer = false
                overlayQp = false
                overlayRevealed = false
            }
            syncOverlayLayout()
        }

        if (!shouldShowOverlay) return

        val collapsedAutoHide = autoHide && !overlayRevealed && !isExpanded

        if (collapsedAutoHide) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                Box(
                    Modifier
                        .padding(bottom = 2.dp)
                        .clip(CircleShape)
                        .background(Color(0x9917184A))
                        .clickable { overlayRevealed = true }
                        .padding(horizontal = 20.dp, vertical = 2.dp)
                ) {
                    Text("Taskbar", color = Color.White.copy(alpha = 0.88f), fontSize = 10.sp)
                }
            }
            return
        }

        Box(Modifier.fillMaxSize()) {
            // Khi Drawer hoặc QuickPanel đang mở, hiện scrim toàn màn hình chạm-để-đóng
            if (isExpanded) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0x33000000))
                        .pointerInput(Unit) {
                            detectTapGestures {
                                overlayDrawer = false
                                overlayQp = false
                                if (autoHide) overlayRevealed = false
                            }
                        }
                )
            }

            if (overlayDrawer) {
                AppDrawer(
                    vm = vm,
                    dimmed = false,
                    onOpen = { pkg -> launchFromOverlay(pkg, null) },
                    onGhost = {},
                    onOpenWithMode = { pkg, mode -> launchFromOverlay(pkg, mode) },
                    onCloseDrawer = { overlayDrawer = false },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 54.dp)
                        .widthIn(max = 567.dp)
                        .fillMaxWidth(0.92f)
                        .heightIn(max = 460.dp)
                )
            }

            if (overlayQp) {
                QuickPanel(
                    vm = vm,
                    onClose = { overlayQp = false },
                    onOpenSettings = {
                        overlayQp = false
                        openLauncherSettingsFromOverlay()
                    },
                    anchoredTop = false,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 15.dp, bottom = 50.dp)
                )
            }

            Taskbar(
                vm = vm,
                onDrawer = {
                    overlayDrawer = !overlayDrawer
                    overlayQp = false
                },
                onTray = {
                    overlayQp = !overlayQp
                    overlayDrawer = false
                },
                onBack = {
                    if (isExpanded) {
                        overlayDrawer = false
                        overlayQp = false
                    } else {
                        performGlobalAction(GLOBAL_ACTION_BACK)
                    }
                },
                onHome = {
                    overlayDrawer = false
                    overlayQp = false
                    goHomeToLauncher()
                },
                onRecents = {
                    overlayDrawer = false
                    overlayQp = false
                    performGlobalAction(GLOBAL_ACTION_RECENTS)
                },
                onOpen = { pkg -> launchFromOverlay(pkg, null) },
                onOpenWithMode = { pkg, mode -> launchFromOverlay(pkg, mode) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    private fun launchFromOverlay(pkg: String, explicitMode: LaunchMode?) {
        overlayDrawer = false
        overlayQp = false
        if (vm.flag("autohide")) overlayRevealed = false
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

    private fun goHomeToLauncher() {
        runCatching {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                setPackage(packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(intent)
        }.onFailure {
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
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
        val shouldShow = ::vm.isInitialized &&
            vm.dexOn &&
            vm.screen == Screen.DESKTOP &&
            !vm.isLauncherForeground &&
            foregroundPkg != packageName &&
            vm.isScreenActive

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
            val collapsedAutoHide = vm.flag("autohide") && !overlayRevealed && !isExpanded
            if (isExpanded) {
                params.width = WindowManager.LayoutParams.MATCH_PARENT
                params.height = WindowManager.LayoutParams.MATCH_PARENT
                params.gravity = Gravity.BOTTOM or Gravity.START
                params.flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            } else if (collapsedAutoHide) {
                params.width = dpToPx(140)
                params.height = dpToPx(20)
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
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        // Bỏ qua các lớp phủ hệ thống tạm thời (SystemUI thanh âm lượng/thông báo) nếu không phải cửa sổ app chính
        if (pkg == "com.android.systemui" || pkg == "android") return
        mainHandler.post {
            foregroundPkg = pkg
            if (pkg != packageName && vm.flag("autohide")) {
                overlayRevealed = false
            }
            syncOverlayLayout()
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        runCatching { rootContainer?.let { windowManager.removeViewImmediate(it) } }
        rootContainer = null
        if (::composeOwner.isInitialized) composeOwner.destroy()
    }

    companion object {
        const val EXTRA_OPEN_SETTINGS = "extra_open_settings"
        @Volatile
        var instance: DexAccessibilityService? = null
            private set

        fun isEnabled(context: Context): Boolean {
            if (instance != null) return true
            val expected = "${context.packageName}/${DexAccessibilityService::class.java.name}"
            val flat = "${context.packageName}/.${DexAccessibilityService::class.java.simpleName}"
            return runCatching {
                val enabled = Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ) ?: return false
                enabled.contains(expected) || enabled.contains(flat)
            }.getOrDefault(false)
        }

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

        fun performRecents(context: Context): Boolean {
            val svc = instance
            if (svc != null) {
                return svc.performGlobalAction(GLOBAL_ACTION_RECENTS)
            }
            openAccessibilitySettings(context, "Hãy bật Dịch vụ Taskbar trong Trợ năng để dùng nút Đa nhiệm")
            return false
        }

        fun performBack(context: Context): Boolean {
            val svc = instance
            if (svc != null) {
                return svc.performGlobalAction(GLOBAL_ACTION_BACK)
            }
            openAccessibilitySettings(context, "Hãy bật Dịch vụ Taskbar trong Trợ năng để dùng nút Quay lại")
            return false
        }
    }
}
