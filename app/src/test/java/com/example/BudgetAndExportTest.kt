package com.example

import com.example.data.local.CategoryLimitEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.MonthlyBudgetEntity
import com.example.data.model.ExpenseCategory
import com.example.data.model.MonthKey
import com.example.data.smart.BudgetHealthStatus
import com.example.data.smart.SmartBudgetAnalyzer
import com.example.export.DocxReportGenerator
import com.example.export.PdfReportGenerator
import com.example.export.ReportExportOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BudgetAndExportTest {

    @Test
    fun `smart analyzer adds income to budget and deducts expenses`() {
        val month = MonthKey(2026, 12)
        val entries = listOf(
            ExpenseEntity(
                id = "inc_1",
                userId = "test_user",
                yearMonth = month.storageKey,
                title = "Monthly Payroll",
                amount = 1000.0,
                category = com.example.data.model.IncomeCategory.SALARY.name,
                entryType = com.example.data.model.EntryType.INCOME.name,
                dateMillis = month.defaultTimestampMillis(1),
                recurring = true
            ),
            ExpenseEntity(
                id = "exp_1",
                userId = "test_user",
                yearMonth = month.storageKey,
                title = "Trader Joe's & Co",
                amount = 150.0,
                category = ExpenseCategory.GROCERIES.name,
                entryType = com.example.data.model.EntryType.EXPENSE.name,
                dateMillis = month.defaultTimestampMillis(3)
            ),
            ExpenseEntity(
                id = "exp_2",
                userId = "test_user",
                yearMonth = month.storageKey,
                title = "Apartment Rent",
                amount = 1200.0,
                category = ExpenseCategory.HOUSING.name,
                entryType = com.example.data.model.EntryType.EXPENSE.name,
                dateMillis = month.defaultTimestampMillis(1),
                recurring = true
            )
        )
        val budget = MonthlyBudgetEntity(
            id = month.storageKey,
            userId = "test_user",
            yearMonth = month.storageKey,
            totalBudget = 2000.0
        )
        val limits = listOf(
            CategoryLimitEntity(
                id = "${month.storageKey}_${ExpenseCategory.GROCERIES.name}",
                userId = "test_user",
                yearMonth = month.storageKey,
                category = ExpenseCategory.GROCERIES.name,
                limitAmount = 400.0
            )
        )

        val metrics = SmartBudgetAnalyzer.analyzeMonth(
            monthKey = month,
            expenses = entries,
            monthlyBudgetEntity = budget,
            categoryLimitEntities = limits
        )

        assertEquals(2000.0, metrics.baseBudget, 0.01)
        assertEquals(1000.0, metrics.totalIncome, 0.01)
        assertEquals(3000.0, metrics.monthlyBudget, 0.01) // Base 2000 + Income 1000
        assertEquals(1350.0, metrics.totalSpent, 0.01)
        assertEquals(1650.0, metrics.remaining, 0.01) // 3000 - 1350
        assertEquals(-350.0, metrics.netCashflow, 0.01) // 1000 - 1350
        assertEquals(1200.0, metrics.recurringTotal, 0.01) // Income does not count as recurring expense
        assertEquals(BudgetHealthStatus.ON_TRACK, metrics.healthStatus)
        val groceries = metrics.categoryBreakdowns.first { it.category == ExpenseCategory.GROCERIES }
        assertEquals(400.0, groceries.limit, 0.01)
        assertEquals(150.0, groceries.spent, 0.01)
    }

    @Test
    fun `smart category predictor matches common merchants and income sources`() {
        assertEquals(ExpenseCategory.GROCERIES, ExpenseCategory.predictFromTitle("Whole Foods Market"))
        assertEquals(ExpenseCategory.TRANSPORT, ExpenseCategory.predictFromTitle("Uber trip downtown"))
        assertEquals(ExpenseCategory.DINING, ExpenseCategory.predictFromTitle("Blue Bottle Coffee"))
        assertEquals(
            com.example.data.model.IncomeCategory.SALARY,
            com.example.data.model.IncomeCategory.predictFromTitle("Direct Deposit Payroll")
        )
        assertEquals(
            com.example.data.model.IncomeCategory.FREELANCE,
            com.example.data.model.IncomeCategory.predictFromTitle("Client Invoice #104")
        )
    }

    @Test
    fun `docx generator produces valid OOXML zip with well-formed XML`() {
        val month = MonthKey(2026, 12)
        val expenses = listOf(
            ExpenseEntity(
                id = "exp_1",
                userId = "test_user",
                yearMonth = month.storageKey,
                title = "Coffee & Bagel <Morning>",
                amount = 12.50,
                category = ExpenseCategory.DINING.name,
                dateMillis = month.defaultTimestampMillis(5)
            )
        )
        val metrics = SmartBudgetAnalyzer.analyzeMonth(
            monthKey = month,
            expenses = expenses,
            monthlyBudgetEntity = MonthlyBudgetEntity(
                id = month.storageKey,
                userId = "test_user",
                yearMonth = month.storageKey,
                totalBudget = 2500.0
            ),
            categoryLimitEntities = emptyList()
        )

        val baos = ByteArrayOutputStream()
        DocxReportGenerator.writeToStream(
            outputStream = baos,
            metrics = metrics,
            expenses = expenses,
            aiReport = null,
            options = ReportExportOptions(includeCharts = true, includeSmartInsights = true, includeLedger = true)
        )

        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(baos.toByteArray())).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                entries[entry.name] = zip.readBytes()
                entry = zip.nextEntry
            }
        }

        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("_rels/.rels"))
        assertTrue(entries.containsKey("word/_rels/document.xml.rels"))
        assertTrue(entries.containsKey("word/styles.xml"))
        assertTrue(entries.containsKey("word/document.xml"))
        assertTrue(entries.containsKey("word/media/chart.png"))

        val xmlFactory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val doc = xmlFactory.newDocumentBuilder().parse(ByteArrayInputStream(entries["word/document.xml"]))
        assertEquals("document", doc.documentElement.localName)
    }

    @Test
    fun `chart renderer and printable html produce valid output`() {
        val month = MonthKey(2026, 12)
        val expenses = listOf(
            ExpenseEntity(
                id = "exp_1",
                userId = "test_user",
                yearMonth = month.storageKey,
                title = "Grocery Run",
                amount = 85.20,
                category = ExpenseCategory.GROCERIES.name,
                dateMillis = month.defaultTimestampMillis(4)
            )
        )
        val metrics = SmartBudgetAnalyzer.analyzeMonth(
            monthKey = month,
            expenses = expenses,
            monthlyBudgetEntity = MonthlyBudgetEntity(
                id = month.storageKey,
                userId = "test_user",
                yearMonth = month.storageKey,
                totalBudget = 2500.0
            ),
            categoryLimitEntities = emptyList()
        )

        val chartBitmap = com.example.export.ReportChartRenderer.renderSummaryChartBitmap(metrics)
        assertEquals(1200, chartBitmap.width)
        assertEquals(520, chartBitmap.height)

        val pdfCanvasBitmap = android.graphics.Bitmap.createBitmap(595, 220, android.graphics.Bitmap.Config.ARGB_8888)
        com.example.export.ReportChartRenderer.drawChartsOnCanvas(
            canvas = android.graphics.Canvas(pdfCanvasBitmap),
            bounds = android.graphics.RectF(34f, 10f, 561f, 215f),
            metrics = metrics,
            scale = 1.0f
        )

        val html = DocxReportGenerator.buildPrintableHtml(metrics, expenses, null, ReportExportOptions())
        assertTrue(html.contains("Grocery Run"))
        assertTrue(html.contains("data:image/png;base64,"))
    }
}
