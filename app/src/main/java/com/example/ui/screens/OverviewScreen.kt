package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ExpenseEntity
import com.example.data.smart.BudgetHealthStatus
import com.example.data.smart.SmartBudgetAnalyzer
import com.example.ui.BudgetUiState
import com.example.ui.CloudSyncState
import com.example.ui.components.AiCoachCard
import com.example.ui.components.ExpenseItemCard
import com.example.ui.components.InteractiveSpendingDonutCard
import com.example.ui.components.MonthHeaderBar
import com.example.ui.components.SmartAlertCard
import com.example.ui.theme.DeepPine
import com.example.ui.theme.ForestEmerald
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SoftAmberContainer
import com.example.ui.theme.SoftCoralContainer
import com.example.ui.theme.SoftMintContainer

@Composable
fun OverviewScreen(
    uiState: BudgetUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onEditBudget: () -> Unit,
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit,
    onEditExpense: (ExpenseEntity) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onLoadSampleMonth: () -> Unit,
    onRefreshInsights: () -> Unit,
    onNavigateToCharts: () -> Unit,
    onNavigateToLedger: () -> Unit,
    onNavigateToReports: () -> Unit,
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

            when (val sync = uiState.syncState) {
                CloudSyncState.Loading -> {
                    item {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
                is CloudSyncState.Error -> {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = "Cloud sync error: ${sync.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
                CloudSyncState.Ready -> Unit
            }

            item {
                HeroBudgetCard(
                    baseBudget = metrics.baseBudget,
                    totalIncome = metrics.totalIncome,
                    totalSpent = metrics.totalSpent,
                    availableBudget = metrics.monthlyBudget,
                    remaining = metrics.remaining,
                    utilizationRatio = metrics.utilizationRatio,
                    healthStatus = metrics.healthStatus,
                    safeDailyAllowance = metrics.safeDailyAllowance,
                    projectedMonthEnd = metrics.projectedMonthEndSpend,
                    onAddIncome = onAddIncome,
                    onAddExpense = onAddExpense,
                    onNavigateToCharts = onNavigateToCharts,
                    onNavigateToReports = onNavigateToReports
                )
            }

            if (uiState.expenses.isEmpty()) {
                item {
                    EmptyMonthCard(
                        monthLabel = uiState.selectedMonth.displayLabel(),
                        onAddIncome = onAddIncome,
                        onAddExpense = onAddExpense,
                        onLoadSampleMonth = onLoadSampleMonth
                    )
                }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Smart Insights",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        metrics.alerts.forEach { alert ->
                            SmartAlertCard(alert = alert)
                        }
                    }
                }

                item {
                    InteractiveSpendingDonutCard(
                        breakdowns = metrics.categoryBreakdowns,
                        totalSpent = metrics.totalSpent
                    )
                }

                item {
                    AiCoachCard(
                        aiState = uiState.aiCoachState,
                        onGenerateOrRefresh = onRefreshInsights
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Activity",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        TextButton(onClick = onNavigateToLedger) {
                            Text("See all (${uiState.expenses.size})")
                        }
                    }
                }

                items(uiState.expenses.take(5), key = { it.id }) { expense ->
                    ExpenseItemCard(
                        expense = expense,
                        onEdit = { onEditExpense(expense) },
                        onDelete = { onDeleteExpense(expense.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroBudgetCard(
    baseBudget: Double,
    totalIncome: Double,
    totalSpent: Double,
    availableBudget: Double,
    remaining: Double,
    utilizationRatio: Float,
    healthStatus: BudgetHealthStatus,
    safeDailyAllowance: Double,
    projectedMonthEnd: Double,
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit,
    onNavigateToCharts: () -> Unit,
    onNavigateToReports: () -> Unit
) {
    val animProgress by animateFloatAsState(
        targetValue = utilizationRatio.coerceIn(0f, 1f),
        animationSpec = tween(700),
        label = "heroBudgetProgress"
    )

    val (pillBg, pillText, statusLabel) = when (healthStatus) {
        BudgetHealthStatus.ON_TRACK -> Triple(SoftMintContainer, DeepPine, "On Track")
        BudgetHealthStatus.CAUTION -> Triple(SoftAmberContainer, Color(0xFF78350F), "Watch Pace")
        BudgetHealthStatus.OVER_BUDGET -> Triple(SoftCoralContainer, Color(0xFF7F1D1D), "Over Budget")
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        shadowElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(ForestEmerald, DeepPine)
                    )
                )
                .padding(22.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (remaining >= 0) "REMAINING BUDGET" else "OVER BUDGET",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = pillBg
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = pillText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = SmartBudgetAnalyzer.formatCurrency(remaining),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White
                )

                val formulaText = if (totalIncome > 0.0) {
                    "Base ${SmartBudgetAnalyzer.formatCompactCurrency(baseBudget)} + Income ${SmartBudgetAnalyzer.formatCompactCurrency(totalIncome)} − Spent ${SmartBudgetAnalyzer.formatCompactCurrency(totalSpent)}"
                } else {
                    "of ${SmartBudgetAnalyzer.formatCurrency(availableBudget)} budget (${(utilizationRatio * 100).toInt()}% used)"
                }

                Text(
                    text = formulaText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.84f)
                )

                Spacer(modifier = Modifier.height(14.dp))

                LinearProgressIndicator(
                    progress = { animProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(5.dp)),
                    color = when (healthStatus) {
                        BudgetHealthStatus.ON_TRACK -> SoftMintContainer
                        BudgetHealthStatus.CAUTION -> SoftAmberContainer
                        BudgetHealthStatus.OVER_BUDGET -> SoftCoralContainer
                    },
                    trackColor = Color.White.copy(alpha = 0.2f)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroMetricPill(
                        label = "+ Income",
                        value = "+" + SmartBudgetAnalyzer.formatCompactCurrency(totalIncome),
                        modifier = Modifier.weight(1f)
                    )
                    HeroMetricPill(
                        label = "− Spent",
                        value = "−" + SmartBudgetAnalyzer.formatCompactCurrency(totalSpent),
                        modifier = Modifier.weight(1f)
                    )
                    HeroMetricPill(
                        label = "Safe / Day",
                        value = SmartBudgetAnalyzer.formatCurrency(safeDailyAllowance),
                        modifier = Modifier.weight(1f)
                    )
                    HeroMetricPill(
                        label = "Projected",
                        value = SmartBudgetAnalyzer.formatCompactCurrency(projectedMonthEnd),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SoftMintContainer.copy(alpha = 0.22f),
                        onClick = onAddIncome,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_add_income_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddCircleOutline,
                                contentDescription = null,
                                tint = SoftMintContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Add Income",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.14f),
                        onClick = onAddExpense,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_add_expense_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RemoveCircleOutline,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Deduct Expense",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.10f),
                        onClick = onNavigateToCharts,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoGraph,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Charts",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.10f),
                        onClick = onNavigateToReports,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "PDF / DOCX",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.12f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EmptyMonthCard(
    monthLabel: String,
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit,
    onLoadSampleMonth: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_ledger_1797255675757),
                contentDescription = stringResource(R.string.cd_empty_ledger),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(MaterialTheme.shapes.medium)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Start tracking $monthLabel",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Add income to boost your monthly budget and log expenses to deduct from your balance, unlock smart pace forecasting, and export PDF or DOCX reports.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onAddIncome,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("empty_add_income_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Income")
                }
                OutlinedButton(
                    onClick = onAddExpense,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("empty_add_expense_button")
                ) {
                    Text("Add Expense")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = onLoadSampleMonth,
                modifier = Modifier.testTag("load_sample_button")
            ) {
                Text("Load Sample Month")
            }
        }
    }
}
