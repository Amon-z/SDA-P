package com.schedule.assistant.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 环形占比图（自绘，不依赖第三方图表库）。
 * @param slices 每段的颜色与数值
 */
@Composable
fun DonutChart(
    slices: List<Pair<Color, Float>>,
    centerTop: String,
    centerBottom: String,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val textColor = MaterialTheme.colorScheme.onSurface
    val subColor = MaterialTheme.colorScheme.onSurfaceVariant
    val total = slices.sumOf { it.second.toDouble() }.toFloat()

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().height(160.dp)) {
            val stroke = size.minDimension * 0.18f
            val d = size.minDimension - stroke
            val topLeft = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            drawArc(
                color = trackColor,
                startAngle = 0f, sweepAngle = 360f, useCenter = false,
                topLeft = topLeft, size = Size(d, d),
                style = Stroke(width = stroke)
            )
            if (total > 0f) {
                var start = -90f
                slices.forEach { (color, value) ->
                    val sweep = 360f * (value / total)
                    drawArc(
                        color = color,
                        startAngle = start, sweepAngle = sweep, useCenter = false,
                        topLeft = topLeft, size = Size(d, d),
                        style = Stroke(width = stroke)
                    )
                    start += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerTop, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = textColor)
            Text(centerBottom, fontSize = 11.sp, color = subColor)
        }
    }
}

/**
 * 柱状图（自绘）。
 * @param bars 每根柱子的标签、数值、颜色
 */
@Composable
fun BarChart(
    bars: List<Triple<String, Float, Color>>,
    maxValue: Float,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            if (bars.isEmpty()) return@Canvas
            val gap = size.width * 0.01f
            val barWidth = ((size.width - gap * (bars.size - 1)) / bars.size).coerceAtLeast(2f)
            bars.forEachIndexed { index, (_, value, color) ->
                val ratio = if (maxValue <= 0f) 0f else (value / maxValue).coerceIn(0f, 1f)
                val h = size.height * ratio.coerceAtLeast(0.02f)
                val x = index * (barWidth + gap)
                // 背景轨道
                drawRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height)
                )
                // 数值柱
                drawRect(
                    color = color,
                    topLeft = Offset(x, size.height - h),
                    size = Size(barWidth, h)
                )
            }
        }
        if (bars.isNotEmpty()) {
            Text(
                text = "${bars.first().first} … ${bars.last().first}",
                fontSize = 11.sp,
                color = labelColor,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}
