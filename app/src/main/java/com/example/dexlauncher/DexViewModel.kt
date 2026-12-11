package com.example.dexlauncher

import android.app.Application
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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

/** Toàn bộ trạng thái + lưu trữ (SharedPreferences, JSON với debounce). */
class DexViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("dex", Context.MODE_PRIVATE)
    val appWidgetHost: AppWidgetHost = AppWidgetHost(app.applicationContext, WidgetHostHelper.HOST_ID)
    val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(app.applicationContext)
    var pendingWidgetPlacement by mutableStateOf<PendingWidgetPlacement?>(null)

    val apps = mutableStateListOf<AppInfo>()
    private val appMap = HashMap<String, AppInfo>()
    fun app(id: String): AppInfo? = appMap[id]

    val items = mutableStateListOf<DeskItem>()
    val pinnedTaskbar = mutableStateListOf<String>()
    val hiddenApps = mutableStateListOf<String>()
    val quickTiles = mutableStateListOf<String>()
    val quickSections = mutableStateListOf<String>()
    val customIcons = mutableStateMapOf<String, String>() // pkg -> đường dẫn PNG 192px
    val flags = mutableStateMapOf<String, Boolean>()
    val ints = mutableStateMapOf<String, Int>()
    val strs = mutableStateMapOf<String, String>()

    var dexOn by mutableStateOf(true)
    // Không bao giờ lưu screen vào prefs; luôn khởi động vào màn hình khoá LOCK
    var screen by mutableStateOf(Screen.LOCK)
    var editReturnScreen by mutableStateOf(Screen.LOCK)
    var pendingLockOnResume by mutableStateOf(false)
    var isLauncherForeground by mutableStateOf(false)
    var isScreenActive by mutableStateOf(true)
    var overlayEventSignal by mutableIntStateOf(0)

    private var saveJob: Job? = null

    private val defFlags = mapOf(
        "badge" to true, "audio" to true, "drawerBtn" to true, "pinned" to true, "recents" to true,
        "autohide" to false, "lockbar" to false, "kbd" to false, "cap" to true, "rep" to true,
        "short" to true, "tap" to true, "nat" to false, "swap" to false, "trail" to false,
        "qs_vib" to true, "qs_data" to true, "qs_dark" to true, "qs_rec" to false, "qs_mir" to false,
        "qs_rot" to false,
        "qs_show_wifi" to true, "qs_show_tiles" to true, "qs_show_sliders" to true, "qs_show_media" to true,
        "clock_wx" to false, "clock_dt" to true, "lock_hint" to true,
        "launch_freeform" to true, "show_labels" to true
    )
    private val defInts = mapOf(
        "vol" to 40, "fs" to 45, "zm" to 50, "ps" to 50, "ss" to 40,
        "clock_style" to 0, "clock_wt" to 500, "clock_col" to 0,
        "clock_scale" to 100, "clock_ox" to 500, "clock_oy" to 220,
        "target_display" to 0, "icon_size" to 42, "desk_label_sp" to 11,
        "wallpaper_preset" to 0, "lock_wallpaper_preset" to 0
    )
    private val defStrs = mapOf(
        "res" to "FHD",
        "to" to "Never",
        "clock_font_path" to "",
        "desk_wp_uri" to "",
        "desk_wp_type" to "preset",
        "lock_wp_uri" to "",
        "lock_wp_type" to "preset"
    )
    private val defQuickTiles = listOf(
        "qs_flash", "qs_rot", "qs_dnd", "qs_vib", "qs_saver", "qs_lock", "qs_freeform", "qs_settings"
    )
    private val defQuickSections = listOf("wifi_bt", "tiles", "sliders", "media")

    init {
        reloadAppList()
        load()
    }

    private fun reloadAppList() {
        val loaded = InstalledApps.load(getApplication())
        apps.clear()
        apps.addAll(loaded)
        appMap.clear()
        loaded.forEach { appMap[it.pkg] = it }
    }

    fun refreshInstalledApps(removedPackage: String? = null) {
        reloadAppList()
        var changed = false
        if (!removedPackage.isNullOrBlank()) {
            if (items.removeAll { it.type == ItemType.APP && it.id == removedPackage }) changed = true
            if (pinnedTaskbar.removeAll { it == removedPackage }) changed = true
            if (hiddenApps.removeAll { it == removedPackage }) changed = true
            customIcons.remove(removedPackage)?.let { path ->
                CustomIconHelper.deleteIconFile(path)
                changed = true
            }
        } else {
            if (items.removeAll { it.type == ItemType.APP && !appMap.containsKey(it.id) }) changed = true
            if (pinnedTaskbar.removeAll { !appMap.containsKey(it) }) changed = true
        }
        // Dọn widget của app đã gỡ
        val deadWidgets = items.filter { it.id.startsWith("aw:") }.filter { item ->
            val awId = item.id.removePrefix("aw:").toIntOrNull()
            awId == null || runCatching { appWidgetManager.getAppWidgetInfo(awId) }.getOrNull() == null
        }
        if (deadWidgets.isNotEmpty()) {
            deadWidgets.forEach { item ->
                item.id.removePrefix("aw:").toIntOrNull()?.let { awId ->
                    runCatching { appWidgetHost.deleteAppWidgetId(awId) }
                }
            }
            items.removeAll(deadWidgets.toSet())
            changed = true
        }
        if (changed) scheduleSave()
    }

    // ---- API dùng trong UI -------------------------------------------------
    fun flag(k: String) = flags[k] ?: false
    fun toggle(k: String) { flags[k] = !flag(k); scheduleSave() }
    fun setFlag(k: String, v: Boolean) {
        flags[k] = v
        scheduleSave()
        overlayEventSignal++
    }
    fun int(k: String) = ints[k] ?: 0
    fun setInt(k: String, v: Int, saveNow: Boolean = true) {
        ints[k] = v
        if (saveNow) scheduleSave()
    }
    fun str(k: String) = strs[k] ?: ""
    fun setStr(k: String, v: String) { strs[k] = v; scheduleSave() }

    fun switchDex(v: Boolean) {
        dexOn = v
        scheduleSave()
        overlayEventSignal++
    }

    fun openLockEditor(fromScreen: Screen) {
        editReturnScreen = fromScreen
        screen = Screen.EDIT
        overlayEventSignal++
    }

    fun lockNow() {
        screen = Screen.LOCK
        pendingLockOnResume = true
        isScreenActive = false
        overlayEventSignal++
    }

    fun moveItem(id: String, c: Int, r: Int) {
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0) { items[i] = items[i].copy(c = c, r = r); scheduleSave() }
    }

    fun setItemScale(id: String, scale: Float) {
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0) {
            items[i] = items[i].copy(scale = scale.coerceIn(0.6f, 2.2f))
            scheduleSave()
        }
    }

    fun addApp(pkg: String, c: Int, r: Int) {
        val i = items.indexOfFirst { it.id == pkg }
        if (i >= 0) items[i] = items[i].copy(c = c, r = r) else items.add(DeskItem(pkg, ItemType.APP, c, r))
        scheduleSave()
    }

    fun addWidget(id: String, c: Int, r: Int, w: Int, h: Int) {
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0) items[i] = items[i].copy(c = c, r = r, w = w, h = h)
        else items.add(DeskItem(id, ItemType.WIDGET, c, r, w, h))
        scheduleSave()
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
        scheduleSave()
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
        scheduleSave()
        return true
    }

    fun updateWidgetBounds(id: String, newC: Int, newR: Int, newW: Int, newH: Int): Boolean {
        val idx = items.indexOfFirst { it.id == id }
        if (idx < 0) return false
        if (!isRegionFree(items, id, newC, newR, newW, newH)) return false
        items[idx] = items[idx].copy(c = newC, r = newR, w = newW, h = newH)
        scheduleSave()
        return true
    }

    fun removeItem(id: String) {
        if (id.startsWith("aw:")) {
            id.removePrefix("aw:").toIntOrNull()?.let { awId ->
                runCatching { appWidgetHost.deleteAppWidgetId(awId) }
            }
        }
        items.removeAll { it.id == id }
        scheduleSave()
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
        scheduleSave()
    }

    // ---- Custom Icons ------------------------------------------------------
    fun setCustomIconFromUri(pkg: String, uri: Uri): Boolean {
        val path = CustomIconHelper.saveCustomIconFromUri(getApplication(), pkg, uri) ?: return false
        customIcons[pkg] = path
        scheduleSave()
        return true
    }

    fun clearCustomIcon(pkg: String) {
        customIcons.remove(pkg)?.let { CustomIconHelper.deleteIconFile(it) }
        scheduleSave()
    }

    fun clearAllCustomIcons() {
        customIcons.values.toList().forEach { CustomIconHelper.deleteIconFile(it) }
        customIcons.clear()
        scheduleSave()
    }

    // ---- Taskbar & Hidden Apps --------------------------------------------
    fun isPinnedTaskbar(pkg: String): Boolean = pinnedTaskbar.contains(pkg)
    fun pinToTaskbar(pkg: String) {
        if (!pinnedTaskbar.contains(pkg)) {
            pinnedTaskbar.add(pkg)
            scheduleSave()
        }
    }
    fun unpinFromTaskbar(pkg: String) {
        if (pinnedTaskbar.remove(pkg)) {
            scheduleSave()
        }
    }

    fun isHidden(pkg: String): Boolean = hiddenApps.contains(pkg)
    fun toggleHiddenApp(pkg: String) {
        if (hiddenApps.contains(pkg)) hiddenApps.remove(pkg) else hiddenApps.add(pkg)
        scheduleSave()
    }

    // ---- Quick Panel Tiles & Sections -------------------------------------
    fun addQuickTile(key: String) {
        if (!quickTiles.contains(key)) {
            quickTiles.add(key)
            scheduleSave()
        }
    }

    fun removeQuickTile(key: String) {
        if (quickTiles.remove(key)) {
            scheduleSave()
        }
    }

    fun moveQuickTile(key: String, delta: Int) {
        val idx = quickTiles.indexOf(key)
        val target = idx + delta
        if (idx >= 0 && target in 0 until quickTiles.size) {
            quickTiles.removeAt(idx)
            quickTiles.add(target, key)
            scheduleSave()
        }
    }

    fun swapQuickTiles(fromKey: String, toKey: String) {
        val fromIdx = quickTiles.indexOf(fromKey)
        val toIdx = quickTiles.indexOf(toKey)
        if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
            val item = quickTiles.removeAt(fromIdx)
            quickTiles.add(toIdx, item)
            scheduleSave()
        }
    }

    fun moveQuickSection(key: String, delta: Int) {
        val idx = quickSections.indexOf(key)
        val target = idx + delta
        if (idx >= 0 && target in 0 until quickSections.size) {
            quickSections.removeAt(idx)
            quickSections.add(target, key)
            scheduleSave()
        }
    }

    fun resetQuickPanel() {
        quickTiles.clear()
        quickTiles.addAll(defQuickTiles)
        quickSections.clear()
        quickSections.addAll(defQuickSections)
        flags["qs_show_wifi"] = true
        flags["qs_show_tiles"] = true
        flags["qs_show_sliders"] = true
        flags["qs_show_media"] = true
        scheduleSave()
    }

    // ---- Lưu / Đọc có Debounce 400ms --------------------------------------
    fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(400L)
            writePrefsSync()
        }
    }

    fun flushSave() {
        saveJob?.cancel()
        saveJob = null
        writePrefsSync()
    }

    private fun writePrefsSync() {
        runCatching {
            val arr = JSONArray()
            items.forEach {
                arr.put(
                    JSONObject().put("id", it.id).put("t", it.type.name)
                        .put("c", it.c).put("r", it.r).put("w", it.w).put("h", it.h)
                        .put("s", it.scale.toDouble())
                )
            }
            val tbArr = JSONArray().also { a -> pinnedTaskbar.forEach { a.put(it) } }
            val hdArr = JSONArray().also { a -> hiddenApps.forEach { a.put(it) } }
            val qsArr = JSONArray().also { a -> quickTiles.forEach { a.put(it) } }
            val secArr = JSONArray().also { a -> quickSections.forEach { a.put(it) } }
            val ciObj = JSONObject().also { o -> customIcons.forEach { (k, v) -> o.put(k, v) } }
            val f = JSONObject().also { o -> flags.forEach { (k, v) -> o.put(k, v) } }
            val n = JSONObject().also { o -> ints.forEach { (k, v) -> o.put(k, v) } }
            val s = JSONObject().also { o -> strs.forEach { (k, v) -> o.put(k, v) } }
            prefs.edit()
                .putString("items", arr.toString())
                .putString("pinned_tb", tbArr.toString())
                .putString("hidden_apps", hdArr.toString())
                .putString("quick_tiles", qsArr.toString())
                .putString("quick_sections", secArr.toString())
                .putString("custom_icons", ciObj.toString())
                .putString("flags", f.toString())
                .putString("ints", n.toString())
                .putString("strs", s.toString())
                .putBoolean("dex", dexOn)
                .apply()
        }
    }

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

    private fun load() {
        flags.putAll(defFlags); ints.putAll(defInts); strs.putAll(defStrs)
        runCatching {
            prefs.getString("flags", null)?.let { j ->
                JSONObject(j).let { o -> o.keys().forEach { k -> flags[k] = o.getBoolean(k) } }
            }
            prefs.getString("ints", null)?.let { j ->
                JSONObject(j).let { o -> o.keys().forEach { k -> ints[k] = o.getInt(k) } }
            }
            prefs.getString("strs", null)?.let { j ->
                JSONObject(j).let { o -> o.keys().forEach { k -> strs[k] = o.getString(k) } }
            }
        }
        dexOn = runCatching { prefs.getBoolean("dex", true) }.getOrDefault(true)

        val saved = runCatching {
            prefs.getString("items", null)?.let { j ->
                val a = JSONArray(j)
                (0 until a.length()).mapNotNull { idx ->
                    val o = a.getJSONObject(idx)
                    val id = o.getString("id")
                    val type = ItemType.valueOf(o.getString("t"))
                    if (type == ItemType.APP && !appMap.containsKey(id)) return@mapNotNull null
                    DeskItem(
                        id = id,
                        type = type,
                        c = o.getInt("c").coerceIn(0, GridSpec.COLS - 1),
                        r = o.getInt("r").coerceIn(0, GridSpec.ROWS - 1),
                        w = o.optInt("w", 1).coerceIn(1, GridSpec.COLS),
                        h = o.optInt("h", 1).coerceIn(1, GridSpec.ROWS),
                        scale = o.optDouble("s", 1.0).toFloat().coerceIn(0.6f, 2.2f)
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

        val savedSections = runCatching {
            prefs.getString("quick_sections", null)?.let { j ->
                val a = JSONArray(j)
                (0 until a.length()).mapNotNull { idx ->
                    a.optString(idx).takeIf { it in defQuickSections }
                }.distinct()
            }
        }.getOrNull()
        val finalSections = if (!savedSections.isNullOrEmpty()) savedSections.toMutableList() else defQuickSections.toMutableList()
        defQuickSections.forEach { if (!finalSections.contains(it)) finalSections.add(it) }
        quickSections.addAll(finalSections)

        runCatching {
            prefs.getString("hidden_apps", null)?.let { j ->
                val a = JSONArray(j)
                for (i in 0 until a.length()) {
                    val pkg = a.optString(i)
                    if (pkg.isNotBlank()) hiddenApps.add(pkg)
                }
            }
        }

        runCatching {
            prefs.getString("custom_icons", null)?.let { j ->
                val o = JSONObject(j)
                o.keys().forEach { pkg ->
                    val path = o.optString(pkg)
                    if (path.isNotBlank() && java.io.File(path).exists()) {
                        customIcons[pkg] = path
                    }
                }
            }
        }
    }

    override fun onCleared() {
        flushSave()
        super.onCleared()
        runCatching { appWidgetHost.stopListening() }
    }
}
