package com.example.dexlauncher

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

object InstalledApps {
    const val SETTINGS_ID = "internal.settings"

    fun load(ctx: Context): List<AppInfo> {
        val pm = ctx.packageManager
        val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val real = pm.queryIntentActivities(q, 0).mapNotNull { ri ->
            val pkg = ri.activityInfo.packageName
            if (pkg == ctx.packageName) return@mapNotNull null
            AppInfo(
                pkg = pkg,
                label = ri.loadLabel(pm).toString(),
                icon = runCatching { ri.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull(),
                launch = pm.getLaunchIntentForPackage(pkg)
            )
        }.distinctBy { it.pkg }.sortedBy { it.label.lowercase() }
        // Mục nội bộ: mở cửa sổ Samsung DeX settings
        return listOf(AppInfo(SETTINGS_ID, "DeX Settings", null, null)) + real
    }
}
