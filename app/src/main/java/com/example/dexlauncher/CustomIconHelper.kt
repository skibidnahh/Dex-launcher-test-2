package com.example.dexlauncher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Quản lý icon tuỳ chỉnh cho từng ứng dụng (192x192 PNG lưu nội bộ + cache RAM):
 * hỗ trợ 3 nguồn: (1) ảnh từ thư viện, (2) icon từ gói Icon Pack, (3) icon của một ứng dụng bất kỳ khác.
 */
object CustomIconHelper {
    private val cache = ConcurrentHashMap<String, ImageBitmap>()

    private fun destFile(context: Context, pkg: String): File {
        val dir = File(context.filesDir, "icons")
        if (!dir.exists()) dir.mkdirs()
        val safeName = pkg.replace(Regex("[^a-zA-Z0-9._-]"), "_") + ".png"
        return File(dir, safeName)
    }

    fun saveCustomIconFromUri(context: Context, pkg: String, uri: Uri): String? {
        return runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input)
            } ?: return null

            val size = minOf(raw.width, raw.height).coerceAtLeast(1)
            val left = (raw.width - size) / 2
            val top = (raw.height - size) / 2
            val squared = Bitmap.createBitmap(raw, left, top, size, size)
            val scaled = if (size == 192) squared else Bitmap.createScaledBitmap(squared, 192, 192, true)
            if (squared !== raw && squared !== scaled) squared.recycle()
            if (raw !== scaled) raw.recycle()

            val dest = destFile(context, pkg)
            FileOutputStream(dest).use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            cache[dest.absolutePath] = scaled.asImageBitmap()
            dest.absolutePath
        }.getOrNull()
    }

    fun saveCustomIconFromPack(
        context: Context,
        targetPkg: String,
        packPkg: String,
        drawableName: String
    ): String? {
        val dest = destFile(context, targetPkg)
        val ib = IconPackHelper.savePackDrawableAsFile(context, packPkg, drawableName, dest) ?: return null
        cache[dest.absolutePath] = ib
        return dest.absolutePath
    }

    fun saveCustomIconFromApp(
        context: Context,
        targetPkg: String,
        sourceAppPkg: String
    ): String? {
        return runCatching {
            val pm = context.packageManager
            val drawable = pm.getApplicationIcon(sourceAppPkg)
            val bmp = drawable.toBitmap(192, 192)
            val dest = destFile(context, targetPkg)
            FileOutputStream(dest).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            cache[dest.absolutePath] = bmp.asImageBitmap()
            dest.absolutePath
        }.getOrNull()
    }

    fun loadBitmap(path: String?): ImageBitmap? {
        if (path.isNullOrBlank()) return null
        cache[path]?.let { return it }
        return runCatching {
            val f = File(path)
            if (!f.exists()) return null
            val bmp = BitmapFactory.decodeFile(f.absolutePath) ?: return null
            val ib = bmp.asImageBitmap()
            cache[path] = ib
            ib
        }.getOrNull()
    }

    fun deleteIconFile(path: String?) {
        if (path.isNullOrBlank()) return
        cache.remove(path)
        runCatching { File(path).delete() }
    }
}
