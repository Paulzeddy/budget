package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiAdvisorRepository
import com.example.data.ai.AiCoachUiState
import com.example.data.ai.AiCoachingReport
import com.example.data.local.CategoryLimitEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.MonthlyBudgetEntity
import com.example.data.model.EntryType
import com.example.data.model.ExpenseCategory
import com.example.data.model.MonthKey
import com.example.data.repository.BudgetRepository
import com.example.data.smart.MonthlyTrendPoint
import com.example.data.smart.SmartBudgetAnalyzer
import com.example.data.smart.SmartMonthMetrics
import com.example.export.DocxReportGenerator
import com.example.export.PdfReportGenerator
import com.example.export.ReportExportOptions
import com.example.export.ReportPrintHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "BudgetViewModel"

sealed interface CloudSyncState {
    data object Loading : CloudSyncState
    data object Ready : CloudSyncState
    data class Error(val message: String) : CloudSyncState
}

data class BudgetUiState(
    val selectedMonth: MonthKey = MonthKey.current(),
    val syncState: CloudSyncState = CloudSyncState.Loading,
    val expenses: List<ExpenseEntity> = emptyList(),
    val metrics: SmartMonthMetrics = SmartBudgetAnalyzer.analyzeMonth(
        monthKey = MonthKey.current(),
        expenses = emptyList(),
        monthlyBudgetEntity = null,
        categoryLimitEntities = emptyList()
    ),
    val trendPoints: List<MonthlyTrendPoint> = emptyList(),
    val aiCoachState: AiCoachUiState = AiCoachUiState.Idle,
    val reportOptions: ReportExportOptions = ReportExportOptions(),
    val isExporting: Boolean = false,
    val statusMessage: String? = null
) {
    val activeAiReport: AiCoachingReport?
        get() = (aiCoachState as? AiCoachUiState.Success)?.report
}

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetViewModel(
    private val repository: BudgetRepository,
    private val aiAdvisor: AiAdvisorRepository,
    private val currentUserId: String
) : ViewModel() {

    private val selectedMonth = MutableStateFlow(MonthKey.current())
    private val aiCoachStateFlow = MutableStateFlow<AiCoachUiState>(AiCoachUiState.Idle)
    private val reportOptionsFlow = MutableStateFlow(ReportExportOptions())
    private val isExportingFlow = MutableStateFlow(false)
    private val statusMessageFlow = MutableStateFlow<String?>(null)

    private data class CoreMonthSnapshot(
        val expenses: List<ExpenseEntity>,
        val metrics: SmartMonthMetrics,
        val trend: List<MonthlyTrendPoint>
    )

    private sealed interface CoreStreamResult {
        data object Loading : CoreStreamResult
        data class Ready(val data: CoreMonthSnapshot) : CoreStreamResult
        data class Error(val message: String) : CoreStreamResult
    }

    private val monthExpensesFlow = selectedMonth.flatMapLatest { month ->
        repository.observeExpensesForMonth(currentUserId, month)
    }

    private val monthBudgetFlow = selectedMonth.flatMapLatest { month ->
        repository.observeMonthlyBudget(currentUserId, month)
    }

    private val monthLimitsFlow = selectedMonth.flatMapLatest { month ->
        repository.observeCategoryLimits(currentUserId, month)
    }

    private val coreStreamFlow = combine(
        selectedMonth,
        monthExpensesFlow,
        monthBudgetFlow,
        monthLimitsFlow,
        repository.observeAllExpenses(currentUserId),
        repository.observeAllMonthlyBudgets(currentUserId)
    ) { values ->
        val month = values[0] as MonthKey
        @Suppress("UNCHECKED_CAST")
        val expenses = values[1] as List<ExpenseEntity>
        val budget = values[2] as MonthlyBudgetEntity?
        @Suppress("UNCHECKED_CAST")
        val limits = values[3] as List<CategoryLimitEntity>
        @Suppress("UNCHECKED_CAST")
        val allExpenses = values[4] as List<ExpenseEntity>
        @Suppress("UNCHECKED_CAST")
        val allBudgets = values[5] as List<MonthlyBudgetEntity>

        val metrics = SmartBudgetAnalyzer.analyzeMonth(
            monthKey = month,
            expenses = expenses,
            monthlyBudgetEntity = budget,
            categoryLimitEntities = limits,
            defaultBudget = BudgetRepository.DEFAULT_MONTHLY_BUDGET
        )
        val trend = SmartBudgetAnalyzer.computeTrend(
            anchorMonth = month,
            allExpenses = allExpenses,
            allBudgets = allBudgets,
            defaultBudget = BudgetRepository.DEFAULT_MONTHLY_BUDGET
        )
        CoreMonthSnapshot(expenses, metrics, trend)
    }
        .map<CoreMonthSnapshot, CoreStreamResult> { CoreStreamResult.Ready(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing budget stream", rootError)
            emit(CoreStreamResult.Error(rootError.localizedMessage ?: "Failed to sync cloud data"))
        }

    val uiState: StateFlow<BudgetUiState> = combine(
        selectedMonth,
        coreStreamFlow,
        aiCoachStateFlow,
        reportOptionsFlow,
        isExportingFlow,
        statusMessageFlow
    ) { values ->
        val month = values[0] as MonthKey
        val stream = values[1] as CoreStreamResult
        val aiState = values[2] as AiCoachUiState
        val options = values[3] as ReportExportOptions
        val exporting = values[4] as Boolean
        val status = values[5] as String?

        when (stream) {
            CoreStreamResult.Loading -> BudgetUiState(
                selectedMonth = month,
                syncState = CloudSyncState.Loading,
                aiCoachState = aiState,
                reportOptions = options,
                isExporting = exporting,
                statusMessage = status
            )
            is CoreStreamResult.Error -> BudgetUiState(
                selectedMonth = month,
                syncState = CloudSyncState.Error(stream.message),
                aiCoachState = aiState,
                reportOptions = options,
                isExporting = exporting,
                statusMessage = status
            )
            is CoreStreamResult.Ready -> BudgetUiState(
                selectedMonth = stream.data.metrics.monthKey,
                syncState = CloudSyncState.Ready,
                expenses = stream.data.expenses,
                metrics = stream.data.metrics,
                trendPoints = stream.data.trend,
                aiCoachState = aiState,
                reportOptions = options,
                isExporting = exporting,
                statusMessage = status
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = BudgetUiState()
    )

    fun previousMonth() {
        selectedMonth.value = selectedMonth.value.previous()
        aiCoachStateFlow.value = AiCoachUiState.Idle
    }

    fun nextMonth() {
        selectedMonth.value = selectedMonth.value.next()
        aiCoachStateFlow.value = AiCoachUiState.Idle
    }

    fun saveExpense(
        id: String = "",
        title: String,
        amount: Double,
        entryType: EntryType = EntryType.EXPENSE,
        categoryName: String,
        dateMillis: Long,
        notes: String,
        recurring: Boolean
    ) {
        viewModelScope.launch {
            val result = repository.saveExpense(
                userId = currentUserId,
                id = id,
                title = title,
                amount = amount,
                entryType = entryType,
                categoryName = categoryName,
                dateMillis = dateMillis,
                notes = notes,
                recurring = recurring
            )
            result.fold(
                onSuccess = {
                    val expenseMonth = MonthKey.fromMillis(dateMillis)
                    if (expenseMonth != selectedMonth.value) {
                        selectedMonth.value = expenseMonth
                    }
                    statusMessageFlow.value = when {
                        id.isNotBlank() -> "Entry updated"
                        entryType == EntryType.INCOME -> "Income added to budget"
                        else -> "Expense deducted from budget"
                    }
                },
                onFailure = { e ->
                    statusMessageFlow.value = "Failed to save entry: ${e.localizedMessage ?: "Error"}"
                }
            )
        }
    }

    fun deleteExpense(expenseId: String) {
        viewModelScope.launch {
            val result = repository.deleteExpense(currentUserId, expenseId)
            result.fold(
                onSuccess = { statusMessageFlow.value = "Expense deleted" },
                onFailure = { e ->
                    statusMessageFlow.value = "Delete failed: ${e.localizedMessage ?: "Error"}"
                }
            )
        }
    }

    fun saveBudgetAndLimits(
        totalBudget: Double,
        categoryLimits: Map<ExpenseCategory, Double>
    ) {
        val month = selectedMonth.value
        viewModelScope.launch {
            val budgetResult = repository.saveMonthlyBudget(currentUserId, month, totalBudget)
            if (budgetResult.isFailure) {
                statusMessageFlow.value = "Failed to save budget: ${budgetResult.exceptionOrNull()?.localizedMessage ?: "Error"}"
                return@launch
            }
            val limitsResult = repository.saveCategoryLimits(currentUserId, month, categoryLimits)
            limitsResult.fold(
                onSuccess = { statusMessageFlow.value = "Budget targets synced for ${month.shortLabel()}" },
                onFailure = { e ->
                    statusMessageFlow.value = "Failed to save category caps: ${e.localizedMessage ?: "Error"}"
                }
            )
        }
    }

    fun loadSampleMonthData() {
        val month = selectedMonth.value
        viewModelScope.launch {
            val result = repository.loadSampleMonthData(currentUserId, month)
            result.fold(
                onSuccess = { statusMessageFlow.value = "Sample month synced for ${month.shortLabel()}" },
                onFailure = { e ->
                    statusMessageFlow.value = "Failed to load sample month: ${e.localizedMessage ?: "Error"}"
                }
            )
        }
    }

    fun generateGeminiCoaching() {
        val metrics = uiState.value.metrics
        viewModelScope.launch {
            aiCoachStateFlow.value = AiCoachUiState.Loading
            try {
                val report = aiAdvisor.generateMonthlyCoaching(metrics)
                aiCoachStateFlow.value = AiCoachUiState.Success(report)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini coaching timed out after fallback attempt", e)
                aiCoachStateFlow.value = AiCoachUiState.Error("Gemini coaching timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini coaching failed", e)
                aiCoachStateFlow.value = AiCoachUiState.Error(
                    e.localizedMessage ?: "Unable to reach Gemini AI Coach."
                )
            }
        }
    }

    fun updateReportOptions(options: ReportExportOptions) {
        reportOptionsFlow.value = options
    }

    fun clearStatusMessage() {
        statusMessageFlow.value = null
    }

    fun exportPdfToUri(context: Context, uri: Uri) {
        val snapshot = uiState.value
        viewModelScope.launch {
            isExportingFlow.value = true
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        PdfReportGenerator.writeToStream(
                            outputStream = out,
                            metrics = snapshot.metrics,
                            expenses = snapshot.expenses,
                            aiReport = snapshot.activeAiReport,
                            options = snapshot.reportOptions
                        )
                    } ?: error("Unable to open destination file.")
                }
                statusMessageFlow.value = "PDF report saved successfully"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                statusMessageFlow.value = "PDF export failed: ${e.localizedMessage ?: "Unknown error"}"
            } finally {
                isExportingFlow.value = false
            }
        }
    }

    fun exportDocxToUri(context: Context, uri: Uri) {
        val snapshot = uiState.value
        viewModelScope.launch {
            isExportingFlow.value = true
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        DocxReportGenerator.writeToStream(
                            outputStream = out,
                            metrics = snapshot.metrics,
                            expenses = snapshot.expenses,
                            aiReport = snapshot.activeAiReport,
                            options = snapshot.reportOptions
                        )
                    } ?: error("Unable to open destination file.")
                }
                statusMessageFlow.value = "DOCX document saved successfully"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                statusMessageFlow.value = "DOCX export failed: ${e.localizedMessage ?: "Unknown error"}"
            } finally {
                isExportingFlow.value = false
            }
        }
    }

    fun sharePdf(context: Context) {
        val snapshot = uiState.value
        viewModelScope.launch {
            isExportingFlow.value = true
            try {
                val file = withContext(Dispatchers.IO) {
                    PdfReportGenerator.writeToCacheFile(
                        context = context,
                        metrics = snapshot.metrics,
                        expenses = snapshot.expenses,
                        aiReport = snapshot.activeAiReport,
                        options = snapshot.reportOptions
                    )
                }
                launchShareIntent(
                    context = context,
                    uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file),
                    mimeType = "application/pdf",
                    chooserTitle = "Share PDF Report"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                statusMessageFlow.value = "Could not share PDF: ${e.localizedMessage ?: "Unknown error"}"
            } finally {
                isExportingFlow.value = false
            }
        }
    }

    fun shareDocx(context: Context) {
        val snapshot = uiState.value
        viewModelScope.launch {
            isExportingFlow.value = true
            try {
                val file = withContext(Dispatchers.IO) {
                    DocxReportGenerator.writeToCacheFile(
                        context = context,
                        metrics = snapshot.metrics,
                        expenses = snapshot.expenses,
                        aiReport = snapshot.activeAiReport,
                        options = snapshot.reportOptions
                    )
                }
                launchShareIntent(
                    context = context,
                    uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file),
                    mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    chooserTitle = "Share DOCX Document"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                statusMessageFlow.value = "Could not share DOCX: ${e.localizedMessage ?: "Unknown error"}"
            } finally {
                isExportingFlow.value = false
            }
        }
    }

    fun printPdf(context: Context) {
        val snapshot = uiState.value
        viewModelScope.launch {
            isExportingFlow.value = true
            try {
                val file = withContext(Dispatchers.IO) {
                    PdfReportGenerator.writeToCacheFile(
                        context = context,
                        metrics = snapshot.metrics,
                        expenses = snapshot.expenses,
                        aiReport = snapshot.activeAiReport,
                        options = snapshot.reportOptions
                    )
                }
                ReportPrintHelper.printPdfFile(
                    context = context,
                    pdfFile = file,
                    jobName = "LedgerWise_${snapshot.selectedMonth.storageKey}_PDF"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                statusMessageFlow.value = "Print failed: ${e.localizedMessage ?: "Unknown error"}"
            } finally {
                isExportingFlow.value = false
            }
        }
    }

    fun printDocx(context: Context) {
        val snapshot = uiState.value
        try {
            ReportPrintHelper.printDocxDocument(
                context = context,
                metrics = snapshot.metrics,
                expenses = snapshot.expenses,
                aiReport = snapshot.activeAiReport,
                options = snapshot.reportOptions,
                jobName = "LedgerWise_${snapshot.selectedMonth.storageKey}_DOCX"
            )
        } catch (e: Exception) {
            statusMessageFlow.value = "Print failed: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    private fun launchShareIntent(
        context: Context,
        uri: Uri,
        mimeType: String,
        chooserTitle: String
    ) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
