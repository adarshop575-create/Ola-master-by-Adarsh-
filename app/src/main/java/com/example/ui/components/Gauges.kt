package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.KM_PER_MILE
import com.example.data.formatSpeed
import com.example.ui.theme.ArchivoFamily
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DashPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val START_ANGLE_DEG = 150f
private const val SWEEP_ANGLE_DEG = 240f

/**
 * Signature OpenDash SpeedDial (`lib/widgets/gauges/speed_dial.dart`):
 * 240° sweep arc, major/minor ticks, mode-colored glow pulse on change,
 * cruise target marker, P/H dial mark, and reverse warning tint.
 */
@Composable
fun SpeedDial(
    speedKmh: Float,
    scaleMaxKmh: Int,
    accent: Color,
    palette: DashPalette,
    useMiles: Boolean,
    dialMark: String? = null, // "P", "H", or null
    isBackward: Boolean = false,
    cruiseSetKmh: Int? = null,
    modeLabel: String = "NORMAL",
    modifier: Modifier = Modifier,
) {
    val animatedAccent by animateColorAsState(
        targetValue = accent,
        animationSpec = tween(260),
        label = "dialAccent",
    )
    val animatedSpeed by animateFloatAsState(
        targetValue = speedKmh,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 260f),
        label = "dialSpeed",
    )
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(accent) {
        pulse.snapTo(1f)
        pulse.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
    }

    val displayMax = if (useMiles) (scaleMaxKmh / KM_PER_MILE).toInt().coerceAtLeast(60) else scaleMaxKmh
    val fraction = (animatedSpeed / scaleMaxKmh.coerceAtLeast(1)).coerceIn(0f, 1f)
    val shownSpeed = formatSpeed(animatedSpeed, useMiles)
    val numeralColor = if (isBackward) palette.warning else palette.bone

    Box(
        modifier = modifier.aspectRatio(1.08f),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = size.minDimension * 0.048f
            val arcDiameter = size.minDimension * 0.84f
            val center = Offset(size.width / 2f, size.height * 0.54f)
            val radius = arcDiameter / 2f
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(arcDiameter, arcDiameter)

            // Ambient radial halo behind the dial
            val haloAlpha = (0.14f + pulse.value * 0.14f) * palette.glowScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        animatedAccent.copy(alpha = haloAlpha),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = radius * 1.15f,
                ),
                radius = radius * 1.15f,
                center = center,
            )

            // Background slate track
            drawArc(
                color = palette.slate,
                startAngle = START_ANGLE_DEG,
                sweepAngle = SWEEP_ANGLE_DEG,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round),
            )

            // Active glow halo arc
            if (fraction > 0.005f) {
                drawArc(
                    color = animatedAccent.copy(alpha = 0.24f * palette.glowScale),
                    startAngle = START_ANGLE_DEG,
                    sweepAngle = SWEEP_ANGLE_DEG * fraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW * 1.95f, cap = StrokeCap.Round),
                )
                // Crisp primary active arc
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to animatedAccent.copy(alpha = 0.7f),
                        0.5f to animatedAccent,
                        1.0f to animatedAccent,
                        center = center,
                    ),
                    startAngle = START_ANGLE_DEG,
                    sweepAngle = SWEEP_ANGLE_DEG * fraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round),
                )
            }

            // Major & minor ticks
            val majorCount = 6
            val minorPerMajor = 4
            val totalTicks = majorCount * minorPerMajor
            val outerTickR = radius - strokeW * 0.92f
            for (i in 0..totalTicks) {
                val t = i.toFloat() / totalTicks
                val isMajor = i % minorPerMajor == 0
                val angleRad = ((START_ANGLE_DEG + SWEEP_ANGLE_DEG * t) * PI / 180.0)
                val innerTickR = outerTickR - if (isMajor) size.minDimension * 0.036f else size.minDimension * 0.018f
                val p1 = Offset(
                    center.x + (cos(angleRad) * innerTickR).toFloat(),
                    center.y + (sin(angleRad) * innerTickR).toFloat(),
                )
                val p2 = Offset(
                    center.x + (cos(angleRad) * outerTickR).toFloat(),
                    center.y + (sin(angleRad) * outerTickR).toFloat(),
                )
                val lit = t <= fraction + 0.001f
                drawLine(
                    color = when {
                        lit -> animatedAccent.copy(alpha = if (isMajor) 0.95f else 0.75f)
                        isMajor -> palette.ash.copy(alpha = 0.65f)
                        else -> palette.ash.copy(alpha = 0.30f)
                    },
                    start = p1,
                    end = p2,
                    strokeWidth = if (isMajor) strokeW * 0.22f else strokeW * 0.11f,
                    cap = StrokeCap.Round,
                )

                // Scale numerals on major ticks
                if (isMajor) {
                    val labelVal = ((displayMax * t).toInt() / 5) * 5
                    val labelR = innerTickR - size.minDimension * 0.064f
                    val lx = center.x + (cos(angleRad) * labelR).toFloat()
                    val ly = center.y + (sin(angleRad) * labelR).toFloat()
                    val paint = android.graphics.Paint().apply {
                        isAntiAlias = true
                        textAlign = android.graphics.Paint.Align.CENTER
                        textSize = size.minDimension * 0.044f
                        color = (if (lit) palette.bone else palette.ash).toArgb()
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                    }
                    val baseline = ly - (paint.descent() + paint.ascent()) / 2f
                    drawContext.canvas.nativeCanvas.drawText(labelVal.toString(), lx, baseline, paint)
                }
            }

            // Cruise control set-speed marker triangle/dot on arc
            if (cruiseSetKmh != null && cruiseSetKmh > 0) {
                val cruiseT = (cruiseSetKmh.toFloat() / scaleMaxKmh.coerceAtLeast(1)).coerceIn(0f, 1f)
                val cAngle = ((START_ANGLE_DEG + SWEEP_ANGLE_DEG * cruiseT) * PI / 180.0)
                val markerR = radius + strokeW * 0.92f
                val mx = center.x + (cos(cAngle) * markerR).toFloat()
                val my = center.y + (sin(cAngle) * markerR).toFloat()
                drawCircle(color = palette.eco, radius = strokeW * 0.42f, center = Offset(mx, my))
                drawCircle(color = palette.ink, radius = strokeW * 0.18f, center = Offset(mx, my))
            }

            // Outer glowing indicator tip on arc end
            val tipAngle = ((START_ANGLE_DEG + SWEEP_ANGLE_DEG * fraction) * PI / 180.0)
            val tx = center.x + (cos(tipAngle) * radius).toFloat()
            val ty = center.y + (sin(tipAngle) * radius).toFloat()
            drawCircle(
                color = palette.bone.copy(alpha = if (fraction > 0.01f) 0.95f else 0.45f),
                radius = strokeW * 0.30f,
                center = Offset(tx, ty),
            )
        }

        // Center speed numeral or P/H mark
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 18.dp),
        ) {
            if (dialMark != null) {
                Text(
                    text = dialMark,
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 84.sp,
                    lineHeight = 84.sp,
                    color = if (dialMark == "H") palette.eco else palette.parked,
                )
            } else {
                Text(
                    text = shownSpeed.toString(),
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 76.sp,
                    lineHeight = 76.sp,
                    letterSpacing = (-2).sp,
                    color = numeralColor,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = when {
                        dialMark == "P" -> "PARKED"
                        dialMark == "H" -> "HILL HOLD"
                        isBackward -> "REV · ${if (useMiles) "MPH" else "KM/H"}"
                        else -> if (useMiles) "MPH" else "KM/H"
                    },
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    letterSpacing = 1.6.sp,
                    color = palette.ash,
                )
            }
            Spacer(Modifier.height(6.dp))
            Surface(
                color = animatedAccent.copy(alpha = 0.16f),
                shape = MaterialTheme.shapes.small,
            ) {
                Text(
                    text = if (cruiseSetKmh != null && cruiseSetKmh > 0) {
                        "CRUISE ${formatSpeed(cruiseSetKmh.toFloat(), useMiles)}"
                    } else {
                        modeLabel
                    },
                    fontFamily = ArchivoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 1.8.sp,
                    color = animatedAccent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/**
 * Centre-zero power bar (`lib/widgets/gauges/power_bar.dart`):
 * Accent fills right for motor discharge; Bone fills left for regenerative braking.
 */
@Composable
fun PowerBar(
    powerKw: Float,
    maxPowerKw: Float,
    maxRegenKw: Float,
    accent: Color,
    palette: DashPalette,
    limited: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val animatedPower by animateFloatAsState(
        targetValue = powerKw,
        animationSpec = tween(110),
        label = "powerBarVal",
    )
    val isRegen = animatedPower < -0.12f
    val fraction = if (animatedPower >= 0f) {
        (animatedPower / maxPowerKw.coerceAtLeast(1f)).coerceIn(0f, 1f)
    } else {
        (-animatedPower / maxRegenKw.coerceAtLeast(1f)).coerceIn(0f, 1f)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .width(240.dp)
                .padding(bottom = 6.dp),
        ) {
            Text(
                text = if (isRegen) "REGEN" else "ECO",
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                letterSpacing = 1.2.sp,
                color = if (isRegen) palette.bone else palette.ash,
            )
            Text(
                text = String.format("%+.1f kW", animatedPower),
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = if (isRegen) palette.eco else palette.bone,
            )
            Text(
                text = if (limited) "LIMITED" else "POWER",
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                letterSpacing = 1.2.sp,
                color = if (limited) palette.warning else palette.ash,
            )
        }
        Canvas(
            modifier = Modifier
                .width(240.dp)
                .height(10.dp),
        ) {
            val midX = size.width / 2f
            val h = size.height
            val halfW = size.width / 2f - 2f
            // Track
            drawRoundRect(
                color = palette.slate,
                size = size,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2f, h / 2f),
            )
            // Fill
            if (isRegen && fraction > 0.01f) {
                val fillW = halfW * fraction
                drawRoundRect(
                    color = palette.eco,
                    topLeft = Offset(midX - fillW, 0f),
                    size = Size(fillW, h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2f, h / 2f),
                )
            } else if (!isRegen && fraction > 0.01f) {
                val fillW = halfW * fraction
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(midX, 0f),
                    size = Size(fillW, h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2f, h / 2f),
                )
            }
            // Center zero divider
            drawLine(
                color = palette.bone.copy(alpha = 0.7f),
                start = Offset(midX, -2f),
                end = Offset(midX, h + 2f),
                strokeWidth = 2.dp.toPx(),
            )
        }
    }
}

