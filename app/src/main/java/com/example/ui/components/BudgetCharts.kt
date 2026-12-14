package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ExpenseCategory
import com.example.data.smart.BudgetHealthStatus
import com.example.data.smart.CategoryBreakdown
import com.example.data.smart.DailySpendPoint
import com.example.data.smart.MonthlyTrendPoint
import com.example.data.smart.SmartBudgetAnalyzer
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveSpendingDonutCard(
    breakdowns: List<CategoryBreakdown>,
    totalSpent: Double,
    modifier: Modifier = Modifier
) {
    val active = remember(breakdowns) { breakdowns.filter { it.spent > 0.0 } }
    var selectedCategory by remember(active) { mutableStateOf<ExpenseCategory?>(null) }
    val selectedItem = remember(selectedCategory, active) {
        active.firstOrNull { it.category == selectedCategory }
    }

    val sweepProgress by animateFloatAsState(
        targetValue = if (active.isEmpty()) 0f else 1f,
        animationSpec = tween(durationMillis = 650),
        label = "donutSweep"
    )

    val outlineTrackColor = MaterialTheme.colorScheme.outlineVariant

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Spending Breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (active.isEmpty()) "No expenses yet" else "Tap a slice or category to inspect",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(196.dp)
                        .pointerInput(active) {
                            detectTapGestures { offset ->
                                if (active.isEmpty()) return@detectTapGestures
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val dx = offset.x - cx
                                val dy = offset.y - cy
                                val dist = hypot(dx, dy)
                                val outerR = min(cx, cy)
                                val innerR = outerR * 0.45f
                                if (dist in innerR..outerR) {
                                    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                                    if (angle < 0f) angle += 360f
                                    var acc = 0f
                                    var hit: ExpenseCategory? = null
                                    for (item in active) {
                                        val sweep = item.shareOfTotalSpend * 360f
                                        if (angle >= acc && angle <= acc + sweep) {
                                            hit = item.category
                                            break
                                        }
                                        acc += sweep
                                    }
                                    selectedCategory = if (selectedCategory == hit) null else hit
                                } else {
                                    selectedCategory = null
                                }
                            }
                        }
                ) {
                    val strokeWidth = size.minDimension * 0.19f
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                    val arcSize = Size(diameter, diameter)

                    if (active.isEmpty() || totalSpent <= 0.0) {
                        drawArc(
                            color = outlineTrackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth)
                        )
                    } else {
                        var startAngle = -90f
                        active.forEach { item ->
                            val rawSweep = (item.shareOfTotalSpend * 360f) * sweepProgress
                            val isSelected = selectedCategory == item.category
                            val gap = if (active.size > 1) 2.2f else 0f
                            val drawSweep = (rawSweep - gap).coerceAtLeast(1.5f)
                            drawArc(
                                color = item.category.color,
                                startAngle = startAngle,
                                sweepAngle = drawSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                alpha = if (selectedCategory == null || isSelected) 1f else 0.35f,
                                style = Stroke(
                                    width = if (isSelected) strokeWidth * 1.16f else strokeWidth,
                                    cap = StrokeCap.Butt
                                )
                            )
                            startAngle += rawSweep
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = selectedItem?.category?.displayName ?: "TOTAL SPENT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = SmartBudgetAnalyzer.formatCurrency(selectedItem?.spent ?: totalSpent),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (selectedItem != null) {
                        Text(
                            text = "${(selectedItem.shareOfTotalSpend * 100).toInt()}% of month",
                            style = MaterialTheme.typography.labelSmall,
                            color = selectedItem.category.color
                        )
                    }
                }
            }

            if (active.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    active.forEach { item ->
                        val isSelected = selectedCategory == item.category
                        val borderColor = if (isSelected) item.category.color else MaterialTheme.colorScheme.outlineVariant
                        val bgColor = if (isSelected) item.category.color.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(bgColor)
                                .border(1.dp, borderColor, RoundedCornerShape(50))
                                .clickable {
                                    selectedCategory = if (isSelected) null else item.category
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(item.category.color)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${item.category.displayName} ${(item.shareOfTotalSpend * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DailyPaceChartCard(
    dailyPoints: List<DailySpendPoint>,
    monthlyBudget: Double,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val barHighlight = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)

    val maxDaily = remember(dailyPoints) {
        (dailyPoints.maxOfOrNull { it.dailyAmount } ?: 0.0).coerceAtLeast(50.0)
    }
    val maxCumulative = remember(dailyPoints, monthlyBudget) {
        maxOf(
            monthlyBudget,
            dailyPoints.lastOrNull()?.cumulativeAmount ?: 0.0
        ).coerceAtLeast(100.0)
    }

    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(700),
        label = "paceChartAnim"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "Cumulative Pace vs. Budget Target",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Solid emerald tracks actual cumulative spend; dashed amber shows ideal daily pace",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(165.dp)
            ) {
                if (dailyPoints.isEmpty()) return@Canvas
                val w = size.width
                val h = size.height
                val bottomPad = 14.dp.toPx()
                val chartH = h - bottomPad
                val count = dailyPoints.size
                val slotW = w / count.coerceAtLeast(1)

                // Horizontal grid lines
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val y = chartH * (1f - frac)
                    drawLine(
                        color = trackColor.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Daily spend bars in background
                dailyPoints.forEachIndexed { idx, pt ->
                    if (pt.dailyAmount > 0.0) {
                        val barH = ((pt.dailyAmount / maxDaily).toFloat() * (chartH * 0.45f)) * animProgress
                        val x = idx * slotW + slotW * 0.2f
                        drawRoundRect(
                            color = barHighlight,
                            topLeft = Offset(x, chartH - barH),
                            size = Size((slotW * 0.6f).coerceAtLeast(2.dp.toPx()), barH),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                    }
                }

                // Target cumulative dashed line
                val targetPath = Path()
                dailyPoints.forEachIndexed { idx, pt ->
                    val x = idx * slotW + slotW * 0.5f
                    val y = chartH - ((pt.targetCumulative / maxCumulative).toFloat().coerceIn(0f, 1f) * chartH)
                    if (idx == 0) targetPath.moveTo(x, y) else targetPath.lineTo(x, y)
                }
                drawPath(
                    path = targetPath,
                    color = secondaryColor,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                )

                // Actual cumulative line
                val actualPath = Path()
                dailyPoints.forEachIndexed { idx, pt ->
                    val x = idx * slotW + slotW * 0.5f
                    val y = chartH - (((pt.cumulativeAmount / maxCumulative).toFloat().coerceIn(0f, 1.1f)) * chartH * animProgress)
                        .coerceAtMost(chartH)
                    if (idx == 0) actualPath.moveTo(x, y) else actualPath.lineTo(x, y)
                }
                drawPath(
                    path = actualPath,
                    color = primaryColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Day 1", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Mid-month", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Day ${dailyPoints.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun CategoryUtilizationCard(
    breakdowns: List<CategoryBreakdown>,
    modifier: Modifier = Modifier
) {
    val activeOrCapped = remember(breakdowns) {
        breakdowns.filter { it.spent > 0.0 || it.limit > 0.0 }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "Category Caps & Utilization",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Real-time comparison of spending against each category limit",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))

            activeOrCapped.forEachIndexed { idx, item ->
                val barColor = when (item.status) {
                    BudgetHealthStatus.OVER_BUDGET -> MaterialTheme.colorScheme.error
                    BudgetHealthStatus.CAUTION -> MaterialTheme.colorScheme.secondary
                    BudgetHealthStatus.ON_TRACK -> item.category.color
                }
                val animRatio by animateFloatAsState(
                    targetValue = item.utilizationRatio.coerceIn(0f, 1f),
                    animationSpec = tween(550),
                    label = "catBar_$idx"
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(item.category.color)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.category.displayName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${SmartBudgetAnalyzer.formatCurrency(item.spent)} / ${SmartBudgetAnalyzer.formatCompactCurrency(item.limit)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = if (item.status == BudgetHealthStatus.OVER_BUDGET) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { animRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    if (idx < activeOrCapped.lastIndex) {
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun SixMonthTrendChartCard(
    trendPoints: List<MonthlyTrendPoint>,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val incomeColor = MaterialTheme.colorScheme.secondary
    val budgetTrackColor = MaterialTheme.colorScheme.outlineVariant
    val errorColor = MaterialTheme.colorScheme.error

    val maxVal = remember(trendPoints) {
        (trendPoints.maxOfOrNull { maxOf(it.totalSpent, it.totalIncome, it.monthlyBudget) } ?: 3000.0).coerceAtLeast(100.0)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "6-Month Trajectory",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Expenses (emerald) vs. available budget (backdrop) & logged income (amber)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(18.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                if (trendPoints.isEmpty()) return@Canvas
                val slotW = size.width / trendPoints.size
                val barW = (slotW * 0.34f).coerceAtMost(22.dp.toPx())
                val chartH = size.height - 6.dp.toPx()

                trendPoints.forEachIndexed { idx, pt ->
                    val centerX = idx * slotW + slotW / 2f
                    val budgetH = ((pt.monthlyBudget / maxVal).toFloat().coerceIn(0f, 1f)) * chartH
                    val spentH = ((pt.totalSpent / maxVal).toFloat().coerceIn(0f, 1f)) * chartH
                    val incomeH = ((pt.totalIncome / maxVal).toFloat().coerceIn(0f, 1f)) * chartH

                    // Available budget backdrop bar
                    drawRoundRect(
                        color = budgetTrackColor.copy(alpha = 0.5f),
                        topLeft = Offset(centerX - barW * 0.7f, chartH - budgetH),
                        size = Size(barW * 1.4f, budgetH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )

                    if (pt.totalSpent > 0.0) {
                        val barColor = if (pt.totalSpent > pt.monthlyBudget) errorColor else primaryColor
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(centerX - barW * 0.65f, chartH - spentH),
                            size = Size(barW * 0.65f, spentH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }

                    if (pt.totalIncome > 0.0) {
                        drawRoundRect(
                            color = incomeColor,
                            topLeft = Offset(centerX + 2.dp.toPx(), chartH - incomeH),
                            size = Size(barW * 0.65f, incomeH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                trendPoints.forEach { pt ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = pt.monthKey.shortLabel().substringBefore(" "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = SmartBudgetAnalyzer.formatCompactCurrency(pt.totalSpent),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
