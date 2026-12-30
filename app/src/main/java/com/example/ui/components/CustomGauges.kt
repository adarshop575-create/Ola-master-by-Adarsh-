package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.formatSpeed
import com.example.ui.theme.ArchivoFamily
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DashPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Loads a downsampled custom wallpaper image from app-internal storage and applies a readable scrim.
 */
@Composable
fun WallpaperBackdrop(
    wallpaperPath: String?,
    dimAlpha: Float,
    palette: DashPalette,
    modifier: Modifier = Modifier,
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, wallpaperPath) {
        value = if (wallpaperPath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(wallpaperPath)
                    if (!file.exists()) return@runCatching null
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    var sample = 1
                    while (bounds.outWidth / sample > 1080 || bounds.outHeight / sample > 1080) {
                        sample *= 2
                    }
                    BitmapFactory.decodeFile(
                        file.absolutePath,
                        BitmapFactory.Options().apply { inSampleSize = sample },
                    )
                }.getOrNull()
            }
        }
    }

    Box(modifier = modifier) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Custom dashboard wallpaper",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.ink.copy(alpha = dimAlpha.coerceIn(0f, 0.9f))),
            )
        }
    }
}

/**
 * Ola S1 MoveOS-inspired glowing aura cluster:
 * breathing concentric mode ring, giant centered speed numeral, and bold horizon glow bar.
 */
@Composable
fun OlaS1SpeedDial(
    speedKmh: Float,
    scaleMaxKmh: Int,
    accent: Color,
    palette: DashPalette,
    useMiles: Boolean,
    dialMark: String? = null,
    isBackward: Boolean = false,
    cruiseSetKmh: Int? = null,
    modeLabel: String = "NORMAL",
    liteMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val animatedAccent by animateColorAsState(accent, tween(220), label = "s1Accent")
    val animatedSpeed by animateFloatAsState(speedKmh, spring(dampingRatio = 0.85f, stiffness = 260f), label = "s1Speed")
    val fraction = (animatedSpeed / scaleMaxKmh.coerceAtLeast(1)).coerceIn(0f, 1f)
    val shownSpeed = formatSpeed(animatedSpeed, useMiles)

    val auraRotation: Float
    val breathe: Float
    if (liteMode) {
        auraRotation = 0f
        breathe = 0.92f
    } else {
        val inf = rememberInfiniteTransition(label = "s1Aura")
        auraRotation = inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
            label = "s1Rot",
        ).value
        breathe = inf.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(2200), RepeatMode.Reverse),
            label = "s1Breathe",
        ).value
    }

    Box(
        modifier = modifier.aspectRatio(1.08f),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.50f)
            val baseR = size.minDimension * 0.42f

            // Deep ambient mode aura glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        animatedAccent.copy(alpha = 0.28f * palette.glowScale * breathe),
                        animatedAccent.copy(alpha = 0.08f * palette.glowScale),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = baseR * 1.38f,
                ),
                radius = baseR * 1.38f,
                center = center,
            )

            // Rotating thin MoveOS orbital ring
            rotate(degrees = auraRotation, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.35f to animatedAccent.copy(alpha = 0.22f),
                        0.75f to animatedAccent.copy(alpha = 0.88f),
                        1.0f to Color.Transparent,
                        center = center,
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(center.x - baseR, center.y - baseR),
                    size = Size(baseR * 2f, baseR * 2f),
                    style = Stroke(width = size.minDimension * 0.022f, cap = StrokeCap.Round),
                )
            }

            // Inner progress ring showing speed fraction
            val innerR = baseR * 0.84f
            drawCircle(
                color = palette.slate.copy(alpha = 0.45f),
                radius = innerR,
                center = center,
                style = Stroke(width = size.minDimension * 0.032f),
            )
            if (fraction > 0.01f) {
                drawArc(
                    color = animatedAccent,
                    startAngle = -90f,
                    sweepAngle = 360f * fraction,
                    useCenter = false,
                    topLeft = Offset(center.x - innerR, center.y - innerR),
                    size = Size(innerR * 2f, innerR * 2f),
                    style = Stroke(width = size.minDimension * 0.036f, cap = StrokeCap.Round),
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (cruiseSetKmh != null && cruiseSetKmh > 0) {
                    "CRUISE · ${formatSpeed(cruiseSetKmh.toFloat(), useMiles)}"
                } else {
                    "OLA S1 · $modeLabel"
                },
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                letterSpacing = 2.0.sp,
                color = animatedAccent,
            )
            if (dialMark != null) {
                Text(
                    text = dialMark,
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 96.sp,
                    lineHeight = 96.sp,
                    color = if (dialMark == "H") palette.eco else palette.parked,
                )
            } else {
                Text(
                    text = shownSpeed.toString(),
                    fontFamily = ArchivoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 92.sp,
                    lineHeight = 92.sp,
                    letterSpacing = (-3).sp,
                    color = if (isBackward) palette.warning else palette.bone,
                )
            }
            Text(
                text = when {
                    dialMark == "P" -> "PARKED"
                    dialMark == "H" -> "HILL HOLD"
                    isBackward -> "REVERSE"
                    else -> if (useMiles) "MPH" else "KM/H"
                },
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                letterSpacing = 2.2.sp,
                color = palette.ash,
            )
        }
    }
}

