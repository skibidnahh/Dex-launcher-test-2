package com.example.dexlauncher.ui.standby

import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dexlauncher.data.repository.LauncherSettings
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val OneUiAccentBlue = Color(0xFF3E91FF)

internal fun formatOneUiVietnameseDate(timestamp: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
    val dayOfWeek = when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "T.2"
        Calendar.TUESDAY -> "T.3"
        Calendar.WEDNESDAY -> "T.4"
        Calendar.THURSDAY -> "T.5"
        Calendar.FRIDAY -> "T.6"
        Calendar.SATURDAY -> "T.7"
        else -> "CN"
    }
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val month = cal.get(Calendar.MONTH) + 1
    return "$dayOfWeek, $day tháng $month"
}

internal fun resolveClockFontFamily(fontName: String, fontPath: String): FontFamily {
    if (fontPath.isNotBlank()) {
        try {
            val file = File(fontPath)
            if (file.exists() && file.canRead()) {
                return FontFamily(Typeface.createFromFile(file))
            }
        } catch (_: Exception) {
        }
    }
    return when (fontName.lowercase()) {
        "serif" -> FontFamily.Serif
        "sansserif", "sans" -> FontFamily.SansSerif
        "monospace", "digital", "mono" -> FontFamily.Monospace
        "cursive", "script" -> FontFamily.Cursive
        else -> FontFamily.Default
    }
}

