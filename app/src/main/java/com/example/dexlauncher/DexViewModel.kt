package com.example.dexlauncher

import android.app.Application
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import org.json.JSONArray
import org.json.JSONObject

data class PendingWidgetPlacement(
    val appWidgetId: Int,
    val info: AppWidgetProviderInfo,
    val targetC: Int,
    val targetR: Int,
    val spanW: Int,
    val spanH: Int
)

/** Toàn bộ trạng thái + lưu trữ (SharedPreferences, JSON). Mỗi công tắc/thanh trượt = 1 key. */
class DexViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("dex", Context.MODE_PRIVATE)
    val appWidgetHost: AppWidgetHost = AppWidgetHost(app.applicationContext, WidgetHostHelper.HOST_ID)
    val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(app.applicationContext)
    var pendingWidgetPlacement by mutableStateOf<PendingWidgetPlacement?>(null)

    val apps: List<AppInfo> = InstalledApps.load(app)
    private val appMap = apps.associateBy { it.pkg }
    fun app(id: String): AppInfo? = appMap[id]

    val items = mutableStateListOf<DeskItem>()
    val pinnedTaskbar = mutableStateListOf<String>()
    val hiddenApps = mutableStateListOf<String>()
    val quickTiles = mutableStateListOf<String>()
    val flags = mutableStateMapOf<String, Boolean>()   // công tắc bật/tắt
    val ints = mutableStateMapOf<String, Int>()         // thanh trượt 0..100, kiểu đồng hồ, màu...
    val strs = mutableStateMapOf<String, String>()      // lựa chọn dạng radio & đường dẫn file
    var dexOn by mutableStateOf(true)
    var screen by mutableStateOf(Screen.LOCK)

    private val defFlags = mapOf(
        "badge" to true, "audio" to true, "drawerBtn" to true, "pinned" to true, "recents" to true,
        "autohide" to false, "lockbar" to false, "kbd" to false, "cap" to true, "rep" to true,
        "short" to true, "tap" to true, "nat" to false, "swap" to false, "trail" to false,
        "qs_vib" to true, "qs_data" to true, "qs_dark" to true, "qs_rec" to false, "qs_mir" to false,
        "qs_rot" to false, "qs_show_vol" to true, "qs_show_media" to true, "qs_show_dex" to true,
        "clock_wx" to true, "clock_dt" to true,
        "launch_freeform" to true, "show_labels" to true
    )
    private val defInts = mapOf(
        "vol" to 40, "fs" to 45, "zm" to 55, "ps" to 50, "ss" to 40,
        "clock_style" to 0, "clock_wt" to 500, "clock_col" to 0,
        "clock_scale" to 100, "clock_ox" to 500, "clock_oy" to 220,
        "target_display" to 0, "icon_size" to 42,
        "wallpaper_preset" to 0, "lock_wallpaper_preset" to 0
    )
    private val defStrs = mapOf(
        "res" to "FHD",
        "to" to "10 minutes",
        "clock_font_path" to "",
        "desk_wp_uri" to "",
        "desk_wp_type" to "preset",
        "lock_wp_uri" to "",
        "lock_wp_type" to "preset"
    )
    private val defQuickTiles = listOf(
        "qs_vib", "qs_data", "qs_dark", "qs_rec", "qs_mir", "qs_lock"
    )

    init { load() }

    // ---- API dùng trong UI -------------------------------------------------
    fun flag(k: String) = flags[k] ?: false
    fun toggle(k: String) { flags[k] = !flag(k); save() }
    fun setFlag(k: String, v: Boolean) { flags[k] = v; save() }
    fun int(k: String) = ints[k] ?: 0
    fun setInt(k: String, v: Int) { ints[k] = v; save() }
    fun str(k: String) = strs[k] ?: ""
    fun setStr(k: String, v: String) { strs[k] = v; save() }
    fun switchDex(v: Boolean) { dexOn = v; save() }

    fun moveItem(id: String, c: Int, r: Int) {
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0) { items[i] = items[i].copy(c = c, r = r); save() }
    }

    fun addApp(pkg: String, c: Int, r: Int) {
        val i = items.indexOfFirst { it.id == pkg }
        if (i >= 0) items[i] = items[i].copy(c = c, r = r) else items.add(DeskItem(pkg, ItemType.APP, c, r))
        save()
    }

    fun addWidget(id: String, c: Int, r: Int, w: Int, h: Int) {
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0) items[i] = items[i].copy(c = c, r = r, w = w, h = h)
        else items.add(DeskItem(id, ItemType.WIDGET, c, r, w, h))
        save()
    }

    fun addAndroidWidget(appWidgetId: Int, targetC: Int, targetR: Int, w: Int, h: Int): Boolean {
        val id = "aw:$appWidgetId"
        val probe = DeskItem(id, ItemType.WIDGET, targetC, targetR, w, h)
        val cell = freeCell(items, probe, targetC.coerceIn(0, GridSpec.COLS - w), targetR.coerceIn(0, GridSpec.ROWS - h))
            ?: freeCell(items, probe.copy(w = w.coerceAtMost(2), h = h.coerceAtMost(2)), 0, 0)
            ?: return false
        val finalW = if (freeCell(items, probe, cell.first, cell.second) == cell) w else w.coerceAtMost(2)
        val finalH = if (freeCell(items, probe, cell.first, cell.second) == cell) h else h.coerceAtMost(2)
        items.add(DeskItem(id, ItemType.WIDGET, cell.first, cell.second, finalW, finalH))
        save()
        return true
    }

    fun resizeItem(id: String, newW: Int, newH: Int): Boolean {
        val idx = items.indexOfFirst { it.id == id }
        if (idx < 0) return false
        val cur = items[idx]
        val w = newW.coerceIn(1, GridSpec.COLS)
        val h = newH.coerceIn(1, GridSpec.ROWS)
        val probe = cur.copy(w = w, h = h)
        val cell = freeCell(items, probe, cur.c.coerceIn(0, GridSpec.COLS - w), cur.r.coerceIn(0, GridSpec.ROWS - h))
            ?: return false
        items[idx] = cur.copy(c = cell.first, r = cell.second, w = w, h = h)
        save()
        return true
    }

    fun removeItem(id: String) {
        if (id.startsWith("aw:")) {
            id.removePrefix("aw:").toIntOrNull()?.let { awId ->
                runCatching { appWidgetHost.deleteAppWidgetId(awId) }
            }
        }
        items.removeAll { it.id == id }
        save()
    }

    fun resetLayout() {
        items.forEach { item ->
            if (item.id.startsWith("aw:")) {
                item.id.removePrefix("aw:").toIntOrNull()?.let { awId ->
                    runCatching { appWidgetHost.deleteAppWidgetId(awId) }
                }
            }
        }
        items.clear()
        items.addAll(defaultItems())
        save()
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { appWidgetHost.stopListening() }
    }

    fun isPinnedTaskbar(pkg: String): Boolean = pinnedTaskbar.contains(pkg)
    fun pinToTaskbar(pkg: String) {
        if (!pinnedTaskbar.contains(pkg)) {
            pinnedTaskbar.add(pkg)
            save()
        }
    }
    fun unpinFromTaskbar(pkg: String) {
        if (pinnedTaskbar.remove(pkg)) {
            save()
        }
    }

    fun isHidden(pkg: String): Boolean = hiddenApps.contains(pkg)
    fun toggleHiddenApp(pkg: String) {
        if (hiddenApps.contains(pkg)) hiddenApps.remove(pkg) else hiddenApps.add(pkg)
        save()
    }

    fun addQuickTile(key: String) {
        if (!quickTiles.contains(key)) {
            quickTiles.add(key)
            save()
        }
    }

    fun removeQuickTile(key: String) {
        if (quickTiles.remove(key)) {
            save()
        }
    }

    fun moveQuickTile(key: String, delta: Int) {
        val idx = quickTiles.indexOf(key)
        val target = idx + delta
        if (idx >= 0 && target in 0 until quickTiles.size) {
            quickTiles.removeAt(idx)
            quickTiles.add(target, key)
            save()
        }
    }

    fun resetQuickTiles() {
        quickTiles.clear()
        quickTiles.addAll(defQuickTiles)
        save()
    }

    // ---- lưu / đọc ---------------------------------------------------------
    private fun defaultItems(): List<DeskItem> {
        val list = mutableListOf(
            DeskItem("w:cal", ItemType.WIDGET, 1, 0, 2, 2),
            DeskItem("w:wx", ItemType.WIDGET, 3, 0, 4, 2)
        )
        apps.filter { it.pkg != InstalledApps.SETTINGS_ID }.take(8).forEachIndexed { i, a ->
            list.add(DeskItem(a.pkg, ItemType.APP, 3 + i, 5))
        }
        return list
    }

    private fun defaultPinnedTaskbar(): List<String> {
        return apps.filter { it.pkg != InstalledApps.SETTINGS_ID }
            .take(6)
            .map { it.pkg }
    }

    private fun save() {
        val arr = JSONArray()
        items.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("t", it.type.name)
                    .put("c", it.c).put("r", it.r).put("w", it.w).put("h", it.h)
            )
        }
        val tbArr = JSONArray().also { a -> pinnedTaskbar.forEach { a.put(it) } }
        val hdArr = JSONArray().also { a -> hiddenApps.forEach { a.put(it) } }
        val qsArr = JSONArray().also { a -> quickTiles.forEach { a.put(it) } }
        val f = JSONObject().also { o -> flags.forEach { (k, v) -> o.put(k, v) } }
        val n = JSONObject().also { o -> ints.forEach { (k, v) -> o.put(k, v) } }
        val s = JSONObject().also { o -> strs.forEach { (k, v) -> o.put(k, v) } }
        prefs.edit()
            .putString("items", arr.toString())
            .putString("pinned_tb", tbArr.toString())
            .putString("hidden_apps", hdArr.toString())
            .putString("quick_tiles", qsArr.toString())
            .putString("flags", f.toString())
            .putString("ints", n.toString())
            .putString("strs", s.toString())
            .putBoolean("dex", dexOn)
            .apply()
    }

    private fun load() {
        flags.putAll(defFlags); ints.putAll(defInts); strs.putAll(defStrs)
        runCatching {
            prefs.getString("flags", null)?.let { j -> JSONObject(j).let { o -> o.keys().forEach { k -> flags[k] = o.getBoolean(k) } } }
            prefs.getString("ints", null)?.let { j -> JSONObject(j).let { o -> o.keys().forEach { k -> ints[k] = o.getInt(k) } } }
            prefs.getString("strs", null)?.let { j -> JSONObject(j).let { o -> o.keys().forEach { k -> strs[k] = o.getString(k) } } }
        }
        dexOn = prefs.getBoolean("dex", true)
        val saved = runCatching {
            prefs.getString("items", null)?.let { j ->
                val a = JSONArray(j)
                (0 until a.length()).map {
                    val o = a.getJSONObject(it)
                    DeskItem(
                        o.getString("id"), ItemType.valueOf(o.getString("t")),
                        o.getInt("c"), o.getInt("r"), o.getInt("w"), o.getInt("h")
                    )
                }
            }
        }.getOrNull()
        items.addAll(saved ?: defaultItems())

        val savedPinned = runCatching {
            prefs.getString("pinned_tb", null)?.let { j ->
                val a = JSONArray(j)
                (0 until a.length()).mapNotNull { idx ->
                    val pkg = a.optString(idx)
                    if (appMap.containsKey(pkg)) pkg else null
                }
            }
        }.getOrNull()
        pinnedTaskbar.addAll(savedPinned ?: defaultPinnedTaskbar())

        val savedTiles = runCatching {
            prefs.getString("quick_tiles", null)?.let { j ->
                val a = JSONArray(j)
                (0 until a.length()).mapNotNull { idx ->
                    a.optString(idx).takeIf { it.isNotBlank() }
                }
            }
        }.getOrNull()
        quickTiles.addAll(if (!savedTiles.isNullOrEmpty()) savedTiles else defQuickTiles)

        runCatching {
            prefs.getString("hidden_apps", null)?.let { j ->
                val a = JSONArray(j)
                for (i in 0 until a.length()) {
                    val pkg = a.optString(i)
                    if (pkg.isNotBlank()) hiddenApps.add(pkg)
                }
            }
        }
    }
}
