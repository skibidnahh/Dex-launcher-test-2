package com.example.dexlauncher

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import org.json.JSONArray
import org.json.JSONObject

/** Toàn bộ trạng thái + lưu trữ (SharedPreferences, JSON). Mỗi công tắc/thanh trượt = 1 key. */
class DexViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("dex", Context.MODE_PRIVATE)
    val apps: List<AppInfo> = InstalledApps.load(app)
    private val appMap = apps.associateBy { it.pkg }
    fun app(id: String): AppInfo? = appMap[id]

    val items = mutableStateListOf<DeskItem>()
    val flags = mutableStateMapOf<String, Boolean>()   // công tắc bật/tắt
    val ints = mutableStateMapOf<String, Int>()         // thanh trượt 0..100, kiểu đồng hồ, màu...
    val strs = mutableStateMapOf<String, String>()      // lựa chọn dạng radio
    var dexOn by mutableStateOf(true)
    var screen by mutableStateOf(Screen.LOCK)

    private val defFlags = mapOf(
        "badge" to true, "audio" to true, "drawerBtn" to true, "pinned" to true, "recents" to true,
        "autohide" to false, "lockbar" to true, "kbd" to false, "cap" to true, "rep" to true,
        "short" to true, "tap" to true, "nat" to false, "swap" to false, "trail" to false,
        "qs_vib" to true, "qs_data" to true, "qs_dark" to true, "qs_rec" to false, "qs_mir" to false,
        "clock_wx" to true, "clock_dt" to true
    )
    private val defInts = mapOf("vol" to 40, "fs" to 45, "zm" to 55, "ps" to 50, "ss" to 40,
        "clock_style" to 0, "clock_wt" to 500, "clock_col" to 0)
    private val defStrs = mapOf("res" to "FHD", "to" to "10 minutes")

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
    fun removeItem(id: String) { items.removeAll { it.id == id }; save() }
    fun resetLayout() { items.clear(); items.addAll(defaultItems()); save() }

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

    private fun save() {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject().put("id", it.id).put("t", it.type.name)
                .put("c", it.c).put("r", it.r).put("w", it.w).put("h", it.h))
        }
        val f = JSONObject().also { o -> flags.forEach { (k, v) -> o.put(k, v) } }
        val n = JSONObject().also { o -> ints.forEach { (k, v) -> o.put(k, v) } }
        val s = JSONObject().also { o -> strs.forEach { (k, v) -> o.put(k, v) } }
        prefs.edit().putString("items", arr.toString()).putString("flags", f.toString())
            .putString("ints", n.toString()).putString("strs", s.toString())
            .putBoolean("dex", dexOn).apply()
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
                    DeskItem(o.getString("id"), ItemType.valueOf(o.getString("t")),
                        o.getInt("c"), o.getInt("r"), o.getInt("w"), o.getInt("h"))
                }
            }
        }.getOrNull()
        items.addAll(saved ?: defaultItems())
    }
}
