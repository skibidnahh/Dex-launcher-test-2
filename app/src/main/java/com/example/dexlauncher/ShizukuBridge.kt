package com.example.dexlauncher

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

enum class ShizukuStatus {
    NOT_INSTALLED,
    NOT_RUNNING,
    PERMISSION_REQUIRED,
    READY
}

data class ShellResult(
    val ok: Boolean,
    val exitCode: Int,
    val output: String
)

/**
 * Quản lý vòng đời kết nối Shizuku, xin quyền và thực thi lệnh shell qua IShizukuService.
 */
object ShizukuBridge {
    private const val REQ_PERMISSION_CODE = 4201

    val statusFlow = MutableStateFlow(ShizukuStatus.NOT_INSTALLED)
    var status by mutableStateOf(ShizukuStatus.NOT_INSTALLED)
        private set

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var service: IShizukuService? = null

    @Volatile
    private var pendingBindDeferred: CompletableDeferred<IShizukuService?>? = null

    private var listenersRegistered = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val svc = IShizukuService.Stub.asInterface(binder)
            service = svc
            pendingBindDeferred?.complete(svc)
            pendingBindDeferred = null
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            pendingBindDeferred?.complete(null)
            pendingBindDeferred = null
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        appContext?.let { refreshStatus(it) }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        service = null
        appContext?.let { refreshStatus(it) }
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQ_PERMISSION_CODE) {
                val ctx = appContext
                if (ctx != null) {
                    refreshStatus(ctx)
                    if (grantResult == PackageManager.PERMISSION_GRANTED) {
                        ensureBound(ctx)
                        Toast.makeText(ctx, "Đã cấp quyền Shizuku thành công", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(ctx, "Bạn đã từ chối quyền Shizuku", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

    fun init(context: Context) {
        appContext = context.applicationContext
        if (!listenersRegistered) {
            listenersRegistered = true
            runCatching {
                Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
                Shizuku.addBinderDeadListener(binderDeadListener)
                Shizuku.addRequestPermissionResultListener(permissionResultListener)
            }
        }
        refreshStatus(context)
    }

    fun refreshStatus(context: Context): ShizukuStatus {
        appContext = context.applicationContext
        val next = computeStatus(context)
        status = next
        statusFlow.value = next
        if (next == ShizukuStatus.READY && service == null) {
            ensureBound(context)
        }
        return next
    }

    private fun computeStatus(context: Context): ShizukuStatus {
        if (!FreeformLauncher.isShizukuInstalled(context)) return ShizukuStatus.NOT_INSTALLED
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!alive) return ShizukuStatus.NOT_RUNNING
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        return if (granted) ShizukuStatus.READY else ShizukuStatus.PERMISSION_REQUIRED
    }

    fun isReady(context: Context): Boolean = refreshStatus(context) == ShizukuStatus.READY

    fun requestPermission(context: Context) {
        val current = refreshStatus(context)
        when (current) {
            ShizukuStatus.NOT_INSTALLED -> {
                Toast.makeText(context, "Chưa cài đặt ứng dụng Shizuku trên thiết bị", Toast.LENGTH_SHORT).show()
            }
            ShizukuStatus.NOT_RUNNING -> {
                Toast.makeText(context, "Hãy mở app Shizuku và bấm Khởi động dịch vụ trước", Toast.LENGTH_LONG).show()
                runCatching {
                    context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")?.let {
                        it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(it)
                    }
                }
            }
            ShizukuStatus.PERMISSION_REQUIRED -> {
                runCatching {
                    Shizuku.requestPermission(REQ_PERMISSION_CODE)
                }.onFailure {
                    Toast.makeText(context, "Không thể gửi yêu cầu cấp quyền Shizuku: ${it.message}", Toast.LENGTH_SHORT).show()
                }
            }
            ShizukuStatus.READY -> {
                ensureBound(context)
                Toast.makeText(context, "Shizuku đã sẵn sàng", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun userServiceArgs(context: Context): Shizuku.UserServiceArgs {
        return Shizuku.UserServiceArgs(
            ComponentName(context.packageName, ShizukuUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shizuku_svc")
            .debuggable(false)
            .version(1)
    }

    private fun ensureBound(context: Context) {
        if (service != null) return
        runCatching {
            Shizuku.bindUserService(userServiceArgs(context), serviceConnection)
        }
    }

    private suspend fun getOrBindService(context: Context): IShizukuService? {
        service?.let { s ->
            if (runCatching { s.asBinder().pingBinder() }.getOrDefault(false)) return s
            service = null
        }
        if (refreshStatus(context) != ShizukuStatus.READY) return null

        val deferred = CompletableDeferred<IShizukuService?>()
        pendingBindDeferred = deferred
        withContext(Dispatchers.Main) {
            ensureBound(context)
        }
        return withTimeoutOrNull(2200L) {
            deferred.await()
        } ?: service
    }

    suspend fun runShell(context: Context, command: String): ShellResult = withContext(Dispatchers.IO) {
        val current = refreshStatus(context)
        if (current != ShizukuStatus.READY) {
            val reason = when (current) {
                ShizukuStatus.NOT_INSTALLED -> "Chưa cài Shizuku"
                ShizukuStatus.NOT_RUNNING -> "Dịch vụ Shizuku chưa chạy"
                ShizukuStatus.PERMISSION_REQUIRED -> "Chưa cấp quyền Shizuku cho DeX Launcher"
                ShizukuStatus.READY -> ""
            }
            return@withContext ShellResult(false, -1, reason)
        }

        val svc = getOrBindService(context)
            ?: return@withContext ShellResult(false, -1, "Không kết nối được Shizuku UserService")

        runCatching {
            val raw = svc.executeCommandWithOutput(command) ?: ""
            if (raw.startsWith("__EXIT:")) {
                val nl = raw.indexOf('\n')
                val codeStr = if (nl > 0) raw.substring(7, nl).trim() else raw.substring(7).trim()
                val exit = codeStr.toIntOrNull() ?: -1
                val body = if (nl > 0 && nl + 1 < raw.length) raw.substring(nl + 1).trim() else ""
                ShellResult(exit == 0, exit, body)
            } else {
                ShellResult(true, 0, raw.trim())
            }
        }.getOrElse { e ->
            service = null
            ShellResult(false, -1, e.message ?: "Lỗi gọi Shizuku UserService")
        }
    }

    /**
     * Cấp WRITE_SECURE_SETTINGS qua Shizuku và bật DexAccessibilityService mà không ghi đè các service khác.
     */
    suspend fun autoEnableAccessibility(context: Context): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val grantRes = runShell(
            context,
            "pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS"
        )
        if (!grantRes.ok) {
            return@withContext false to (grantRes.output.ifBlank { "Không cấp được WRITE_SECURE_SETTINGS qua Shizuku" })
        }

        val targetFlat = ComponentName(context, DexAccessibilityService::class.java).flattenToString()
        val existingRaw = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        }.getOrNull().orEmpty()

        val parts = existingRaw.split(':').map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
        val alreadyListed = parts.any { entry ->
            ComponentName.unflattenFromString(entry) == ComponentName(context, DexAccessibilityService::class.java)
        }
        if (!alreadyListed) {
            parts.add(targetFlat)
        }
        val merged = parts.joinToString(":")

        val wroteViaApi = runCatching {
            Settings.Secure.putString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, merged)
            Settings.Secure.putInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            true
        }.getOrDefault(false)

        if (!wroteViaApi) {
            val s1 = runShell(context, "settings put secure enabled_accessibility_services '$merged'")
            val s2 = runShell(context, "settings put secure accessibility_enabled 1")
            if (!s1.ok || !s2.ok) {
                return@withContext false to "Không thể ghi cấu hình Trợ năng (${s1.output})"
            }
        }

        // Chờ tối đa 1.5s để hệ thống bind DexAccessibilityService
        repeat(15) {
            if (DexAccessibilityService.instance != null) {
                return@withContext true to "Đã tự bật và kết nối Dịch vụ Trợ năng thành công"
            }
            delay(100L)
        }
        true to "Đã ghi cấu hình bật Trợ năng; hệ thống đang hoàn tất kết nối"
    }
}
