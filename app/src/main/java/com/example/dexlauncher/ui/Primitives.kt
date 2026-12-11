package com.example.dexlauncher.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.dexlauncher.AppInfo
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/* ───────── 1) CÔNG TẮC BẬT/TẮT (copy riêng được) ───────── */
@Composable
fun DexToggle(
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onColor: Color = Color(0xFF7BA3F7)
) {
    val x by animateDpAsState(if (checked) 18.dp else 3.dp, label = "knob")
    val bg by animateColorAsState(if (checked) onColor else Color(0xFF3C4250), label = "bg")
    Box(
        modifier.size(38.dp, 23.dp).clip(RoundedCornerShape(12.dp)).background(bg)
            .clickable { onChange(!checked) }
    ) {
        Box(
            Modifier.offset(x, 3.dp).size(17.dp).clip(CircleShape)
                .background(if (checked) Color.White else Color(0xFF9AA0AD))
        )
    }
}

/* ───────── 2) CÔNG TẮC KÉO QUA LẠI (DeX on/off) – kéo hoặc chạm ───────── */
@Composable
fun DragSwitch(checked: Boolean, onChange: (Boolean) -> Unit, label: String, modifier: Modifier = Modifier) {
    val knob = 41.dp
    BoxWithConstraints(modifier.height(49.dp).clip(CircleShape).background(Color(0x1FFFFFFF))) {
        val travel = with(LocalDensity.current) { (maxWidth - knob - 8.dp).toPx() }
        var drag by remember { mutableFloatStateOf(0f) }
        var dragging by remember { mutableStateOf(false) }
        val base = if (checked) travel else 0f
        val target = (base + drag).coerceIn(0f, travel)
        val pos by animateFloatAsState(target, if (dragging) snap() else spring(), label = "pos")
        Text(label, Modifier.align(Alignment.CenterStart).padding(start = 14.dp), color = Color.White, fontSize = 12.sp)
        Box(
            Modifier
                .offset { IntOffset(pos.roundToInt() + 4.dp.roundToPx(), 4.dp.roundToPx()) }
                .size(knob).clip(CircleShape)
                .background(if (checked) Color(0xFFC2B2F6) else Color(0x66FFFFFF))
                .pointerInput(checked) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = {
                            dragging = false
                            val on = (base + drag) > travel / 2
                            drag = 0f
                            if (on != checked) onChange(on)
                        },
                        onDragCancel = { dragging = false; drag = 0f }
                    ) { change, amount -> change.consume(); drag += amount }
                }
                .pointerInput(checked) { detectTapGestures { onChange(!checked) } },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Computer, null, tint = if (checked) Color(0xFF2B2358) else Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

/* ───────── 3) ICON APP (icon thật, hoặc chữ cái nếu không có) ───────── */
@Composable
fun AppTile(app: AppInfo, size: Dp = 42.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.28f)), contentAlignment = Alignment.Center) {
        if (app.icon != null) {
            Image(app.icon, app.label, Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().background(Color.hsv((app.label.hashCode().mod(360)).toFloat(), 0.5f, 0.6f)))
            Text(app.label.take(2), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp)
        }
    }
}

