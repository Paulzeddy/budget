package com.example.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.ai.AiCoachingReport
import com.example.data.local.ExpenseEntity
import com.example.data.model.ExpenseCategory
import com.example.data.model.MonthKey
import com.example.data.smart.BudgetHealthStatus
import com.example.data.smart.SmartBudgetAnalyzer
import com.example.data.smart.SmartMonthMetrics
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 34f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

    fun writeToCacheFile(
        context: Context,
        metrics: SmartMonthMetrics,
        expenses: List<ExpenseEntity>,
        aiReport: AiCoachingReport?,
        options: ReportExportOptions
    ): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "LedgerWise_${metrics.monthKey.storageKey}.pdf")
        FileOutputStream(file).use { out ->
            writeToStream(out, metrics, expenses, aiReport, options)
        }
        return file
    }

    fun writeToStream(
        outputStream: OutputStream,
        metrics: SmartMonthMetrics,
        expenses: List<ExpenseEntity>,
        aiReport: AiCoachingReport?,
        options: ReportExportOptions
    ) {
        val doc = PdfDocument()
        val pagesList = mutableListOf<PdfDocument.Page>()

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D6F2E3")
            textSize = 10f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F5132")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#181A18")
            textSize = 9.5f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A615B")
            textSize = 8.5f
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#181A18")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        var pageNumber = 1
        var currentPage = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = currentPage.canvas
        var y = MARGIN

        // Header banner
        val headerRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 66f)
        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F5132") }
        canvas.drawRoundRect(headerRect, 10f, 10f, headerBg)
        canvas.drawText("LEDGERWISE FINANCIAL REPORT", MARGIN + 16f, y + 26f, titlePaint)
        val generatedDate = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date())
        canvas.drawText(
            "${metrics.monthKey.displayLabel()}  •  Generated $generatedDate",
            MARGIN + 16f,
            y + 45f,
            subtitlePaint
        )
        y += 80f

        // KPI Summary Row
        val kpiCardW = (CONTENT_WIDTH - 18f) / 4f
        val kpis = listOf(
            "AVAILABLE (BASE+IN)" to SmartBudgetAnalyzer.formatCurrency(metrics.monthlyBudget),
            "INCOME ADDED" to ("+" + SmartBudgetAnalyzer.formatCurrency(metrics.totalIncome)),
            "TOTAL SPENT" to ("−" + SmartBudgetAnalyzer.formatCurrency(metrics.totalSpent)),
            (if (metrics.remaining >= 0) "REMAINING" else "OVER BUDGET") to SmartBudgetAnalyzer.formatCurrency(kotlin.math.abs(metrics.remaining))
        )
        val kpiBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F7F5F0") }
        val kpiBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D6D1C4")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val kpiLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A615B")
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val kpiValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#181A18")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        kpis.forEachIndexed { index, (label, value) ->
            val left = MARGIN + index * (kpiCardW + 6f)
            val rect = RectF(left, y, left + kpiCardW, y + 48f)
            canvas.drawRoundRect(rect, 8f, 8f, kpiBgPaint)
            canvas.drawRoundRect(rect, 8f, 8f, kpiBorderPaint)
            canvas.drawText(label, left + 8f, y + 17f, kpiLabelPaint)
            canvas.drawText(value, left + 8f, y + 36f, kpiValPaint)
        }
        y += 64f

        // Visual Charts
        if (options.includeCharts) {
            canvas.drawText("Visual Analytics", MARGIN, y, sectionPaint)
            y += 8f
            val chartRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 215f)
            ReportChartRenderer.drawChartsOnCanvas(canvas, chartRect, metrics, scale = 1.0f)
            y += 232f
        }

        // Smart Insights
        if (options.includeSmartInsights) {
            canvas.drawText("Smart Insights & Coaching", MARGIN, y, sectionPaint)
            y += 14f

            val insightLines = mutableListOf<String>()
            metrics.alerts.take(3).forEach { alert ->
                insightLines.add("• ${alert.title}: ${alert.message}")
            }
            if (aiReport != null) {
                insightLines.add("• Gemini Coach — ${aiReport.headline}: ${aiReport.summary}")
                aiReport.recommendations.forEach { rec ->
                    insightLines.add("  – $rec")
                }
            }

            insightLines.forEach { rawLine ->
                val wrapped = wrapText(rawLine, bodyPaint, CONTENT_WIDTH - 12f)
                wrapped.forEach { line ->
                    if (y > PAGE_HEIGHT - 54f) {
                        drawFooter(canvas, pageNumber)
                        doc.finishPage(currentPage)
                        pageNumber++
                        currentPage = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                        canvas = currentPage.canvas
                        y = MARGIN
                    }
                    canvas.drawText(line, MARGIN + 6f, y, bodyPaint)
                    y += 13f
                }
                y += 2f
            }
            y += 10f
        }

        // Category Breakdown Table
        if (y > PAGE_HEIGHT - 160f) {
            drawFooter(canvas, pageNumber)
            doc.finishPage(currentPage)
            pageNumber++
            currentPage = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = currentPage.canvas
            y = MARGIN
        }

        canvas.drawText("Category Allocation", MARGIN, y, sectionPaint)
        y += 10f
        y = drawCategoryTableHeader(canvas, y)

        val activeBreakdowns = metrics.categoryBreakdowns.filter { it.spent > 0.0 || it.limit > 0.0 }
        activeBreakdowns.forEachIndexed { idx, row ->
            if (y > PAGE_HEIGHT - 54f) {
                drawFooter(canvas, pageNumber)
                doc.finishPage(currentPage)
                pageNumber++
                currentPage = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = currentPage.canvas
                y = MARGIN
                y = drawCategoryTableHeader(canvas, y)
            }
            val rowBg = Paint().apply {
                color = if (idx % 2 == 0) Color.WHITE else Color.parseColor("#F7F5F0")
            }
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, rowBg)
            canvas.drawText(row.category.displayName, MARGIN + 8f, y + 13.5f, boldBodyPaint)
            canvas.drawText(SmartBudgetAnalyzer.formatCurrency(row.spent), MARGIN + 165f, y + 13.5f, bodyPaint)
            canvas.drawText(SmartBudgetAnalyzer.formatCurrency(row.limit), MARGIN + 270f, y + 13.5f, bodyPaint)
            canvas.drawText("${(row.utilizationRatio * 100).toInt()}%", MARGIN + 375f, y + 13.5f, bodyPaint)
            val statusLabel = when (row.status) {
                BudgetHealthStatus.ON_TRACK -> "On Track"
                BudgetHealthStatus.CAUTION -> "Near Cap"
                BudgetHealthStatus.OVER_BUDGET -> "Over Cap"
            }
            val statusPaint = Paint(bodyPaint).apply {
                color = when (row.status) {
                    BudgetHealthStatus.ON_TRACK -> Color.parseColor("#0F5132")
                    BudgetHealthStatus.CAUTION -> Color.parseColor("#D97706")
                    BudgetHealthStatus.OVER_BUDGET -> Color.parseColor("#DC2626")
                }
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(statusLabel, MARGIN + 445f, y + 13.5f, statusPaint)
            y += 20f
        }
        y += 18f

        // Itemized Expense Ledger
        if (options.includeLedger) {
            if (y > PAGE_HEIGHT - 120f) {
                drawFooter(canvas, pageNumber)
                doc.finishPage(currentPage)
                pageNumber++
                currentPage = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = currentPage.canvas
                y = MARGIN
            }

            canvas.drawText("Itemized Budget Ledger (${expenses.size} entries)", MARGIN, y, sectionPaint)
            y += 10f

            if (expenses.isEmpty()) {
                canvas.drawText("No entries recorded for ${metrics.monthKey.displayLabel()}.", MARGIN + 4f, y + 14f, mutedPaint)
            } else {
                y = drawLedgerTableHeader(canvas, y)
                expenses.forEachIndexed { idx, expense ->
                    if (y > PAGE_HEIGHT - 54f) {
                        drawFooter(canvas, pageNumber)
                        doc.finishPage(currentPage)
                        pageNumber++
                        currentPage = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                        canvas = currentPage.canvas
                        y = MARGIN
                        y = drawLedgerTableHeader(canvas, y)
                    }
                    val rowBg = Paint().apply {
                        color = if (idx % 2 == 0) Color.WHITE else Color.parseColor("#F7F5F0")
                    }
                    canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, rowBg)
                    canvas.drawText(MonthKey.formatShortDate(expense.dateMillis), MARGIN + 8f, y + 13.5f, mutedPaint)
                    canvas.drawText(truncate(expense.title, 28), MARGIN + 78f, y + 13.5f, boldBodyPaint)
                    canvas.drawText(expense.categoryDisplayName(), MARGIN + 275f, y + 13.5f, bodyPaint)
                    val typeLabel = when {
                        expense.isIncome && expense.recurring -> "Income • Rec"
                        expense.isIncome -> "Income (+)"
                        expense.recurring -> "Recurring"
                        else -> "Expense (−)"
                    }
                    canvas.drawText(typeLabel, MARGIN + 380f, y + 13.5f, mutedPaint)
                    val amtPaint = Paint(boldBodyPaint).apply {
                        textAlign = Paint.Align.RIGHT
                        if (expense.isIncome) color = Color.parseColor("#0F5132")
                    }
                    val signedAmt = (if (expense.isIncome) "+" else "−") + SmartBudgetAnalyzer.formatCurrency(expense.amount)
                    canvas.drawText(signedAmt, PAGE_WIDTH - MARGIN - 8f, y + 13.5f, amtPaint)
                    y += 20f
                }
            }
        }

        drawFooter(canvas, pageNumber)
        doc.finishPage(currentPage)
        doc.writeTo(outputStream)
        doc.close()
    }

    private fun drawCategoryTableHeader(canvas: Canvas, y: Float): Float {
        val headerBg = Paint().apply { color = Color.parseColor("#0F5132") }
        val headerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f, headerBg)
        canvas.drawText("CATEGORY", MARGIN + 8f, y + 14.5f, headerText)
        canvas.drawText("SPENT", MARGIN + 165f, y + 14.5f, headerText)
        canvas.drawText("CAP", MARGIN + 270f, y + 14.5f, headerText)
        canvas.drawText("USED", MARGIN + 375f, y + 14.5f, headerText)
        canvas.drawText("STATUS", MARGIN + 445f, y + 14.5f, headerText)
        return y + 22f
    }

    private fun drawLedgerTableHeader(canvas: Canvas, y: Float): Float {
        val headerBg = Paint().apply { color = Color.parseColor("#0F5132") }
        val headerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f, headerBg)
        canvas.drawText("DATE", MARGIN + 8f, y + 14.5f, headerText)
        canvas.drawText("DESCRIPTION", MARGIN + 78f, y + 14.5f, headerText)
        canvas.drawText("CATEGORY", MARGIN + 275f, y + 14.5f, headerText)
        canvas.drawText("TYPE", MARGIN + 380f, y + 14.5f, headerText)
        val rightHeader = Paint(headerText).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("AMOUNT", PAGE_WIDTH - MARGIN - 8f, y + 14.5f, rightHeader)
        return y + 22f
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int) {
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A615B")
            textSize = 8f
        }
        canvas.drawText("LedgerWise Monthly Budget Report", MARGIN, PAGE_HEIGHT - 20f, footerPaint)
        val rightPaint = Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Page $pageNumber", PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 20f, rightPaint)
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) lines.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }

    private fun truncate(text: String, maxChars: Int): String {
        return if (text.length <= maxChars) text else text.take(maxChars - 1) + "…"
    }
}
