package com.example.dexlauncher

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlin.math.ceil

data class PhoneWidgetInfo(
    val info: AppWidgetProviderInfo,
    val pkg: String,
    val appLabel: String,
    val appIcon: ImageBitmap?,
    val widgetLabel: String,
    val spanW: Int,
    val spanH: Int,
    val preview: ImageBitmap?
)

data class AppWidgetGroup(
    val pkg: String,
    val appLabel: String,
    val appIcon: ImageBitmap?,
    val widgets: List<PhoneWidgetInfo>
)

object WidgetHostHelper {
    const val HOST_ID = 1024
    const val REQUEST_CONFIGURE_WIDGET = 4092

    fun needsConfigureActivity(info: AppWidgetProviderInfo): Boolean {
        if (info.configure == null) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) == 0
        } else {
            true
        }
    }

    fun isReconfigurable(info: AppWidgetProviderInfo): Boolean {
        if (info.configure == null) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE) != 0
        } else {
            false
        }
    }

    fun computeCellSpan(info: AppWidgetProviderInfo): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (info.targetCellWidth > 0 && info.targetCellHeight > 0) {
                return info.targetCellWidth.coerceIn(1, 7) to info.targetCellHeight.coerceIn(1, 5)
            }
        }
        val w = ceil((info.minWidth + 24) / 72f).toInt().coerceIn(1, 6)
        val h = ceil((info.minHeight + 24) / 68f).toInt().coerceIn(1, 5)
        return w to h
    }

    fun loadInstalledWidgetGroups(context: Context): List<AppWidgetGroup> {
        val awm = AppWidgetManager.getInstance(context) ?: return emptyList()
        val pm = context.packageManager
        val densityDpi = context.resources.displayMetrics.densityDpi
        val providers = runCatching { awm.installedProviders }.getOrDefault(emptyList())

        val appCache = HashMap<String, Pair<String, ImageBitmap?>>()

        val items = providers.mapNotNull { info ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER) != 0
            ) {
                return@mapNotNull null
            }

            val pkg = info.provider.packageName
            val (appLabel, appIcon) = appCache.getOrPut(pkg) {
                val ai = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getApplicationInfo(pkg, 0)
                    }
                }.getOrNull()
                val label = ai?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() }
                    ?: pkg.substringAfterLast('.')
                val icon = ai?.let {
                    runCatching { pm.getApplicationIcon(it).toBitmap(96, 96).asImageBitmap() }.getOrNull()
                }
                label to icon
            }

            val widgetLabel = runCatching { info.loadLabel(pm).toString() }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: appLabel

            val preview = runCatching {
                info.loadPreviewImage(context, densityDpi)?.let { d ->
                    val bw = d.intrinsicWidth.coerceIn(72, 420)
                    val bh = d.intrinsicHeight.coerceIn(72, 260)
                    d.toBitmap(bw, bh).asImageBitmap()
                }
            }.getOrNull() ?: runCatching {
                info.loadIcon(context, densityDpi)?.toBitmap(120, 120)?.asImageBitmap()
            }.getOrNull() ?: appIcon

            val (spanW, spanH) = computeCellSpan(info)
            PhoneWidgetInfo(
                info = info,
                pkg = pkg,
                appLabel = appLabel,
                appIcon = appIcon,
                widgetLabel = widgetLabel,
                spanW = spanW,
                spanH = spanH,
                preview = preview
            )
        }

        return items
            .groupBy { it.pkg }
            .map { (pkg, list) ->
                val first = list.first()
                AppWidgetGroup(
                    pkg = pkg,
                    appLabel = first.appLabel,
                    appIcon = first.appIcon,
                    widgets = list.sortedBy { it.widgetLabel.lowercase() }
                )
            }
            .sortedBy { it.appLabel.lowercase() }
    }
}
