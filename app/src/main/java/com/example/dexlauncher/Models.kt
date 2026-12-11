package com.example.dexlauncher

import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap

enum class ItemType { APP, WIDGET }
enum class Screen { LOCK, EDIT, DESKTOP }

/** Một ô trên desktop: c/r = cột/hàng (ô trên cùng bên trái), w/h = số ô chiếm, scale = tỉ lệ riêng từng icon. */
data class DeskItem(
    val id: String,
    val type: ItemType,
    val c: Int,
    val r: Int,
    val w: Int = 1,
    val h: Int = 1,
    val scale: Float = 1f
)

data class AppInfo(val pkg: String, val label: String, val icon: ImageBitmap?, val launch: Intent?)

object GridSpec { const val COLS = 14; const val ROWS = 7 }

/** Icon đang được kéo ra khỏi App drawer (toạ độ ngón tay theo cửa sổ). */
class Ghost(val app: AppInfo) {
    var pos by mutableStateOf(Offset.Zero)
    var released by mutableStateOf(false)
}

/**
 * Lưới VÔ HÌNH: tìm ô trống gần (targetC, targetR) nhất cho item `moving`.
 * Trả về null nếu desktop đã đầy.
 */
fun freeCell(items: List<DeskItem>, moving: DeskItem, targetC: Int, targetR: Int): Pair<Int, Int>? {
    val used = HashSet<Int>()
    for (o in items) {
        if (o.id == moving.id) continue
        for (i in 0 until o.w) for (j in 0 until o.h) used.add((o.c + i) * 100 + (o.r + j))
    }
    var best: Pair<Int, Int>? = null
    var bestD = Int.MAX_VALUE
    for (r in 0..GridSpec.ROWS - moving.h) for (c in 0..GridSpec.COLS - moving.w) {
        var ok = true
        loop@ for (i in 0 until moving.w) for (j in 0 until moving.h) {
            if (used.contains((c + i) * 100 + (r + j))) { ok = false; break@loop }
        }
        if (!ok) continue
        val d = (c - targetC) * (c - targetC) + (r - targetR) * (r - targetR)
        if (d < bestD) { bestD = d; best = c to r }
    }
    return best
}

/** Kiểm tra xem vùng (c, r, w, h) có trống hoàn toàn (trừ `ignoreId`) hay không. */
fun isRegionFree(items: List<DeskItem>, ignoreId: String, c: Int, r: Int, w: Int, h: Int): Boolean {
    if (c < 0 || r < 0 || w < 1 || h < 1 || c + w > GridSpec.COLS || r + h > GridSpec.ROWS) return false
    for (o in items) {
        if (o.id == ignoreId) continue
        val overlapX = c < o.c + o.w && c + w > o.c
        val overlapY = r < o.r + o.h && r + h > o.r
        if (overlapX && overlapY) return false
    }
    return true
}
