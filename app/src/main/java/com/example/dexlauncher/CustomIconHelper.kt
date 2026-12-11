package com.example.dexlauncher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.io.FileOutputStream

object CustomIconHelper {
    private val cache = HashMap<String, ImageBitmap>()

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

            val dir = File(context.filesDir, "icons")
            if (!dir.exists()) dir.mkdirs()
            val safeName = pkg.replace(Regex("[^a-zA-Z0-9._-]"), "_") + ".png"
            val dest = File(dir, safeName)
            FileOutputStream(dest).use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            cache[dest.absolutePath] = scaled.asImageBitmap()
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
