package com.example.data.smart

import com.example.data.local.CategoryLimitEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.MonthlyBudgetEntity
import com.example.data.model.ExpenseCategory
import com.example.data.model.MonthKey
import kotlin.math.abs

enum class BudgetHealthStatus {
    ON_TRACK,
    CAUTION,
    OVER_BUDGET
}

enum class AlertSeverity {
    INFO,
    WARNING,
    CRITICAL
}

data class CategoryBreakdown(
    val category: ExpenseCategory,
    val spent: Double,
    val limit: Double,
    val transactionCount: Int,
    val shareOfTotalSpend: Float,
    val utilizationRatio: Float,
    val status: BudgetHealthStatus
)

data class DailySpendPoint(
    val day: Int,
    val dailyAmount: Double,
    val cumulativeAmount: Double,
    val targetCumulative: Double
)

data class MonthlyTrendPoint(
    val monthKey: MonthKey,
    val totalSpent: Double,
    val totalIncome: Double,
    val monthlyBudget: Double
)

data class SmartInsightAlert(
    val id: String,
    val title: String,
    val message: String,
    val severity: AlertSeverity
)

data class SmartMonthMetrics(
    val monthKey: MonthKey,
    val baseBudget: Double,
    val totalIncome: Double,
    val monthlyBudget: Double, // Available budget = baseBudget + totalIncome
    val totalSpent: Double,
    val remaining: Double, // Available budget - totalSpent
    val netCashflow: Double, // totalIncome - totalSpent
    val incomeCount: Int,
    val expenseCount: Int,
    val utilizationRatio: Float,
    val healthStatus: BudgetHealthStatus,
    val daysInMonth: Int,
    val elapsedDays: Int,
    val remainingDays: Int,
    val dailyAverageSpend: Double,
    val targetDailyPace: Double,
    val safeDailyAllowance: Double,
    val projectedMonthEndSpend: Double,
    val projectedDelta: Double,
    val recurringTotal: Double,
    val categoryBreakdowns: List<CategoryBreakdown>,
    val dailySpendPoints: List<DailySpendPoint>,
    val alerts: List<SmartInsightAlert>,
    val topExpense: ExpenseEntity?
)

object SmartBudgetAnalyzer {

