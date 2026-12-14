package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.smart.SmartBudgetAnalyzer
import com.example.ui.BudgetUiState
import com.example.ui.components.CategoryUtilizationCard
import com.example.ui.components.DailyPaceChartCard
import com.example.ui.components.InteractiveSpendingDonutCard
import com.example.ui.components.MonthHeaderBar
import com.example.ui.components.SixMonthTrendChartCard
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun AnalyticsScreen(
    uiState: BudgetUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onEditBudget: () -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = uiState.metrics

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                MonthHeaderBar(
                    monthKey = uiState.selectedMonth,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onEditBudget = onEditBudget
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnalyticsStatCard(
                        label = "Available Budget",
                        value = SmartBudgetAnalyzer.formatCurrency(metrics.monthlyBudget),
                        caption = "Base ${SmartBudgetAnalyzer.formatCompactCurrency(metrics.baseBudget)} + ${SmartBudgetAnalyzer.formatCompactCurrency(metrics.totalIncome)} income",
                        modifier = Modifier.weight(1f)
                    )
                    AnalyticsStatCard(
                        label = "Net Cashflow",
                        value = (if (metrics.netCashflow >= 0) "+" else "") + SmartBudgetAnalyzer.formatCurrency(metrics.netCashflow),
                        caption = "+${SmartBudgetAnalyzer.formatCompactCurrency(metrics.totalIncome)} in • −${SmartBudgetAnalyzer.formatCompactCurrency(metrics.totalSpent)} out",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnalyticsStatCard(
                        label = "Daily Average",
                        value = SmartBudgetAnalyzer.formatCurrency(metrics.dailyAverageSpend),
                        caption = "Target ${SmartBudgetAnalyzer.formatCurrency(metrics.targetDailyPace)}",
                        modifier = Modifier.weight(1f)
                    )
                    AnalyticsStatCard(
                        label = "Safe Daily Spend",
                        value = SmartBudgetAnalyzer.formatCurrency(metrics.safeDailyAllowance),
                        caption = "${metrics.remainingDays} days remaining",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                InteractiveSpendingDonutCard(
                    breakdowns = metrics.categoryBreakdowns,
                    totalSpent = metrics.totalSpent
                )
            }

            item {
                DailyPaceChartCard(
                    dailyPoints = metrics.dailySpendPoints,
                    monthlyBudget = metrics.monthlyBudget
                )
            }

            item {
                CategoryUtilizationCard(
                    breakdowns = metrics.categoryBreakdowns
                )
            }

            item {
                SixMonthTrendChartCard(
                    trendPoints = uiState.trendPoints
                )
            }
        }
    }
}

@Composable
private fun AnalyticsStatCard(
    label: String,
    value: String,
    caption: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