/**
 * Track Bolt racing skin:
 * segmented horizontal RPM/speed shift bar + oversized digital telemetry readout.
 */
@Composable
fun TrackSpeedGauge(
    speedKmh: Float,
    scaleMaxKmh: Int,
    rpm: Int,
    torqueNm: Float,
    accent: Color,
    palette: DashPalette,
    useMiles: Boolean,
    dialMark: String? = null,
    isBackward: Boolean = false,
    modeLabel: String = "SPORT",
    modifier: Modifier = Modifier,
) {
    val animatedAccent by animateColorAsState(accent, tween(220), label = "trackAccent")
    val animatedSpeed by animateFloatAsState(speedKmh, spring(dampingRatio = 0.9f, stiffness = 320f), label = "trackSpeed")
    val fraction = (animatedSpeed / scaleMaxKmh.coerceAtLeast(1)).coerceIn(0f, 1f)
    val shownSpeed = formatSpeed(animatedSpeed, useMiles)

    Surface(
        color = palette.inkLift.copy(alpha = 0.88f),
        shape = RoundedCornerShape(22.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, animatedAccent.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Segmented horizontal shift light bar
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp),
            ) {
                val segments = 20
                val gap = 4.dp.toPx()
                val segW = (size.width - gap * (segments - 1)) / segments
                val litCount = (fraction * segments).toInt()
                for (i in 0 until segments) {
                    val segColor = when {
                        i >= litCount -> palette.slate
                        i >= segments * 0.82 -> palette.critical
                        i >= segments * 0.62 -> palette.warning
                        else -> animatedAccent
                    }
                    val hFactor = 0.45f + 0.55f * (i.toFloat() / segments)
                    val segH = size.height * hFactor
                    drawRoundRect(
                        color = segColor,
                        topLeft = Offset(i * (segW + gap), size.height - segH),
                        size = Size(segW, segH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Text(
                        text = "TRACK · $modeLabel",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 1.8.sp,
                        color = animatedAccent,
                    )
                    Text(
                        text = dialMark ?: shownSpeed.toString(),
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 84.sp,
                        lineHeight = 84.sp,
                        letterSpacing = (-2).sp,
                        color = if (isBackward) palette.warning else palette.bone,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (useMiles) "MPH" else "KM/H",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        letterSpacing = 1.5.sp,
                        color = palette.ash,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "$rpm RPM",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = animatedAccent,
                    )
                    Text(
                        text = String.format("%.1f Nm", torqueNm),
                        fontFamily = ChakraPetchFamily,
                        fontSize = 13.sp,
                        color = palette.bone,
                    )
                }
            }
        }
    }
}
