package com.example.data.ai

import android.util.Log
import com.example.data.smart.SmartBudgetAnalyzer
import com.example.data.smart.SmartMonthMetrics
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiAiAdvisor"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiCoachingReport(
    val headline: String,
    val summary: String,
    val recommendations: List<String>
)

sealed interface AiCoachUiState {
    data object Idle : AiCoachUiState
    data object Loading : AiCoachUiState
    data class Success(val report: AiCoachingReport) : AiCoachUiState
    data class Error(val message: String) : AiCoachUiState
}

interface AiAdvisorRepository {
    suspend fun generateMonthlyCoaching(metrics: SmartMonthMetrics): AiCoachingReport
}

class GeminiAiAdvisorRepository : AiAdvisorRepository {

    private val coachingSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Short 4-6 word headline summarizing budget status"),
            "summary" to Schema.string(description = "Concise 2-sentence executive summary referencing exact figures"),
            "recommendations" to Schema.array(
                items = Schema.string(),
                description = "3 actionable, specific financial coaching tips based on the user's spending"
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = coachingSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val systemPrompt = content {
        text(
            "You are LedgerWise's smart personal finance coach. Be concise, encouraging, " +
                "and practical. Always cite exact dollar amounts and category names provided in the prompt."
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    override suspend fun generateMonthlyCoaching(metrics: SmartMonthMetrics): AiCoachingReport {
        val activeCategories = metrics.categoryBreakdowns
            .filter { it.spent > 0.0 || it.limit > 0.0 }
            .joinToString("\n") { row ->
                "- ${row.category.displayName}: spent ${SmartBudgetAnalyzer.formatCurrency(row.spent)} " +
                    "of ${SmartBudgetAnalyzer.formatCurrency(row.limit)} cap (${(row.utilizationRatio * 100).toInt()}%, ${row.transactionCount} txns)"
            }

        val prompt = """
            Analyze this monthly budget snapshot for ${metrics.monthKey.displayLabel()} and provide coaching JSON:
            - Base Monthly Budget: ${SmartBudgetAnalyzer.formatCurrency(metrics.baseBudget)}
            - Income Added to Budget: +${SmartBudgetAnalyzer.formatCurrency(metrics.totalIncome)} (${metrics.incomeCount} entries)
            - Total Available Budget (Base + Income): ${SmartBudgetAnalyzer.formatCurrency(metrics.monthlyBudget)}
            - Expenses Deducted: -${SmartBudgetAnalyzer.formatCurrency(metrics.totalSpent)} (${metrics.expenseCount} entries)
            - Remaining Available Budget: ${SmartBudgetAnalyzer.formatCurrency(metrics.remaining)}
            - Net Monthly Cashflow (Income - Expenses): ${SmartBudgetAnalyzer.formatCurrency(metrics.netCashflow)}
            - Days Elapsed: ${metrics.elapsedDays} of ${metrics.daysInMonth} (${metrics.remainingDays} days remaining)
            - Daily Average Spend: ${SmartBudgetAnalyzer.formatCurrency(metrics.dailyAverageSpend)}
            - Safe Daily Allowance: ${SmartBudgetAnalyzer.formatCurrency(metrics.safeDailyAllowance)}
            - Projected Month-End Spend: ${SmartBudgetAnalyzer.formatCurrency(metrics.projectedMonthEndSpend)}
            - Recurring Fixed Costs: ${SmartBudgetAnalyzer.formatCurrency(metrics.recurringTotal)}
            Category Breakdown:
            $activeCategories
        """.trimIndent()

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty coaching response.")
        }

        val json = JSONObject(jsonString)
        val headline = json.getString("headline")
        val summary = json.getString("summary")
        val recsArray = json.getJSONArray("recommendations")
        val recommendations = (0 until recsArray.length()).map { recsArray.getString(it) }

        return AiCoachingReport(
            headline = headline,
            summary = summary,
            recommendations = recommendations
        )
    }
}
