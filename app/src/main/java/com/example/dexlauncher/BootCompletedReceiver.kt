package com.example.dexlauncher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import org.json.JSONObject

/**
 * Khởi động lại OverlayTaskbarService khi thiết bị khởi động xong hoặc app vừa cập nhật nếu đã bật công tắc.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        val prefs = context.getSharedPreferences("dex", Context.MODE_PRIVATE)
        val dexOn = prefs.getBoolean("dex", true)
        val overlayEnabled = runCatching {
            val f = prefs.getString("flags", null) ?: return@runCatching false
            JSONObject(f).optBoolean("overlay_taskbar_enabled", false)
        }.getOrDefault(false)

        if (dexOn && overlayEnabled && Settings.canDrawOverlays(context)) {
            OverlayTaskbarService.start(context)
        }
    }
}