    fun analyzeMonth(
        monthKey: MonthKey,
        expenses: List<ExpenseEntity>,
        monthlyBudgetEntity: MonthlyBudgetEntity?,
        categoryLimitEntities: List<CategoryLimitEntity>,
        defaultBudget: Double = 3000.0,
        nowMillis: Long = System.currentTimeMillis()
    ): SmartMonthMetrics {
        val baseBudget = (monthlyBudgetEntity?.totalBudget ?: defaultBudget).coerceAtLeast(0.0)
        val incomeEntries = expenses.filter { it.isIncome }
        val expenseEntries = expenses.filter { !it.isIncome }

        val totalIncome = incomeEntries.sumOf { it.amount }
        val effectiveBudget = (baseBudget + totalIncome).coerceAtLeast(0.0)
        val totalSpent = expenseEntries.sumOf { it.amount }
        val remaining = effectiveBudget - totalSpent
        val netCashflow = totalIncome - totalSpent
        val utilizationRatio = if (effectiveBudget > 0.0) {
            (totalSpent / effectiveBudget).toFloat().coerceAtLeast(0f)
        } else if (totalSpent > 0.0) {
            1f
        } else {
            0f
        }

        val daysInMonth = monthKey.daysInMonth()
        val elapsedDays = monthKey.elapsedDaysInMonth(nowMillis)
        val remainingDays = (daysInMonth - elapsedDays).coerceAtLeast(1)

        val dailyAverageSpend = if (elapsedDays > 0) totalSpent / elapsedDays else 0.0
        val targetDailyPace = effectiveBudget / daysInMonth
        val safeDailyAllowance = (remaining / remainingDays).coerceAtLeast(0.0)
        val projectedMonthEndSpend = dailyAverageSpend * daysInMonth
        val projectedDelta = effectiveBudget - projectedMonthEndSpend

        val healthStatus = when {
            totalSpent > effectiveBudget -> BudgetHealthStatus.OVER_BUDGET
            utilizationRatio >= 0.85f || (expenseEntries.isNotEmpty() && projectedMonthEndSpend > effectiveBudget * 1.05) ->
                BudgetHealthStatus.CAUTION
            else -> BudgetHealthStatus.ON_TRACK
        }

        val customLimitsMap = categoryLimitEntities.associate {
            ExpenseCategory.fromName(it.category) to it.limitAmount
        }

        val groupedByCategory = expenseEntries.groupBy { ExpenseCategory.fromName(it.category) }
        val breakdowns = ExpenseCategory.entries.map { category ->
            val catExpenses = groupedByCategory[category].orEmpty()
            val spent = catExpenses.sumOf { it.amount }
            val limit = customLimitsMap[category] ?: kotlin.math.round(effectiveBudget * category.defaultLimitShare)
            val share = if (totalSpent > 0.0) (spent / totalSpent).toFloat() else 0f
            val catRatio = if (limit > 0.0) (spent / limit).toFloat() else 0f
            val status = when {
                limit > 0.0 && spent > limit -> BudgetHealthStatus.OVER_BUDGET
                limit > 0.0 && catRatio >= 0.85f -> BudgetHealthStatus.CAUTION
                else -> BudgetHealthStatus.ON_TRACK
            }
            CategoryBreakdown(
                category = category,
                spent = spent,
                limit = limit,
                transactionCount = catExpenses.size,
                shareOfTotalSpend = share,
                utilizationRatio = catRatio,
                status = status
            )
        }.sortedWith(compareByDescending<CategoryBreakdown> { it.spent }.thenBy { it.category.ordinal })

        val dailyMap = expenseEntries.groupBy { MonthKey.dayOfMonth(it.dateMillis) }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        var cumulative = 0.0
        val dailyPoints = (1..daysInMonth).map { day ->
            val daySpend = dailyMap[day] ?: 0.0
            cumulative += daySpend
            DailySpendPoint(
                day = day,
                dailyAmount = daySpend,
                cumulativeAmount = cumulative,
                targetCumulative = targetDailyPace * day
            )
        }

        val recurringTotal = expenseEntries.filter { it.recurring }.sumOf { it.amount }
        val topExpense = expenseEntries.maxByOrNull { it.amount }

        val alerts = buildSmartAlerts(
            baseBudget = baseBudget,
            totalIncome = totalIncome,
            monthlyBudget = effectiveBudget,
            totalSpent = totalSpent,
            remaining = remaining,
            dailyAverageSpend = dailyAverageSpend,
            targetDailyPace = targetDailyPace,
            safeDailyAllowance = safeDailyAllowance,
            projectedMonthEndSpend = projectedMonthEndSpend,
            projectedDelta = projectedDelta,
            recurringTotal = recurringTotal,
            breakdowns = breakdowns,
            incomeCount = incomeEntries.size,
            expenseCount = expenseEntries.size
        )

        return SmartMonthMetrics(
            monthKey = monthKey,
            baseBudget = baseBudget,
            totalIncome = totalIncome,
            monthlyBudget = effectiveBudget,
            totalSpent = totalSpent,
            remaining = remaining,
            netCashflow = netCashflow,
            incomeCount = incomeEntries.size,
            expenseCount = expenseEntries.size,
            utilizationRatio = utilizationRatio,
            healthStatus = healthStatus,
            daysInMonth = daysInMonth,
            elapsedDays = elapsedDays,
            remainingDays = remainingDays,
            dailyAverageSpend = dailyAverageSpend,
            targetDailyPace = targetDailyPace,
            safeDailyAllowance = safeDailyAllowance,
            projectedMonthEndSpend = projectedMonthEndSpend,
            projectedDelta = projectedDelta,
            recurringTotal = recurringTotal,
            categoryBreakdowns = breakdowns,
            dailySpendPoints = dailyPoints,
            alerts = alerts,
            topExpense = topExpense
        )
    }

    fun computeTrend(
        anchorMonth: MonthKey,
        allExpenses: List<ExpenseEntity>,
        allBudgets: List<MonthlyBudgetEntity>,
        defaultBudget: Double = 3000.0
    ): List<MonthlyTrendPoint> {
        val window = anchorMonth.recentWindow(6)
        val entriesByMonth = allExpenses.groupBy { it.yearMonth }
        val budgetMap = allBudgets.associateBy { it.yearMonth }
        return window.map { mk ->
            val monthEntries = entriesByMonth[mk.storageKey].orEmpty()
            val spent = monthEntries.filter { !it.isIncome }.sumOf { it.amount }
            val income = monthEntries.filter { it.isIncome }.sumOf { it.amount }
            val baseBudget = (budgetMap[mk.storageKey]?.totalBudget ?: defaultBudget).coerceAtLeast(0.0)
            MonthlyTrendPoint(
                monthKey = mk,
                totalSpent = spent,
                totalIncome = income,
                monthlyBudget = baseBudget + income
            )
        }
    }

