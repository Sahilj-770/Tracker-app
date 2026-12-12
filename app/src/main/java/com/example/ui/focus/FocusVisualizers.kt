package com.example.ui.focus

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.formatMillisAsClock
import com.example.ui.theme.CadenceTimerMonoLarge
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.cos
import kotlin.math.sin

/**
 * 1. Animated Hourglass Visualizer
 * Smooth, battery-efficient Canvas hourglass accurately reflecting elapsed fraction,
 * with sand transferring continuously between upper and lower chambers.
 */
@Composable
fun HourglassVisualizer(
    progress: Float, // 0f at start -> 1f when completed
    isRunning: Boolean,
    timeLabel: String,
    subLabel: String,
    modifier: Modifier = Modifier,
) {
    val frameColor = MaterialTheme.colorScheme.onSurface
    val glassFill = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f)
    val sandColor = MaterialTheme.colorScheme.secondary
    val sandHighlight = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)

    val infinite = rememberInfiniteTransition(label = "hourglass_flow")
    val grainPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sand_grain_phase",
    )

    val clamped = progress.coerceIn(0f, 1f)
    val upperFraction = (1f - clamped).coerceIn(0f, 1f)
    val lowerFraction = clamped.coerceIn(0f, 1f)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(
            modifier = Modifier
                .size(width = 210.dp, height = 248.dp)
                .padding(10.dp),
        ) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f

            val capH = h * 0.065f
            val leftOuter = w * 0.14f
            val rightOuter = w * 0.86f
            val neckHalf = w * 0.048f

            val topChamberTop = capH + h * 0.03f
            val topChamberBottom = cy - h * 0.015f
            val bottomChamberTop = cy + h * 0.015f
            val bottomChamberBottom = h - capH - h * 0.03f

            val chamberHalfWidth = (rightOuter - leftOuter) / 2f * 0.88f

            // Subtle interior glass silhouette
            val upperGlassPath = Path().apply {
                moveTo(cx - chamberHalfWidth, topChamberTop)
                lineTo(cx + chamberHalfWidth, topChamberTop)
                lineTo(cx + neckHalf, topChamberBottom)
                lineTo(cx - neckHalf, topChamberBottom)
                close()
            }
            val lowerGlassPath = Path().apply {
                moveTo(cx - neckHalf, bottomChamberTop)
                lineTo(cx + neckHalf, bottomChamberTop)
                lineTo(cx + chamberHalfWidth, bottomChamberBottom)
                lineTo(cx - chamberHalfWidth, bottomChamberBottom)
                close()
            }
            drawPath(upperGlassPath, color = glassFill)
            drawPath(lowerGlassPath, color = glassFill)

            // Upper sand reservoir (shrinks proportionally as time elapses)
            if (upperFraction > 0.005f) {
                val topSpan = topChamberBottom - topChamberTop
                val sandHeight = topSpan * upperFraction
                val sandTopY = topChamberBottom - sandHeight
                val halfWAtSandTop = neckHalf + (chamberHalfWidth - neckHalf) * upperFraction
                val dip = if (isRunning) (4.dp.toPx() * upperFraction) else 0f

                val upperSand = Path().apply {
                    moveTo(cx - halfWAtSandTop, sandTopY)
                    quadraticTo(cx, sandTopY + dip, cx + halfWAtSandTop, sandTopY)
                    lineTo(cx + neckHalf * 0.72f, topChamberBottom)
                    lineTo(cx - neckHalf * 0.72f, topChamberBottom)
                    close()
                }
                drawPath(upperSand, color = sandColor)
            }

            // Lower sand mound (grows accurately as time elapses)
            val bottomSpan = bottomChamberBottom - bottomChamberTop
            val moundPeakY = bottomChamberBottom - (bottomSpan * (0.12f + 0.82f * lowerFraction))
            if (lowerFraction > 0.005f) {
                val moundBaseHalfW = chamberHalfWidth * (0.35f + 0.63f * lowerFraction).coerceAtMost(0.98f)
                val edgeHeight = bottomSpan * lowerFraction * 0.45f
                val lowerSand = Path().apply {
                    moveTo(cx - moundBaseHalfW, bottomChamberBottom)
                    lineTo(cx - moundBaseHalfW * 0.94f, bottomChamberBottom - edgeHeight)
                    quadraticTo(cx, moundPeakY, cx + moundBaseHalfW * 0.94f, bottomChamberBottom - edgeHeight)
                    lineTo(cx + moundBaseHalfW, bottomChamberBottom)
                    close()
                }
                drawPath(lowerSand, color = sandColor)
            }

            // Continuous flowing sand stream + animated grains while actively running
            if (isRunning && upperFraction > 0.005f) {
                val streamEndY = if (lowerFraction > 0.005f) moundPeakY + 4.dp.toPx() else bottomChamberBottom
                drawLine(
                    color = sandColor,
                    start = Offset(cx, topChamberBottom - 2.dp.toPx()),
                    end = Offset(cx, streamEndY),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                // 4 subtle falling sand grains along the stream
                val streamLen = (streamEndY - bottomChamberTop).coerceAtLeast(10f)
                for (i in 0..3) {
                    val f = ((grainPhase + i * 0.25f) % 1f)
                    val gy = bottomChamberTop + streamLen * f
                    val gx = cx + sin((f * 12f + i).toDouble()).toFloat() * 1.3.dp.toPx()
                    drawCircle(
                        color = sandColor.copy(alpha = 0.85f),
                        radius = 1.6.dp.toPx(),
                        center = Offset(gx, gy),
                    )
                }
            }

            // Clean architectural glass outline
            val outlineStroke = Stroke(
                width = 3.2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
            drawPath(upperGlassPath, color = frameColor, style = outlineStroke)
            drawPath(lowerGlassPath, color = frameColor, style = outlineStroke)

            // Subtle inner sheen line
            drawLine(
                color = sandHighlight,
                start = Offset(cx - chamberHalfWidth * 0.72f, topChamberTop + 10.dp.toPx()),
                end = Offset(cx - neckHalf * 2.1f, topChamberBottom - 16.dp.toPx()),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )

            // Top and bottom architectural wooden/stone caps
            drawRoundRect(
                color = frameColor,
                topLeft = Offset(leftOuter * 0.75f, 0f),
                size = Size(w - leftOuter * 1.5f, capH),
                cornerRadius = CornerRadius(capH / 2f, capH / 2f),
            )
            drawRoundRect(
                color = frameColor,
                topLeft = Offset(leftOuter * 0.75f, h - capH),
                size = Size(w - leftOuter * 1.5f, capH),
                cornerRadius = CornerRadius(capH / 2f, capH / 2f),
            )
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = timeLabel,
            style = CadenceTimerMonoLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 2. Minimal Digital Clock Visualizer (Nothing-inspired typographic precision)
 */
@Composable
fun MinimalDigitalVisualizer(
    progress: Float,
    timeLabel: String,
    subLabel: String,
    modifier: Modifier = Modifier,
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = timeLabel,
            style = CadenceTimerMonoLarge.copy(fontSize = 64.sp, lineHeight = 70.sp),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(20.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(6.dp),
        ) {
            drawLine(
                color = trackColor,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = activeColor,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width * progress.coerceIn(0f, 1f), size.height / 2f),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = subLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 3. Circular Progress Ring Visualizer
 */
@Composable
fun CircularRingVisualizer(
    progress: Float,
    timeLabel: String,
    subLabel: String,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val primaryColor = MaterialTheme.colorScheme.primary
    val accentColor = MaterialTheme.colorScheme.secondary

    Box(
        modifier = modifier.size(268.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 10.dp.toPx()
            val radius = (size.minDimension - strokePx * 2) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // 60 subtle minute ticks
            for (i in 0 until 60) {
                val angle = Math.toRadians((i * 6.0) - 90.0)
                val isMajor = i % 5 == 0
                val inner = radius - if (isMajor) 14.dp.toPx() else 9.dp.toPx()
                val outer = radius - 4.dp.toPx()
                drawLine(
                    color = trackColor.copy(alpha = if (isMajor) 0.9f else 0.45f),
                    start = Offset(
                        center.x + (inner * cos(angle)).toFloat(),
                        center.y + (inner * sin(angle)).toFloat(),
                    ),
                    end = Offset(
                        center.x + (outer * cos(angle)).toFloat(),
                        center.y + (outer * sin(angle)).toFloat(),
                    ),
                    strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            drawCircle(
                color = trackColor,
                radius = radius,
                center = center,
                style = Stroke(width = strokePx),
            )

            val sweep = 360f * progress.coerceIn(0f, 1f)
            if (sweep > 0.5f) {
                drawArc(
                    color = primaryColor,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }

            val tipRad = Math.toRadians((-90f + sweep).toDouble())
            drawCircle(
                color = accentColor,
                radius = 5.dp.toPx(),
                center = Offset(
                    center.x + (radius * cos(tipRad)).toFloat(),
                    center.y + (radius * sin(tipRad)).toFloat(),
                ),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = timeLabel,
                style = CadenceTimerMonoLarge.copy(fontSize = 44.sp),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 4. Split-Flap Flip Clock Visualizer
 */
@Composable
fun FlipClockVisualizer(
    displayMillis: Long,
    subLabel: String,
    modifier: Modifier = Modifier,
) {
    val totalSecs = (displayMillis.coerceAtLeast(0L) / 1000L)
    val mins = (totalSecs / 60L).toInt()
    val secs = (totalSecs % 60L).toInt()
    val leftStr = mins.toString().padStart(2, '0')
    val rightStr = secs.toString().padStart(2, '0')

    Column(
        modifier = modifier.padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FlipTile(value = leftStr, label = "MIN")
            Text(
                text = ":",
                style = CadenceTimerMonoLarge.copy(fontSize = 42.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlipTile(value = rightStr, label = "SEC")
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = subLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FlipTile(value: String, label: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 1.dp,
        modifier = Modifier.size(width = 114.dp, height = 132.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = value,
                transitionSpec = {
                    (slideInVertically(tween(220)) { -it / 2 } + fadeIn(tween(180)))
                        .togetherWith(slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(140)))
                },
                label = "flip_digit",
            ) { target ->
                Text(
                    text = target,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 54.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            // Split-flap crease line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.7f)),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp),
            )
        }
    }
}

/**
 * 5. Minimal Ambient Mode Visualizer
 * Ultra-calm breathing wave for distraction-free deep immersion.
 */
@Composable
fun AmbientHorizonVisualizer(
    progress: Float,
    isRunning: Boolean,
    timeLabel: String,
    subLabel: String,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val infinite = rememberInfiniteTransition(label = "ambient_breath")
    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath_factor",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(220.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseR = size.minDimension * 0.28f
                val pulse = if (isRunning) breath * 14.dp.toPx() else 0f
                drawCircle(
                    color = primaryColor.copy(alpha = 0.08f),
                    radius = baseR + 36.dp.toPx() + pulse,
                    center = center,
                )
                drawCircle(
                    color = primaryColor.copy(alpha = 0.14f),
                    radius = baseR + 18.dp.toPx() + pulse * 0.6f,
                    center = center,
                )
                drawCircle(
                    color = secondaryColor.copy(alpha = 0.16f + 0.14f * progress.coerceIn(0f, 1f)),
                    radius = baseR,
                    center = center,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = timeLabel,
                    style = CadenceTimerMonoLarge.copy(fontSize = 36.sp),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
