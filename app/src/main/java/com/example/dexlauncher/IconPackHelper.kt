package com.example.dexlauncher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

data class IconPackInfo(
    val pkg: String,
    val label: String,
    val icon: ImageBitmap?
)

data class IconPackMeta(
    val packPkg: String,
    val componentToDrawable: Map<String, String>,
    val packageToDrawable: Map<String, String>,
    val allDrawables: List<String>,
    val iconBacks: List<String>,
    val iconMasks: List<String>,
    val iconUpons: List<String>,
    val scaleFactor: Float
)

/**
 * Hỗ trợ quét, đọc `appfilter.xml` / `drawable.xml`, render & cache bitmap trên đĩa cho Icon Pack chuẩn ADW/Nova/Apex/Go.
 */
object IconPackHelper {
    private val THEME_ACTIONS = listOf(
        "org.adw.launcher.THEMES",
        "com.novalauncher.THEME",
        "com.fede.launcher.THEME_ICONPACK",
        "com.anddoes.launcher.THEME",
        "com.gau.go.launcherex.theme"
    )

    private val metaCache = ConcurrentHashMap<String, IconPackMeta>()
    private val bitmapCache = ConcurrentHashMap<String, ImageBitmap>()

    fun findIconPacks(context: Context): List<IconPackInfo> {
        val pm = context.packageManager
        val found = LinkedHashMap<String, IconPackInfo>()
        for (action in THEME_ACTIONS) {
            val list = runCatching {
                pm.queryIntentActivities(Intent(action), PackageManager.GET_META_DATA)
            }.getOrDefault(emptyList())
            for (ri in list) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || found.containsKey(pkg)) continue
                val label = runCatching { ri.loadLabel(pm).toString() }.getOrDefault(pkg)
                val icon = runCatching { ri.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull()
                found[pkg] = IconPackInfo(pkg, label, icon)
            }
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    fun getPackMeta(context: Context, packPkg: String): IconPackMeta? {
        if (packPkg.isBlank()) return null
        metaCache[packPkg]?.let { return it }
        val parsed = runCatching { parsePack(context, packPkg) }.getOrNull() ?: return null
        metaCache[packPkg] = parsed
        return parsed
    }

    private fun parsePack(context: Context, packPkg: String): IconPackMeta {
        val pm = context.packageManager
        val res = pm.getResourcesForApplication(packPkg)
        val compMap = LinkedHashMap<String, String>()
        val pkgMap = LinkedHashMap<String, String>()
        val drawableSet = LinkedHashSet<String>()
        val backs = ArrayList<String>()
        val masks = ArrayList<String>()
        val upons = ArrayList<String>()
        var scale = 1f

        fun parseAppFilterXml(parser: XmlPullParser) {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name?.lowercase()) {
                        "item" -> {
                            val comp = parser.getAttributeValue(null, "component") ?: ""
                            val drawable = parser.getAttributeValue(null, "drawable") ?: ""
                            if (comp.isNotBlank() && drawable.isNotBlank()) {
                                drawableSet.add(drawable)
                                val inner = comp.removePrefix("ComponentInfo{").removeSuffix("}")
                                compMap[inner] = drawable
                                val slashIdx = inner.indexOf('/')
                                if (slashIdx > 0) {
                                    val p = inner.substring(0, slashIdx)
                                    pkgMap.putIfAbsent(p, drawable)
                                }
                            }
                        }
                        "iconback" -> {
                            for (i in 0 until parser.attributeCount) {
                                val v = parser.getAttributeValue(i)
                                if (!v.isNullOrBlank()) backs.add(v)
                            }
                        }
                        "iconmask" -> {
                            for (i in 0 until parser.attributeCount) {
                                val v = parser.getAttributeValue(i)
                                if (!v.isNullOrBlank()) masks.add(v)
                            }
                        }
                        "iconupon" -> {
                            for (i in 0 until parser.attributeCount) {
                                val v = parser.getAttributeValue(i)
                                if (!v.isNullOrBlank()) upons.add(v)
                            }
                        }
                        "scale" -> {
                            parser.getAttributeValue(null, "factor")?.toFloatOrNull()?.let {
                                scale = it.coerceIn(0.4f, 1.3f)
                            }
                        }
                    }
                }
                event = parser.next()
            }
        }

        // 1) Đọc assets/appfilter.xml hoặc res/xml/appfilter
        var loadedFilter = false
        runCatching {
            res.assets.open("appfilter.xml").use { input ->
                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser()
                parser.setInput(input, "UTF-8")
                parseAppFilterXml(parser)
                loadedFilter = true
            }
        }
        if (!loadedFilter) {
            val xmlId = res.getIdentifier("appfilter", "xml", packPkg)
            if (xmlId != 0) {
                runCatching {
                    res.getXml(xmlId).use { parser -> parseAppFilterXml(parser) }
                }
            }
        }

        // 2) Đọc thêm danh sách drawable từ drawable.xml (nếu có) để người dùng tìm kiếm đầy đủ
        fun parseDrawableList(parser: XmlPullParser) {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name.equals("item", ignoreCase = true)) {
                    val d = parser.getAttributeValue(null, "drawable")
                    if (!d.isNullOrBlank()) drawableSet.add(d)
                }
                event = parser.next()
            }
        }
        var loadedDrawables = false
        runCatching {
            res.assets.open("drawable.xml").use { input ->
                val parser = XmlPullParserFactory.newInstance().newPullParser()
                parser.setInput(input, "UTF-8")
                parseDrawableList(parser)
                loadedDrawables = true
            }
        }
        if (!loadedDrawables) {
            val dXmlId = res.getIdentifier("drawable", "xml", packPkg)
            if (dXmlId != 0) {
                runCatching { res.getXml(dXmlId).use { parseDrawableList(it) } }
            }
        }

        // 3) Fallback duyệt field R.drawable của package icon pack
        if (drawableSet.size < 20) {
            runCatching {
                val packCtx = context.createPackageContext(packPkg, Context.CONTEXT_IGNORE_SECURITY)
                val rDrawable = packCtx.classLoader.loadClass("$packPkg.R\$drawable")
                for (f in rDrawable.fields) {
                    val name = f.name
                    if (!name.startsWith("abc_") && !name.startsWith("ic_launcher")) {
                        drawableSet.add(name)
                    }
                    if (drawableSet.size >= 1500) break
                }
            }
        }

        return IconPackMeta(
            packPkg = packPkg,
            componentToDrawable = compMap,
            packageToDrawable = pkgMap,
            allDrawables = drawableSet.toList().sorted(),
            iconBacks = backs,
            iconMasks = masks,
            iconUpons = upons,
            scaleFactor = scale
        )
    }

    private fun loadPackRawDrawable(res: Resources, packPkg: String, name: String): Bitmap? {
        val id = res.getIdentifier(name, "drawable", packPkg)
        if (id == 0) return null
        return runCatching {
            @Suppress("DEPRECATION")
            res.getDrawable(id, null)?.toBitmap(192, 192)
        }.getOrNull()
    }

    fun loadDrawableBitmap(context: Context, packPkg: String, drawableName: String): ImageBitmap? {
        val cacheKey = "raw|$packPkg|$drawableName"
        bitmapCache[cacheKey]?.let { return it }
        return runCatching {
            val res = context.packageManager.getResourcesForApplication(packPkg)
            val bmp = loadPackRawDrawable(res, packPkg, drawableName) ?: return null
            val ib = bmp.asImageBitmap()
            bitmapCache[cacheKey] = ib
            ib
        }.getOrNull()
    }

    fun savePackDrawableAsFile(context: Context, packPkg: String, drawableName: String, outFile: File): ImageBitmap? {
        return runCatching {
            val res = context.packageManager.getResourcesForApplication(packPkg)
            val bmp = loadPackRawDrawable(res, packPkg, drawableName) ?: return null
            outFile.parentFile?.mkdirs()
            FileOutputStream(outFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bmp.asImageBitmap()
        }.getOrNull()
    }

    fun resolvePackAppIcon(
        context: Context,
        packPkg: String,
        appPkg: String,
        launchComponent: ComponentName?,
        systemDrawableProvider: () -> Drawable?
    ): ImageBitmap? {
        if (packPkg.isBlank()) return null
        val cacheKey = "app|$packPkg|$appPkg"
        bitmapCache[cacheKey]?.let { return it }

        val diskDir = File(context.filesDir, "pack_cache/${packPkg.replace(Regex("[^a-zA-Z0-9._-]"), "_")}")
        val diskFile = File(diskDir, "${appPkg.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.png")
        if (diskFile.exists()) {
            val decoded = runCatching { BitmapFactory.decodeFile(diskFile.absolutePath)?.asImageBitmap() }.getOrNull()
            if (decoded != null) {
                bitmapCache[cacheKey] = decoded
                return decoded
            }
        }

        val meta = getPackMeta(context, packPkg) ?: return null
        val res = runCatching { context.packageManager.getResourcesForApplication(packPkg) }.getOrNull() ?: return null

        val compShort = launchComponent?.let { "${it.packageName}/${it.className}" }
        val drawableName = (compShort?.let { meta.componentToDrawable[it] })
            ?: meta.packageToDrawable[appPkg]

        val rendered: Bitmap? = if (!drawableName.isNullOrBlank()) {
            loadPackRawDrawable(res, packPkg, drawableName)
        } else if (meta.iconBacks.isNotEmpty() || meta.iconMasks.isNotEmpty() || meta.iconUpons.isNotEmpty()) {
            val sysBmp = runCatching { systemDrawableProvider()?.toBitmap(192, 192) }.getOrNull()
            sysBmp?.let { composeMaskedIcon(res, packPkg, meta, it, appPkg) }
        } else {
            null
        }

        if (rendered == null) return null
        runCatching {
            if (!diskDir.exists()) diskDir.mkdirs()
            FileOutputStream(diskFile).use { out ->
                rendered.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }
        val ib = rendered.asImageBitmap()
        bitmapCache[cacheKey] = ib
        return ib
    }

    private fun composeMaskedIcon(
        res: Resources,
        packPkg: String,
        meta: IconPackMeta,
        original: Bitmap,
        appPkg: String
    ): Bitmap {
        val size = 192
        val result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val idxSeed = kotlin.math.abs(appPkg.hashCode())

        if (meta.iconBacks.isNotEmpty()) {
            val backName = meta.iconBacks[idxSeed % meta.iconBacks.size]
            loadPackRawDrawable(res, packPkg, backName)?.let { backBmp ->
                val scaled = Bitmap.createScaledBitmap(backBmp, size, size, true)
                canvas.drawBitmap(scaled, 0f, 0f, paint)
            }
        }

        val innerBmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val innerCanvas = Canvas(innerBmp)
        val scaledSize = (size * meta.scaleFactor).toInt().coerceIn(48, size)
        val offset = ((size - scaledSize) / 2f)
        val iconScaled = Bitmap.createScaledBitmap(original, scaledSize, scaledSize, true)
        innerCanvas.drawBitmap(iconScaled, offset, offset, paint)

        if (meta.iconMasks.isNotEmpty()) {
            val maskName = meta.iconMasks[idxSeed % meta.iconMasks.size]
            loadPackRawDrawable(res, packPkg, maskName)?.let { maskBmp ->
                val maskScaled = Bitmap.createScaledBitmap(maskBmp, size, size, true)
                val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
                }
                innerCanvas.drawBitmap(maskScaled, 0f, 0f, maskPaint)
            }
        }

        canvas.drawBitmap(innerBmp, 0f, 0f, paint)

        if (meta.iconUpons.isNotEmpty()) {
            val uponName = meta.iconUpons[idxSeed % meta.iconUpons.size]
            loadPackRawDrawable(res, packPkg, uponName)?.let { uponBmp ->
                val uponScaled = Bitmap.createScaledBitmap(uponBmp, size, size, true)
                canvas.drawBitmap(uponScaled, 0f, 0f, paint)
            }
        }
        return result
    }

    fun clearDiskCache(context: Context) {
        bitmapCache.clear()
        runCatching { File(context.filesDir, "pack_cache").deleteRecursively() }
    }
}
