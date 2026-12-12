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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.dexlauncher.AppInfo
import com.example.dexlauncher.CustomIconHelper
import java.io.File
import java.io.FileOutputStream

/* ───────── 1) CÔNG TẮC BẬT/TẮT ───────── */
@Composable
fun DexToggle(
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onColor: Color = Color(0xFF7BA3F7)
) {
    val x by animateDpAsState(if (checked) 18.dp else 3.dp, label = "knob")
    val bg by animateColorAsState(
        when {
            !enabled -> Color(0xFF282D38)
            checked -> onColor
            else -> Color(0xFF3C4250)
        },
        label = "bg"
    )
    Box(
        modifier
            .size(38.dp, 23.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .then(if (enabled) Modifier.clickable { onChange(!checked) } else Modifier)
    ) {
        Box(
            Modifier
                .offset(x, 3.dp)
                .size(17.dp)
                .clip(CircleShape)
                .background(if (!enabled) Color(0xFF646B78) else if (checked) Color.White else Color(0xFF9AA0AD))
        )
    }
}

/* ───────── 2) ICON APP (ưu tiên: icon riêng > gói icon > icon hệ thống > chữ cái) ───────── */
@Composable
fun AppTile(
    app: AppInfo,
    size: Dp = 42.dp,
    customIconPath: String? = null,
    packIcon: ImageBitmap? = null
) {
    val customBmp = remember(customIconPath) { CustomIconHelper.loadBitmap(customIconPath) }
    val displayBmp = customBmp ?: packIcon ?: app.icon
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.28f)), contentAlignment = Alignment.Center) {
        if (displayBmp != null) {
            Image(displayBmp, app.label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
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
    labelSize: TextUnit = 11.sp,
    customIconPath: String? = null,
    packIcon: ImageBitmap? = null
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        AppTile(app, iconSize, customIconPath = customIconPath, packIcon = packIcon)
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

/* ───────── 3) MENU THAO TÁC NHANH KIỂU POPOVER ───────── */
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
            .width(236.dp)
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
                        fontSize = 13.5.sp,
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

/* ───────── 4) HÌNH NỀN ẢNH & VIDEO LẶP LẠI ĐỒNG BỘ LIFECYCLE ───────── */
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
fun LoopingVideoWallpaper(
    videoPath: String,
    isActive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var lifecycleResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> lifecycleResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> lifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var mediaPlayer by remember(videoPath) { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember(videoPath) { mutableStateOf(false) }
    val shouldPlay = isActive && lifecycleResumed
    val latestShouldPlay by rememberUpdatedState(shouldPlay)

    LaunchedEffect(videoPath, shouldPlay, isPrepared) {
        val mp = mediaPlayer ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        runCatching {
            if (shouldPlay && !mp.isPlaying) {
                mp.start()
            } else if (!shouldPlay && mp.isPlaying) {
                mp.pause()
            }
        }
    }

    fun applyCenterCrop(tv: TextureView, vw: Int, vh: Int) {
        val viewW = tv.width.toFloat()
        val viewH = tv.height.toFloat()
        if (viewW <= 0f || viewH <= 0f || vw <= 0 || vh <= 0) return
        val viewRatio = viewW / viewH
        val videoRatio = vw.toFloat() / vh.toFloat()
        val cropScaleX = if (viewRatio > videoRatio) 1f else videoRatio / viewRatio
        val cropScaleY = if (viewRatio > videoRatio) viewRatio / videoRatio else 1f
        val matrix = Matrix()
        matrix.setScale(cropScaleX, cropScaleY, viewW / 2f, viewH / 2f)
        tv.setTransform(matrix)
    }

    key(videoPath) {
        AndroidView(
            modifier = modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        private var videoW = 0
                        private var videoH = 0
                        private var surface: Surface? = null

                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                            runCatching {
                                isPrepared = false
                                mediaPlayer?.release()
                                val surf = Surface(st)
                                surface = surf
                                val mp = MediaPlayer()
                                mp.setDataSource(videoPath)
                                mp.setSurface(surf)
                                mp.isLooping = true
                                mp.setVolume(0f, 0f)
                                mp.setOnVideoSizeChangedListener { _, w, h ->
                                    videoW = w
                                    videoH = h
                                    applyCenterCrop(this@apply, w, h)
                                }
                                mp.setOnPreparedListener { player ->
                                    isPrepared = true
                                    player.isLooping = true
                                    if (latestShouldPlay) {
                                        runCatching { player.start() }
                                    }
                                }
                                mp.setOnCompletionListener { player ->
                                    if (latestShouldPlay) {
                                        runCatching {
                                            player.seekTo(0)
                                            player.start()
                                        }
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
                            isPrepared = false
                            runCatching {
                                mediaPlayer?.stop()
                                mediaPlayer?.release()
                            }
                            mediaPlayer = null
                            runCatching { surface?.release() }
                            surface = null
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
    preset: Int = 0,
    isActive: Boolean = true
) {
    if (wallpaperType == "video" && wallpaperPath.isNotBlank() && File(wallpaperPath).exists()) {
        LoopingVideoWallpaper(videoPath = wallpaperPath, isActive = isActive, modifier = modifier)
        return
    }
    val bmp = if (wallpaperType == "image" || (wallpaperType == "preset" && wallpaperPath.isNotBlank())) {
        rememberBitmapFromFile(wallpaperPath)
    } else null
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
    preset: Int = 0,
    isActive: Boolean = true
) {
    if (wallpaperType == "video" && wallpaperPath.isNotBlank() && File(wallpaperPath).exists()) {
        LoopingVideoWallpaper(videoPath = wallpaperPath, isActive = isActive, modifier = modifier)
        return
    }
    val bmp = if (wallpaperType == "image" || (wallpaperType == "preset" && wallpaperPath.isNotBlank())) {
        rememberBitmapFromFile(wallpaperPath)
    } else null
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