    private fun buildSmartAlerts(
        baseBudget: Double,
        totalIncome: Double,
        monthlyBudget: Double,
        totalSpent: Double,
        remaining: Double,
        dailyAverageSpend: Double,
        targetDailyPace: Double,
        safeDailyAllowance: Double,
        projectedMonthEndSpend: Double,
        projectedDelta: Double,
        recurringTotal: Double,
        breakdowns: List<CategoryBreakdown>,
        incomeCount: Int,
        expenseCount: Int
    ): List<SmartInsightAlert> {
        if (expenseCount == 0 && incomeCount == 0) {
            return listOf(
                SmartInsightAlert(
                    id = "empty_month",
                    title = "Ready to track",
                    message = "Add income to grow your budget or log expenses to start deducting and forecasting.",
                    severity = AlertSeverity.INFO
                )
            )
        }

        val list = mutableListOf<SmartInsightAlert>()

        if (totalIncome > 0.0) {
            list.add(
                SmartInsightAlert(
                    id = "income_boost",
                    title = "Income added to budget",
                    message = "+${formatCurrency(totalIncome)} added across $incomeCount income ${if (incomeCount == 1) "entry" else "entries"} (Base ${formatCurrency(baseBudget)} → ${formatCurrency(monthlyBudget)} available).",
                    severity = AlertSeverity.INFO
                )
            )
        }

        if (expenseCount == 0) {
            list.add(
                SmartInsightAlert(
                    id = "no_expenses_yet",
                    title = "Available budget ready",
                    message = "${formatCurrency(monthlyBudget)} available. Log expenses as you spend to deduct from this month's budget.",
                    severity = AlertSeverity.INFO
                )
            )
            return list
        }

        if (remaining < 0) {
            list.add(
                SmartInsightAlert(
                    id = "over_budget",
                    title = "Monthly budget exceeded",
                    message = "You are ${formatCurrency(abs(remaining))} over your ${formatCurrency(monthlyBudget)} available budget.",
                    severity = AlertSeverity.CRITICAL
                )
            )
        } else if (projectedMonthEndSpend > monthlyBudget * 1.05) {
            list.add(
                SmartInsightAlert(
                    id = "pace_warning",
                    title = "Spending pace above target",
                    message = "At ${formatCurrency(dailyAverageSpend)}/day, month-end spend projects to ${formatCurrency(projectedMonthEndSpend)} (${formatCurrency(abs(projectedDelta))} over). Keep daily spend near ${formatCurrency(safeDailyAllowance)}.",
                    severity = AlertSeverity.WARNING
                )
            )
        } else {
            list.add(
                SmartInsightAlert(
                    id = "on_track",
                    title = "Healthy spending pace",
                    message = "Projected month-end surplus is ${formatCurrency(projectedDelta.coerceAtLeast(0.0))}. Safe daily allowance is ${formatCurrency(safeDailyAllowance)}/day (target ${formatCurrency(targetDailyPace)}).",
                    severity = AlertSeverity.INFO
                )
            )
        }

        val overCategories = breakdowns.filter { it.status == BudgetHealthStatus.OVER_BUDGET && it.spent > 0 }
        if (overCategories.isNotEmpty()) {
            val top = overCategories.first()
            list.add(
                SmartInsightAlert(
                    id = "cat_over_${top.category.name}",
                    title = "${top.category.displayName} over cap",
                    message = "${formatCurrency(top.spent)} spent against a ${formatCurrency(top.limit)} category cap.",
                    severity = AlertSeverity.CRITICAL
                )
            )
        } else {
            val cautionCat = breakdowns.firstOrNull { it.status == BudgetHealthStatus.CAUTION && it.spent > 0 }
            if (cautionCat != null) {
                val pct = (cautionCat.utilizationRatio * 100).toInt()
                list.add(
                    SmartInsightAlert(
                        id = "cat_caution_${cautionCat.category.name}",
                        title = "${cautionCat.category.displayName} at $pct% of cap",
                        message = "${formatCurrency((cautionCat.limit - cautionCat.spent).coerceAtLeast(0.0))} remaining in this category.",
                        severity = AlertSeverity.WARNING
                    )
                )
            }
        }

        if (recurringTotal > 0 && totalSpent > 0) {
            val recurringShare = ((recurringTotal / totalSpent) * 100).toInt()
            list.add(
                SmartInsightAlert(
                    id = "recurring_ratio",
                    title = "Fixed & recurring commitments",
                    message = "${formatCurrency(recurringTotal)} ($recurringShare% of spend) comes from recurring bills.",
                    severity = AlertSeverity.INFO
                )
            )
        }

        return list
    }

    fun formatCurrency(value: Double): String {
        val sign = if (value < 0) "-" else ""
        return String.format(java.util.Locale.US, "%s$%,.2f", sign, abs(value))
    }

    fun formatCompactCurrency(value: Double): String {
        val absVal = abs(value)
        val sign = if (value < 0) "-" else ""
        return when {
            absVal >= 1000.0 -> String.format(java.util.Locale.US, "%s$%.1fk", sign, absVal / 1000.0)
            else -> String.format(java.util.Locale.US, "%s$%.0f", sign, absVal)
        }
    }
}
