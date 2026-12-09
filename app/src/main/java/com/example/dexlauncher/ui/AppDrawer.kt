package com.example.dexlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dexlauncher.*

/**
 * App drawer 8 cột + tìm kiếm.
 *  - chạm = mở app
 *  - NHẤN GIỮ rồi kéo = kéo icon ra desktop (để cuộn dọc vẫn mượt)
 */
@Composable
fun AppDrawer(
    vm: DexViewModel,
    dimmed: Boolean,
    onOpen: (String) -> Unit,
    onGhost: (Ghost?) -> Unit,
    modifier: Modifier = Modifier
) {
    var q by remember { mutableStateOf("") }
    val list = remember(q, vm.apps) { vm.apps.filter { it.label.contains(q, ignoreCase = true) } }
    Column(
        modifier.alpha(if (dimmed) 0.22f else 1f)
            .clip(RoundedCornerShape(27.dp))
            .background(Color(0xE64A4A60))
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(20.dp)
    ) {
        LazyVerticalGrid(GridCells.Fixed(8), Modifier.weight(1f)) {
            items(list, key = { it.pkg }) { app -> DrawerIcon(app, { onOpen(app.pkg) }, onGhost) }
        }
        Spacer(Modifier.height(12.dp))
        BasicTextField(
            q, { q = it }, singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
            modifier = Modifier.fillMaxWidth().height(42.dp).clip(CircleShape)
                .background(Color(0x24FFFFFF)).padding(horizontal = 20.dp, vertical = 12.dp),
            decorationBox = { inner ->
                if (q.isEmpty()) Text("Search", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                inner()
            }
        )
    }
}

@Composable
private fun DrawerIcon(app: AppInfo, onOpen: () -> Unit, onGhost: (Ghost?) -> Unit) {
    var topLeft by remember { mutableStateOf(Offset.Zero) }
    var ghost by remember { mutableStateOf<Ghost?>(null) }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 4.dp)
            .onGloballyPositioned { topLeft = it.positionInRoot() }
            .pointerInput(app.pkg) { detectTapGestures(onTap = { onOpen() }) }
            .pointerInput(app.pkg) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { off -> val g = Ghost(app); g.pos = topLeft + off; ghost = g; onGhost(g) },
                    onDrag = { change, amount -> change.consume(); ghost?.let { it.pos = it.pos + amount } },
                    onDragEnd = { ghost?.released = true; ghost = null },
                    onDragCancel = { ghost = null; onGhost(null) }
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppTile(app, 36.dp)
        Spacer(Modifier.height(4.dp))
        Text(app.label, color = Color.White, fontSize = 9.sp, maxLines = 1)
    }
}