@Composable
fun AppIconCell(
    app: AppInfo,
    modifier: Modifier = Modifier,
    iconSize: Dp = 42.dp,
    showLabel: Boolean = true,
    labelSize: TextUnit = 11.sp
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        AppTile(app, iconSize)
        if (showLabel) {
            Spacer(Modifier.height(5.dp))
            Text(
                app.label,
                color = Color.White,
                fontSize = labelSize,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/* ───────── 4) MENU THAO TÁC NHANH KIỂU POPOVER (giống Ảnh 8221) ───────── */
data class QuickActionItem(
    val label: String,
    val icon: ImageVector,
    val isDestructive: Boolean = false,
    val separatorBefore: Boolean = false,
    val onClick: () -> Unit
)

@Composable
fun QuickActionPopover(
    actions: List<QuickActionItem>,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .width(232.dp)
            .pointerInput(Unit) { detectTapGestures { } },
        shape = RoundedCornerShape(16.dp),
        color = Color(0xF5F4F6FA),
        shadowElevation = 20.dp,
        border = BorderStroke(0.5.dp, Color(0x28000000))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            actions.forEachIndexed { idx, action ->
                if (idx > 0) {
                    if (action.separatorBefore) {
                        Box(Modifier.fillMaxWidth().height(6.dp).background(Color(0x12000000)))
                    } else {
                        HorizontalDivider(color = Color(0x1A000000), thickness = 0.6.dp)
                    }
                }
                val tint = if (action.isDestructive) Color(0xFFE53935) else Color(0xFF141820)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { action.onClick() }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = action.label,
                        color = tint,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(10.dp))
                    Icon(
                        imageVector = action.icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/* ───────── 5) HÌNH NỀN ẢNH & VIDEO LẶP LẠI VÔ TẬN ───────── */
internal fun copyUriToInternalFile(
    context: Context,
    uri: Uri,
    folderName: String,
    fileName: String
): File? {
    return try {
        val dir = File(context.filesDir, folderName)
        if (!dir.exists()) dir.mkdirs()
        val dest = File(dir, fileName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { out -> input.copyTo(out) }
        } ?: return null
        dest
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun rememberBitmapFromFile(path: String): ImageBitmap? {
    return remember(path) {
        if (path.isBlank()) null
        else runCatching {
            val file = File(path)
            if (!file.exists()) return@runCatching null
            val opts = BitmapFactory.Options().apply { inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888 }
            BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
        }.getOrNull()
    }
}

@Composable
fun LoopingVideoWallpaper(videoPath: String, modifier: Modifier = Modifier) {
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(videoPath) {
        onDispose {
            runCatching {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            }
            mediaPlayer = null
        }
    }

    fun applyCenterCrop(tv: TextureView, vw: Int, vh: Int) {
        val viewW = tv.width.toFloat()
        val viewH = tv.height.toFloat()
        if (viewW <= 0f || viewH <= 0f || vw <= 0 || vh <= 0) return
        val scaleX = vw / viewW
        val scaleY = vh / viewH
        val maxScale = maxOf(scaleX, scaleY)
        val newScaleX = scaleX / maxScale
        val newScaleY = scaleY / maxScale
        // Center-crop: scale up so short axis fills completely
        val cropScaleX = if (viewW / viewH > vw.toFloat() / vh.toFloat()) 1f else (vw.toFloat() / vh.toFloat()) / (viewW / viewH)
        val cropScaleY = if (viewW / viewH > vw.toFloat() / vh.toFloat()) (viewW / viewH) / (vw.toFloat() / vh.toFloat()) else 1f
        val matrix = Matrix()
        matrix.setScale(cropScaleX, cropScaleY, viewW / 2f, viewH / 2f)
        if (newScaleX >= 0f && newScaleY >= 0f) {
            tv.setTransform(matrix)
        }
    }

    key(videoPath) {
        AndroidView(
            modifier = modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        private var videoW = 0
                        private var videoH = 0

                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                            runCatching {
                                mediaPlayer?.release()
                                val mp = MediaPlayer()
                                mp.setDataSource(videoPath)
                                mp.setSurface(Surface(st))
                                mp.isLooping = true
                                mp.setVolume(0f, 0f)
                                mp.setOnVideoSizeChangedListener { _, w, h ->
                                    videoW = w
                                    videoH = h
                                    applyCenterCrop(this@apply, w, h)
                                }
                                mp.setOnPreparedListener { player ->
                                    player.isLooping = true
                                    player.start()
                                }
                                mp.setOnCompletionListener { player ->
                                    runCatching {
                                        player.seekTo(0)
                                        player.start()
                                    }
                                }
                                mp.prepareAsync()
                                mediaPlayer = mp
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                            applyCenterCrop(this@apply, videoW, videoH)
                        }

                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            runCatching {
                                mediaPlayer?.stop()
                                mediaPlayer?.release()
                            }
                            mediaPlayer = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                    }
                }
            }
        )
    }
}

@Composable
fun DesktopWallpaper(
    modifier: Modifier = Modifier,
    wallpaperPath: String = "",
    wallpaperType: String = "preset",
    preset: Int = 0
) {
    if (wallpaperType == "video" && wallpaperPath.isNotBlank() && File(wallpaperPath).exists()) {
        LoopingVideoWallpaper(videoPath = wallpaperPath, modifier = modifier)
        return
    }
    val bmp = if (wallpaperType == "image") rememberBitmapFromFile(wallpaperPath) else null
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.fillMaxSize()
        )
        return
    }
    Canvas(modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        when (preset) {
            1 -> {
                drawRect(Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF1E3A5F), Color(0xFF2D6A8F))))
                val wedge = Path().apply { moveTo(0f, h * 0.42f); lineTo(w * 0.55f, 0f); lineTo(w, h * 0.36f); lineTo(w, h); lineTo(0f, h); close() }
                drawPath(wedge, Color(0x4038BDF8))
            }
            2 -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF1D1030), Color(0xFF3E2060), Color(0xFF15192B))))
                val arc = Path().apply { moveTo(w * 0.3f, 0f); lineTo(w, 0f); lineTo(w, h * 0.85f); lineTo(w * 0.55f, h); close() }
                drawPath(arc, Color(0x44A855F7))
            }
            else -> {
                drawRect(Brush.horizontalGradient(listOf(Color(0xFF7479C2), Color(0xFF8DB5A5), Color(0xFF6B7EB6))))
                val navy = Path().apply { moveTo(0f, h * 0.315f); lineTo(w * 0.396f, h * 0.315f); lineTo(w * 0.633f, h); lineTo(0f, h); close() }
                drawPath(navy, Brush.horizontalGradient(listOf(Color(0xFF1B1950), Color(0xFF242C74), Color(0xFF5F7AAA)), 0f, w * 0.633f))
                val band = Path().apply { moveTo(w * 0.859f, 0f); lineTo(w, 0f); lineTo(w, h); lineTo(w * 0.633f, h); close() }
                drawPath(band, Color(0xD94A5A98))
            }
        }
    }
}