/**
 * Circular SoC battery ring (`lib/widgets/gauges/battery_ring.dart`) used on
 * the dashboard summary and prominently on the charging screen.
 */
@Composable
fun BatteryRing(
    socPct: Float,
    accent: Color,
    palette: DashPalette,
    subtitle: String,
    isCharging: Boolean = false,
    ringSizeDp: Int = 116,
    modifier: Modifier = Modifier,
) {
    val fillColor = when {
        socPct < 10f -> palette.critical
        socPct <= 20f -> palette.warning
        else -> accent
    }
    val animSoc by animateFloatAsState(
        targetValue = (socPct / 100f).coerceIn(0f, 1f),
        animationSpec = tween(250),
        label = "socAnim",
    )

    Box(
        modifier = modifier
            .width(ringSizeDp.dp)
            .height(ringSizeDp.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = size.minDimension * 0.095f
            val inset = strokeW / 2f + 2f
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            if (isCharging) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(fillColor.copy(alpha = 0.22f * palette.glowScale), Color.Transparent),
                    ),
                    radius = size.minDimension * 0.52f,
                )
            }
            drawArc(
                color = palette.slate,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round),
            )
            drawArc(
                color = fillColor,
                startAngle = -90f,
                sweepAngle = 360f * animSoc,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${socPct.toInt()}%",
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (ringSizeDp * 0.24f).sp,
                color = palette.bone,
            )
            Text(
                text = subtitle,
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = (ringSizeDp * 0.105f).sp,
                letterSpacing = 0.8.sp,
                color = if (isCharging) fillColor else palette.ash,
            )
        }
    }
}