@Composable
fun StandbyClockView(
    settings: LauncherSettings,
    onClick: () -> Unit = {},
    isEditing: Boolean = false,
    onPositionChanged: ((Float, Float) -> Unit)? = null,
    onScaleChanged: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier,
    isThumbnail: Boolean = false
) {
    var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(isThumbnail) {
        while (true) {
            currentTime = System.currentTimeMillis()
            delay(if (isThumbnail) 15000L else 1000L)
        }
    }

    val cal = remember(currentTime) {
        Calendar.getInstance().apply { timeInMillis = currentTime }
    }

    val hourStr = remember(currentTime, settings.clockIs24H) {
        val pattern = if (settings.clockIs24H) "HH" else "hh"
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(currentTime))
    }

    val minuteStr = remember(currentTime) {
        SimpleDateFormat("mm", Locale.getDefault()).format(Date(currentTime))
    }

    val amPmStr = remember(currentTime, settings.clockIs24H) {
        if (!settings.clockIs24H) {
            SimpleDateFormat("a", Locale.getDefault()).format(Date(currentTime))
        } else ""
    }

    val timeStr = remember(currentTime, settings.clockIs24H) {
        if (settings.clockIs24H) "$hourStr:$minuteStr" else "$hourStr:$minuteStr $amPmStr"
    }

    val dateStr = remember(currentTime) {
        formatOneUiVietnameseDate(currentTime)
    }

    val customFontFamily = remember(settings.clockFontPath, settings.clockFont) {
        resolveClockFontFamily(settings.clockFont, settings.clockFontPath)
    }

    val shadow = remember(settings.clockShadow, isThumbnail) {
        if (settings.clockShadow && !isThumbnail) {
            Shadow(
                color = Color.Black.copy(alpha = 0.55f),
                offset = Offset(2f, 3f),
                blurRadius = 10f
            )
        } else {
            Shadow.None
        }
    }

    val isAutoGradient = settings.clockColorMode.equals("auto_gradient", ignoreCase = true)
    val autoGradientBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFFFFFF),
                Color(0xFFD6EEFF),
                Color(0xFFAAD8FF)
            )
        )
    }

    val baseClockColor = remember(settings.clockColor) { Color(settings.clockColor) }

    val (horizontalAlign, textAlign) = remember(settings.clockAlignment, isThumbnail) {
        if (isThumbnail) {
            Alignment.CenterHorizontally to TextAlign.Center
        } else {
            when (settings.clockAlignment.lowercase()) {
                "left", "start" -> Alignment.Start to TextAlign.Start
                "right", "end" -> Alignment.End to TextAlign.End
                else -> Alignment.CenterHorizontally to TextAlign.Center
            }
        }
    }

    if (isThumbnail) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            ClockContentBody(
                settings = settings,
                cal = cal,
                hourStr = hourStr,
                minuteStr = minuteStr,
                timeStr = timeStr,
                dateStr = dateStr,
                customFontFamily = customFontFamily,
                shadow = shadow,
                isAutoGradient = isAutoGradient,
                autoGradientBrush = autoGradientBrush,
                baseClockColor = baseClockColor,
                horizontalAlign = horizontalAlign,
                textAlign = textAlign,
                baseFontSizeSp = 19f,
                isThumbnail = true
            )
        }
        return
    }

    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp.toFloat()
    val screenHeightDp = configuration.screenHeightDp.toFloat()
    val minDimension = screenWidthDp.coerceAtMost(screenHeightDp)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val targetCenterX = (settings.clockOffsetX.coerceIn(0.05f, 0.95f) * containerWidthPx)
        val targetCenterY = (settings.clockOffsetY.coerceIn(0.05f, 0.95f) * containerHeightPx)

        var clockSize by remember { mutableStateOf(IntSize.Zero) }

        val responsiveBaseSp = (minDimension * 0.175f).coerceIn(44f, 132f)
        val scale = settings.clockScale.coerceIn(0.4f, 3.2f)
        val scaledBaseSp = responsiveBaseSp * scale

        // Đường gióng căn giữa One UI khi đang kéo
        if (isEditing) {
            val isCenterHoriz = abs(settings.clockOffsetX - 0.5f) < 0.02f
            val isCenterVert = abs(settings.clockOffsetY - 0.5f) < 0.02f
            if (isCenterHoriz) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.2.dp)
                        .align(Alignment.Center)
                        .background(OneUiAccentBlue.copy(alpha = 0.8f))
                )
            }
            if (isCenterVert) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.2.dp)
                        .align(Alignment.Center)
                        .background(OneUiAccentBlue.copy(alpha = 0.8f))
                )
            }
        }

        Box(
            modifier = Modifier
                .onSizeChanged { clockSize = it }
                .offset {
                    val rawX = (targetCenterX - clockSize.width / 2f).toInt()
                    val rawY = (targetCenterY - clockSize.height / 2f).toInt()
                    val maxX = (containerWidthPx - clockSize.width).toInt().coerceAtLeast(0)
                    val maxY = (containerHeightPx - clockSize.height).toInt().coerceAtLeast(0)
                    IntOffset(rawX.coerceIn(0, maxX), rawY.coerceIn(0, maxY))
                }
                .then(
                    if (isEditing && onPositionChanged != null) {
                        Modifier.pointerInput(containerWidthPx, containerHeightPx) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val newX = (settings.clockOffsetX + dragAmount.x / containerWidthPx).coerceIn(0.05f, 0.95f)
                                val newY = (settings.clockOffsetY + dragAmount.y / containerHeightPx).coerceIn(0.05f, 0.95f)
                                val snappedX = if (abs(newX - 0.5f) < 0.025f) 0.5f else newX
                                val snappedY = if (abs(newY - 0.5f) < 0.025f) 0.5f else newY
                                onPositionChanged(snappedX, snappedY)
                            }
                        }
                    } else {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onClick
                        )
                    }
                )
        ) {
            Box(
                modifier = Modifier.padding(if (isEditing) 18.dp else 8.dp)
            ) {
                ClockContentBody(
                    settings = settings,
                    cal = cal,
                    hourStr = hourStr,
                    minuteStr = minuteStr,
                    timeStr = timeStr,
                    dateStr = dateStr,
                    customFontFamily = customFontFamily,
                    shadow = shadow,
                    isAutoGradient = isAutoGradient,
                    autoGradientBrush = autoGradientBrush,
                    baseClockColor = baseClockColor,
                    horizontalAlign = horizontalAlign,
                    textAlign = textAlign,
                    baseFontSizeSp = scaledBaseSp,
                    isThumbnail = false
                )
            }

            // Khung chỉnh sửa One UI (viền mảnh bo góc + 4 góc chữ L trắng + 4 nút chấm điều chỉnh kích cỡ)
            if (isEditing) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val strokeHairline = 1.dp.toPx()
                    val cornerRadius = 18.dp.toPx()
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.42f),
                        cornerRadius = CornerRadius(cornerRadius, cornerRadius),
                        style = Stroke(width = strokeHairline)
                    )

                    val bracketLen = 18.dp.toPx().coerceAtMost(size.minDimension * 0.25f)
                    val bracketStroke = 3.dp.toPx()
                    val pad = 1.dp.toPx()

                    // Góc trên-trái
                    drawPath(
                        path = Path().apply {
                            moveTo(pad, pad + bracketLen)
                            lineTo(pad, pad + cornerRadius * 0.45f)
                            quadraticTo(pad, pad, pad + cornerRadius * 0.45f, pad)
                            lineTo(pad + bracketLen, pad)
                        },
                        color = Color.White,
                        style = Stroke(width = bracketStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Góc trên-phải
                    drawPath(
                        path = Path().apply {
                            moveTo(size.width - pad - bracketLen, pad)
                            lineTo(size.width - pad - cornerRadius * 0.45f, pad)
                            quadraticTo(size.width - pad, pad, size.width - pad, pad + cornerRadius * 0.45f)
                            lineTo(size.width - pad, pad + bracketLen)
                        },
                        color = Color.White,
                        style = Stroke(width = bracketStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Góc dưới-trái
                    drawPath(
                        path = Path().apply {
                            moveTo(pad, size.height - pad - bracketLen)
                            lineTo(pad, size.height - pad - cornerRadius * 0.45f)
                            quadraticTo(pad, size.height - pad, pad + cornerRadius * 0.45f, size.height - pad)
                            lineTo(pad + bracketLen, size.height - pad)
                        },
                        color = Color.White,
                        style = Stroke(width = bracketStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Góc dưới-phải
                    drawPath(
                        path = Path().apply {
                            moveTo(size.width - pad - bracketLen, size.height - pad)
                            lineTo(size.width - pad - cornerRadius * 0.45f, size.height - pad)
                            quadraticTo(size.width - pad, size.height - pad, size.width - pad, size.height - pad - cornerRadius * 0.45f)
                            lineTo(size.width - pad, size.height - pad - bracketLen)
                        },
                        color = Color.White,
                        style = Stroke(width = bracketStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                if (onScaleChanged != null) {
                    val currentScale by rememberUpdatedState(settings.clockScale)
                    CornerScaleHandle(
                        modifier = Modifier.align(Alignment.TopStart).offset(x = (-4).dp, y = (-4).dp),
                        onDragDelta = { dx, dy ->
                            val delta = -(dx + dy) / 140f
                            onScaleChanged((currentScale + delta).coerceIn(0.4f, 3.2f))
                        }
                    )
                    CornerScaleHandle(
                        modifier = Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp),
                        onDragDelta = { dx, dy ->
                            val delta = (dx - dy) / 140f
                            onScaleChanged((currentScale + delta).coerceIn(0.4f, 3.2f))
                        }
                    )
                    CornerScaleHandle(
                        modifier = Modifier.align(Alignment.BottomStart).offset(x = (-4).dp, y = 4.dp),
                        onDragDelta = { dx, dy ->
                            val delta = (-dx + dy) / 140f
                            onScaleChanged((currentScale + delta).coerceIn(0.4f, 3.2f))
                        }
                    )
                    CornerScaleHandle(
                        modifier = Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 4.dp),
                        onDragDelta = { dx, dy ->
                            val delta = (dx + dy) / 140f
                            onScaleChanged((currentScale + delta).coerceIn(0.4f, 3.2f))
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CornerScaleHandle(
    modifier: Modifier = Modifier,
    onDragDelta: (Float, Float) -> Unit
) {
    Box(
        modifier = modifier
            .size(22.dp)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragDelta(dragAmount.x, dragAmount.y)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(Color(0xFF141820))
        )
    }
}

@Composable
private fun ClockContentBody(
    settings: LauncherSettings,
    cal: Calendar,
    hourStr: String,
    minuteStr: String,
    timeStr: String,
    dateStr: String,
    customFontFamily: FontFamily,
    shadow: Shadow,
    isAutoGradient: Boolean,
    autoGradientBrush: Brush,
    baseClockColor: Color,
    horizontalAlign: Alignment.Horizontal,
    textAlign: TextAlign,
    baseFontSizeSp: Float,
    isThumbnail: Boolean
) {
    val timeFontSize = baseFontSizeSp.sp
    val dateFontSize = if (isThumbnail) 6.5.sp else (baseFontSizeSp * 0.21f).coerceIn(12f, 28f).sp
    val swipeFontSize = (baseFontSizeSp * 0.16f).coerceIn(11f, 22f).sp
    val scale = if (isThumbnail) 0.3f else settings.clockScale.coerceIn(0.4f, 3.2f)
    val fontWeight = FontWeight(settings.clockWeight.coerceIn(100, 900))
    val dateColor = if (isAutoGradient) Color.White.copy(alpha = 0.94f) else baseClockColor.copy(alpha = 0.92f)

    Column(
        horizontalAlignment = horizontalAlign,
        modifier = Modifier
            .alpha(if (isThumbnail) 1f else settings.clockOpacity.coerceIn(0.1f, 1.0f))
            .let { if (!isThumbnail && settings.clockBlur > 0f) it.blur(settings.clockBlur.dp) else it }
    ) {
        if (settings.clockShowDate) {
            Text(
                text = dateStr,
                color = dateColor,
                fontSize = dateFontSize,
                fontFamily = customFontFamily,
                fontWeight = FontWeight.Medium,
                letterSpacing = if (isThumbnail) 0.sp else (settings.clockLetterSpacing * 0.25f).sp,
                textAlign = textAlign,
                style = TextStyle(shadow = shadow),
                softWrap = false,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(if (isThumbnail) 2.dp else 4.dp))
        }

        when (settings.clockStyle.lowercase()) {
            "condensed", "tall" -> {
                // Kiểu One UI 8 cao thanh mảnh nổi bật (Ảnh 2: 17:05 dáng chữ cao)
                val textStyle = if (isAutoGradient) {
                    TextStyle(brush = autoGradientBrush, shadow = shadow)
                } else {
                    TextStyle(color = baseClockColor, shadow = shadow)
                }
                val condensedFontSize = if (isThumbnail) (baseFontSizeSp * 1.18f).sp else (baseFontSizeSp * 1.38f).sp
                Box(
                    modifier = Modifier.graphicsLayer {
                        scaleX = 0.72f
                        scaleY = 1.24f
                    }
                ) {
                    Text(
                        text = timeStr,
                        fontSize = condensedFontSize,
                        fontFamily = customFontFamily,
                        fontWeight = fontWeight,
                        letterSpacing = if (isThumbnail) (-0.5).sp else (settings.clockLetterSpacing - 1.5f).sp,
                        textAlign = textAlign,
                        style = textStyle,
                        softWrap = false,
                        maxLines = 1
                    )
                }
            }

            "stacked", "stack" -> {
                val stackSpacing = if (isThumbnail) (-4).dp else (-18 * scale).dp
                Column(
                    horizontalAlignment = horizontalAlign,
                    verticalArrangement = Arrangement.spacedBy(stackSpacing)
                ) {
                    val stackSize = if (isThumbnail) (baseFontSizeSp * 0.92f).sp else (baseFontSizeSp * 1.12f).sp
                    val textStyle = if (isAutoGradient) {
                        TextStyle(
                            brush = autoGradientBrush,
                            shadow = shadow,
                            lineHeight = (stackSize.value * 0.88f).sp
                        )
                    } else {
                        TextStyle(
                            color = baseClockColor,
                            shadow = shadow,
                            lineHeight = (stackSize.value * 0.88f).sp
                        )
                    }

                    Text(
                        text = hourStr,
                        fontSize = stackSize,
                        fontFamily = customFontFamily,
                        fontWeight = fontWeight,
                        letterSpacing = if (isThumbnail) 0.sp else (settings.clockLetterSpacing - 1.5f).sp,
                        textAlign = textAlign,
                        style = textStyle,
                        softWrap = false,
                        maxLines = 1
                    )
                    Text(
                        text = minuteStr,
                        fontSize = stackSize,
                        fontFamily = customFontFamily,
                        fontWeight = fontWeight,
                        letterSpacing = if (isThumbnail) 0.sp else (settings.clockLetterSpacing - 1.5f).sp,
                        textAlign = textAlign,
                        style = textStyle,
                        softWrap = false,
                        maxLines = 1
                    )
                }
            }

            "small", "compact" -> {
                val compactSize = (baseFontSizeSp * 0.64f).sp
                val textStyle = if (isAutoGradient) {
                    TextStyle(brush = autoGradientBrush, shadow = shadow)
                } else {
                    TextStyle(color = baseClockColor, shadow = shadow)
                }

                Text(
                    text = timeStr,
                    fontSize = compactSize,
                    fontFamily = customFontFamily,
                    fontWeight = fontWeight,
                    letterSpacing = if (isThumbnail) 0.sp else settings.clockLetterSpacing.sp,
                    textAlign = textAlign,
                    style = textStyle,
                    softWrap = false,
                    maxLines = 1
                )
            }

            "analog" -> {
                val analogSizeDp = if (isThumbnail) 42.dp else (164f * scale).coerceIn(100f, 320f).dp
                val dialColor = if (isAutoGradient) Color(0xFFEBF4FF) else baseClockColor

                Box(
                    modifier = Modifier
                        .size(analogSizeDp)
                        .padding(if (isThumbnail) 2.dp else 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val strokeScale = if (isThumbnail) 0.45f else 1f
                        val radius = size.minDimension / 2f - 4.dp.toPx() * strokeScale

                        drawCircle(
                            color = dialColor.copy(alpha = 0.28f),
                            radius = radius,
                            center = center,
                            style = Stroke(width = 2.2.dp.toPx() * strokeScale)
                        )

                        for (i in 0 until 12) {
                            val angleRad = Math.toRadians((i * 30.0) - 90.0)
                            val isMajor = (i % 3 == 0)
                            val tickLen = (if (isMajor) 9.dp.toPx() else 4.5.dp.toPx()) * strokeScale
                            val startR = radius - tickLen
                            val endR = radius

                            drawLine(
                                color = if (isMajor) dialColor else dialColor.copy(alpha = 0.5f),
                                start = Offset(
                                    center.x + startR * cos(angleRad).toFloat(),
                                    center.y + startR * sin(angleRad).toFloat()
                                ),
                                end = Offset(
                                    center.x + endR * cos(angleRad).toFloat(),
                                    center.y + endR * sin(angleRad).toFloat()
                                ),
                                strokeWidth = (if (isMajor) 2.2.dp.toPx() else 1.1.dp.toPx()) * strokeScale,
                                cap = StrokeCap.Round
                            )
                        }

                        val hours = cal.get(Calendar.HOUR)
                        val minutes = cal.get(Calendar.MINUTE)
                        val seconds = cal.get(Calendar.SECOND)

                        val hourAngle = Math.toRadians(((hours + minutes / 60.0) * 30.0) - 90.0)
                        val minuteAngle = Math.toRadians(((minutes + seconds / 60.0) * 6.0) - 90.0)
                        val secondAngle = Math.toRadians((seconds * 6.0) - 90.0)

                        val hourLen = radius * 0.52f
                        drawLine(
                            color = dialColor,
                            start = center,
                            end = Offset(
                                center.x + hourLen * cos(hourAngle).toFloat(),
                                center.y + hourLen * sin(hourAngle).toFloat()
                            ),
                            strokeWidth = 4.dp.toPx() * strokeScale,
                            cap = StrokeCap.Round
                        )

                        val minLen = radius * 0.76f
                        drawLine(
                            color = dialColor.copy(alpha = 0.9f),
                            start = center,
                            end = Offset(
                                center.x + minLen * cos(minuteAngle).toFloat(),
                                center.y + minLen * sin(minuteAngle).toFloat()
                            ),
                            strokeWidth = 2.8.dp.toPx() * strokeScale,
                            cap = StrokeCap.Round
                        )

                        val secLen = radius * 0.85f
                        drawLine(
                            color = Color(0xFFFF6E6E),
                            start = center,
                            end = Offset(
                                center.x + secLen * cos(secondAngle).toFloat(),
                                center.y + secLen * sin(secondAngle).toFloat()
                            ),
                            strokeWidth = 1.4.dp.toPx() * strokeScale,
                            cap = StrokeCap.Round
                        )

                        drawCircle(color = dialColor, radius = 4.dp.toPx() * strokeScale, center = center)
                        drawCircle(color = Color(0xFFFF6E6E), radius = 2.dp.toPx() * strokeScale, center = center)
                    }
                }
            }

            else -> {
                val textStyle = if (isAutoGradient) {
                    TextStyle(brush = autoGradientBrush, shadow = shadow)
                } else {
                    TextStyle(color = baseClockColor, shadow = shadow)
                }

                Text(
                    text = timeStr,
                    fontSize = timeFontSize,
                    fontFamily = customFontFamily,
                    fontWeight = fontWeight,
                    letterSpacing = if (isThumbnail) 0.sp else settings.clockLetterSpacing.sp,
                    textAlign = textAlign,
                    style = textStyle,
                    softWrap = false,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!isThumbnail && settings.clockShowSwipeUp) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Vuốt lên để mở khóa",
                color = (if (isAutoGradient) Color(0xFFE6F3FF) else baseClockColor).copy(alpha = 0.72f),
                fontSize = swipeFontSize,
                fontFamily = customFontFamily,
                fontWeight = FontWeight.Normal,
                textAlign = textAlign,
                style = TextStyle(shadow = shadow),
                softWrap = false,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
