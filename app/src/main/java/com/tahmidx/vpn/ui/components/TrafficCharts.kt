package com.tahmidx.vpn.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.tahmidx.vpn.data.MetricFormat
import com.tahmidx.vpn.ui.stats.TrafficPoint
import com.tahmidx.vpn.ui.theme.LocalRewireChartColors
import kotlin.math.max
import kotlin.math.pow

/**
 * Compact live traffic graph.
 *
 * The x-axis is a real 60-second time window, so a small number of samples is
 * never stretched across the full plot. The y-axis uses a quantized ceiling
 * that only expands during a session, keeping the visual scale stable.
 * Electric Lime solid = download; titanium dashed = upload.
 */
@Composable
fun LiveTrafficChart(
    history: List<TrafficPoint>,
    modifier: Modifier = Modifier,
) {
    val colors = LocalRewireChartColors.current
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val points = history.takeLast(60)
    val peak = points.maxOfOrNull { max(it.downloadBytesPerSecond, it.uploadBytesPerSecond) } ?: 0L
    var stableScale by remember { mutableLongStateOf(1024L) }
    val targetScale = niceTrafficCeiling(peak)
    SideEffect {
        if (targetScale > stableScale) stableScale = targetScale
    }
    val scaleMax = max(stableScale, targetScale)
    val hasEnoughData = points.size >= 2

    Box(modifier = modifier.fillMaxWidth().height(78.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val gridStroke = 1.dp.toPx()
            val topPad = 15.dp.toPx()
            val bottomPad = 2.dp.toPx()
            val bottomY = h - bottomPad
            val plotHeight = bottomY - topPad

            // Minimal guides: baseline and mid-line, leaving headroom for the
            // compact max-scale label above the waveform.
            drawLine(
                color = colors.grid,
                start = Offset(0f, bottomY),
                end = Offset(w, bottomY),
                strokeWidth = gridStroke,
            )
            drawLine(
                color = colors.grid.copy(alpha = 0.55f),
                start = Offset(0f, topPad + plotHeight * 0.5f),
                end = Offset(w, topPad + plotHeight * 0.5f),
                strokeWidth = gridStroke,
            )

            if (!hasEnoughData) return@Canvas

            val latest = points.last().atElapsedMillis
            val windowMillis = 60_000f
            val windowStart = latest - (windowMillis - 1_000f)
            val visible = points.filter { it.atElapsedMillis >= windowStart }
            if (visible.size < 2) return@Canvas

            fun xFor(at: Long): Float =
                ((at - windowStart) / windowMillis * w).coerceIn(0f, w)
            fun yFor(value: Long): Float =
                bottomY - (value.toFloat() / scaleMax.toFloat()).coerceIn(0f, 1f) * (plotHeight - 2.dp.toPx())

            fun buildPath(value: (TrafficPoint) -> Long): Path {
                val path = Path()
                visible.forEachIndexed { index, point ->
                    val x = xFor(point.atElapsedMillis)
                    val y = yFor(value(point))
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                return path
            }

            drawPath(
                path = buildPath { it.uploadBytesPerSecond },
                color = colors.upload,
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
                ),
            )
            drawPath(
                path = buildPath { it.downloadBytesPerSecond },
                color = colors.download,
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
            )

            val last = visible.last()
            drawCircle(colors.upload, 2.dp.toPx(), Offset(xFor(last.atElapsedMillis), yFor(last.uploadBytesPerSecond)))
            drawCircle(colors.download, 2.4.dp.toPx(), Offset(xFor(last.atElapsedMillis), yFor(last.downloadBytesPerSecond)))
        }
        if (!hasEnoughData) {
            Text(
                text = "Collecting live samples…",
                style = MaterialTheme.typography.labelSmall,
                color = secondary,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        Text(
            text = "max ${MetricFormat.bytesPerSecond(scaleMax)}",
            style = MaterialTheme.typography.labelSmall,
            color = secondary.copy(alpha = 0.75f),
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 1.dp),
        )
    }
}

private fun niceTrafficCeiling(peak: Long): Long {
    if (peak <= 1024L) return 1024L
    val exponent = kotlin.math.floor(kotlin.math.log10(peak.toDouble())).toInt()
    val base = 10.0.pow(exponent)
    val fraction = peak / base
    val nice = when {
        fraction <= 1.0 -> 1.0
        fraction <= 2.0 -> 2.0
        fraction <= 5.0 -> 5.0
        else -> 10.0
    }
    return (nice * base).toLong().coerceAtLeast(1024L)
}

/**
 * Paired daily download/upload bars. Keep labels and axes outside the plot in
 * the parent layout so both themes stay crisp and accessible.
 */
@Composable
fun UsageDailyBarChart(
    days: List<Pair<Long, Long>>,
    modifier: Modifier = Modifier,
) {
    val colors = LocalRewireChartColors.current
    Canvas(modifier = modifier.fillMaxWidth().height(136.dp)) {
        val w = size.width
        val h = size.height
        val guide = 1.dp.toPx()
        for (i in 0..2) {
            val y = h * i / 2f
            drawLine(colors.grid, Offset(0f, y), Offset(w, y), guide)
        }
        if (days.isEmpty()) return@Canvas
        val maxTotal = max(1L, days.maxOf { it.first + it.second })
        val slot = w / days.size
        val pairWidth = (slot * 0.56f).coerceAtLeast(2.5.dp.toPx())
        val gap = (pairWidth * 0.14f).coerceAtLeast(0.8.dp.toPx())
        val barWidth = ((pairWidth - gap) / 2f).coerceAtLeast(1.dp.toPx())
        days.forEachIndexed { index, (rx, tx) ->
            val startX = slot * index + (slot - pairWidth) / 2f
            val rxHeight = (rx.toFloat() / maxTotal) * (h - 2.dp.toPx())
            val txHeight = (tx.toFloat() / maxTotal) * (h - 2.dp.toPx())
            if (rx > 0L) {
                drawRoundRect(
                    color = colors.download,
                    topLeft = Offset(startX, h - rxHeight),
                    size = Size(barWidth, rxHeight),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
            }
            if (tx > 0L) {
                drawRoundRect(
                    color = colors.upload,
                    topLeft = Offset(startX + barWidth + gap, h - txHeight),
                    size = Size(barWidth, txHeight),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
            }
        }
    }
}