@Composable
fun LockWallpaper(
    modifier: Modifier = Modifier,
    wallpaperPath: String = "",
    wallpaperType: String = "preset",
    preset: Int = 0
) {
    if (wallpaperType == "video" && wallpaperPath.isNotBlank() && File(wallpaperPath).exists()) {
        LoopingVideoWallpaper(videoPath = wallpaperPath, modifier = modifier)
        return
    }
    val bmp = if (wallpaperType == "image") rememberBitmapFromFile(wallpaperPath) else null
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.fillMaxSize()
        )
        return
    }
    val dots = remember { List(60) { Offset((0.12f + Math.random().toFloat() * 0.55f), (0.2f + Math.random().toFloat() * 0.6f)) } }
    Canvas(modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        val colors = when (preset) {
            1 -> listOf(Color(0xFF243B55), Color(0xFF141E30), Color(0xFF0A0F18))
            2 -> listOf(Color(0xFF42275A), Color(0xFF2A183B), Color(0xFF120B1C))
            else -> listOf(Color(0xFF4C4A55), Color(0xFF1B1923), Color(0xFF0C0A12))
        }
        drawRect(Brush.linearGradient(colors, Offset(0f, 0f), Offset(w * 0.6f, h)))
        val wedge = Path().apply { moveTo(0f, h * 0.45f); lineTo(w * 0.6f, 0f); lineTo(w, h * 0.3f); lineTo(w, h * 0.75f); lineTo(w * 0.35f, h * 0.75f); close() }
        drawPath(wedge, Brush.verticalGradient(listOf(Color(0x4D8A8780), Color.Transparent)))
        dots.forEach { drawCircle(Color(0x66FFFFFF), 1.5f, Offset(it.x * w, it.y * h)) }
    }
}
