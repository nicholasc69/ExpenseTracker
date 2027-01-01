package com.spentflow.tracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spentflow.tracker.data.model.CategorySpend
import com.spentflow.tracker.data.model.MonthlySpend
import com.spentflow.tracker.utils.CurrencyUtils

/**
 * Ordered 9-color categorical chart palette cycled across [DonutCategoryChart] arc segments
 * and legend swatches.
 */
val CategoryColors = listOf(
    Color(0xFF00D46A), // Emerald
    Color(0xFF0075FF), // Blue
    Color(0xFF7C4DFF), // Purple
    Color(0xFFFFB300), // Amber
    Color(0xFFFF5252), // Red
    Color(0xFF00BCD4), // Cyan
    Color(0xFFE91E63), // Pink
    Color(0xFF8BC34A), // Light Green
    Color(0xFF9E9E9E)  // Grey
)

/**
 * Canvas-rendered donut chart breaking down spending across categories alongside a top-5 legend.
 *
 * Displays a centered formatted total inside the ring and locale-formatted percentage shares in the
 * legend, cycling through [CategoryColors]. Renders an empty-state placeholder message when
 * [categorySpends] is empty or contains no positive finite totals.
 *
 * @param categorySpends List of [CategorySpend] aggregates to visualize.
 * @param modifier [Modifier] applied to the outer container.
 * @param currencyCode ISO 4217 currency code used to format the center total (defaults to `"USD"`).
 */
@Composable
fun DonutCategoryChart(
    categorySpends: List<CategorySpend>,
    modifier: Modifier = Modifier,
    currencyCode: String = "USD"
) {
    val totalAmount = remember(categorySpends) {
        categorySpends.sumOf { if (it.totalAmount.isFinite() && it.totalAmount > 0.0) it.totalAmount else 0.0 }
    }

    if (categorySpends.isEmpty() || totalAmount <= 0.0) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(180.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No spending data available yet",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val locale = LocalLocale.current.platformLocale

    @Composable
    fun DonutRing() {
        Box(
            modifier = Modifier.size(140.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(132.dp)) {
                var startAngle = -90f
                val strokeWidth = 16.dp.toPx()

                categorySpends.forEachIndexed { index, spend ->
                    if (spend.totalAmount > 0.0 && spend.totalAmount.isFinite()) {
                        val sweepAngle = (spend.totalAmount / totalAmount * 360f).toFloat()
                        val arcSweep = if (categorySpends.size == 1) {
                            sweepAngle
                        } else {
                            (sweepAngle - 2f).coerceAtLeast(0.5f)
                        }
                        val color = CategoryColors[index % CategoryColors.size]

                        drawArc(
                            color = color,
                            startAngle = startAngle,
                            sweepAngle = arcSweep,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                            size = Size(size.width - strokeWidth, size.height - strokeWidth),
                            topLeft = Offset(strokeWidth / 2, strokeWidth / 2)
                        )
                        startAngle += sweepAngle
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Total",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = CurrencyUtils.formatAmount(totalAmount, currencyCode),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    @Composable
    fun LegendList(legendModifier: Modifier = Modifier) {
        Column(modifier = legendModifier) {
            categorySpends.take(5).forEachIndexed { index, spend ->
                val color = CategoryColors[index % CategoryColors.size]
                val pct = (spend.totalAmount / totalAmount * 100.0).coerceIn(0.0, 100.0)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(color)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = spend.category.displayName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${String.format(locale, "%.0f", pct)}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        if (maxWidth < 340.dp) {
            Column(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DonutRing()
                Spacer(modifier = Modifier.height(14.dp))
                LegendList(legendModifier = Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DonutRing()
                Spacer(modifier = Modifier.width(24.dp))
                LegendList(legendModifier = Modifier.weight(1f))
            }
        }
    }
}

/**
 * Proportional vertical bar chart illustrating spending trends across months.
 *
 * Scales each bar height relative to the maximum finite monthly spend (with a `0.08f` minimum
 * visible ratio), displays truncated whole-unit labels above each bar and 3-character month labels
 * below, and switches automatically to horizontal scrolling when more than 6 months are present.
 * Returns without rendering if [monthlySpends] is empty.
 *
 * @param monthlySpends Ordered list of [MonthlySpend] totals to chart.
 * @param modifier [Modifier] applied to the root [Column].
 * @param currencyCode ISO 4217 currency code used to format bar value labels (defaults to `"USD"`).
 */
@Composable
fun MonthlyBarChart(
    monthlySpends: List<MonthlySpend>,
    modifier: Modifier = Modifier,
    currencyCode: String = "USD"
) {
    if (monthlySpends.isEmpty()) return

    val maxAmount = remember(monthlySpends) {
        (monthlySpends.maxOfOrNull { if (it.totalAmount.isFinite()) it.totalAmount else 0.0 } ?: 1.0)
            .coerceAtLeast(1.0)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "Monthly Spending Trend",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = Modifier.height(16.dp))

        val needsScroll = monthlySpends.size > 6
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .then(if (needsScroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
            horizontalArrangement = if (needsScroll) Arrangement.spacedBy(12.dp) else Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            monthlySpends.forEach { month ->
                val safeAmt = if (month.totalAmount.isFinite() && month.totalAmount > 0.0) month.totalAmount else 0.0
                val ratio = (safeAmt / maxAmount).toFloat().coerceIn(0.08f, 1f)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = if (needsScroll) {
                        Modifier
                            .width(56.dp)
                            .fillMaxHeight()
                    } else {
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    }
                ) {
                    Text(
                        text = CurrencyUtils.formatAmount(safeAmt, currencyCode).substringBefore("."),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .fillMaxHeight(ratio * 0.72f)
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = month.monthLabel.take(3),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
