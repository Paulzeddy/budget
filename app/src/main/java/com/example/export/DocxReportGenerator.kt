package com.example.export

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import com.example.data.ai.AiCoachingReport
import com.example.data.local.ExpenseEntity
import com.example.data.model.ExpenseCategory
import com.example.data.model.MonthKey
import com.example.data.smart.BudgetHealthStatus
import com.example.data.smart.SmartBudgetAnalyzer
import com.example.data.smart.SmartMonthMetrics
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object DocxReportGenerator {

    fun writeToCacheFile(
        context: Context,
        metrics: SmartMonthMetrics,
        expenses: List<ExpenseEntity>,
        aiReport: AiCoachingReport?,
        options: ReportExportOptions
    ): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "LedgerWise_${metrics.monthKey.storageKey}.docx")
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
        val chartBytes = if (options.includeCharts) {
            val bmp = ReportChartRenderer.renderSummaryChartBitmap(metrics)
            ByteArrayOutputStream().use { baos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, baos)
                bmp.recycle()
                baos.toByteArray()
            }
        } else {
            null
        }

        ZipOutputStream(outputStream).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", buildContentTypesXml(chartBytes != null).toByteArray(Charsets.UTF_8))
            writeZipEntry(zip, "_rels/.rels", buildRootRelsXml().toByteArray(Charsets.UTF_8))
            writeZipEntry(zip, "word/_rels/document.xml.rels", buildDocumentRelsXml(chartBytes != null).toByteArray(Charsets.UTF_8))
            writeZipEntry(zip, "word/styles.xml", buildStylesXml().toByteArray(Charsets.UTF_8))
            if (chartBytes != null) {
                writeZipEntry(zip, "word/media/chart.png", chartBytes)
            }
            writeZipEntry(
                zip,
                "word/document.xml",
                buildDocumentXml(metrics, expenses, aiReport, options, chartBytes != null).toByteArray(Charsets.UTF_8)
            )
        }
    }

    fun buildPrintableHtml(
        metrics: SmartMonthMetrics,
        expenses: List<ExpenseEntity>,
        aiReport: AiCoachingReport?,
        options: ReportExportOptions
    ): String {
        val chartImgTag = if (options.includeCharts) {
            val bmp = ReportChartRenderer.renderSummaryChartBitmap(metrics)
            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 92, baos)
            bmp.recycle()
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            """<div class="section"><h2>Visual Analytics</h2><img src="data:image/png;base64,$b64" style="width:100%;border-radius:8px;border:1px solid #d6d1c4;" /></div>"""
        } else ""

        val insightsHtml = if (options.includeSmartInsights) {
            val bullets = metrics.alerts.joinToString("") {
                "<li><strong>${escapeXml(it.title)}:</strong> ${escapeXml(it.message)}</li>"
            }
            val aiBlock = if (aiReport != null) {
                val recs = aiReport.recommendations.joinToString("") { "<li>${escapeXml(it)}</li>" }
                "<p><strong>Gemini Coach — ${escapeXml(aiReport.headline)}:</strong> ${escapeXml(aiReport.summary)}</p><ul>$recs</ul>"
            } else ""
            """<div class="section"><h2>Smart Insights & Coaching</h2><ul>$bullets</ul>$aiBlock</div>"""
        } else ""

        val categoryRows = metrics.categoryBreakdowns
            .filter { it.spent > 0.0 || it.limit > 0.0 }
            .joinToString("") { row ->
                val status = when (row.status) {
                    BudgetHealthStatus.ON_TRACK -> "On Track"
                    BudgetHealthStatus.CAUTION -> "Near Cap"
                    BudgetHealthStatus.OVER_BUDGET -> "Over Cap"
                }
                "<tr><td>${escapeXml(row.category.displayName)}</td><td>${SmartBudgetAnalyzer.formatCurrency(row.spent)}</td><td>${SmartBudgetAnalyzer.formatCurrency(row.limit)}</td><td>${(row.utilizationRatio * 100).toInt()}%</td><td>$status</td></tr>"
            }

        val ledgerHtml = if (options.includeLedger) {
            val rows = if (expenses.isEmpty()) {
                """<tr><td colspan="5">No entries recorded for this month.</td></tr>"""
            } else {
                expenses.joinToString("") { exp ->
                    val typeText = when {
                        exp.isIncome && exp.recurring -> "Income • Rec"
                        exp.isIncome -> "Income (+)"
                        exp.recurring -> "Recurring"
                        else -> "Expense (−)"
                    }
                    val signedAmt = (if (exp.isIncome) "+" else "−") + SmartBudgetAnalyzer.formatCurrency(exp.amount)
                    val amtColor = if (exp.isIncome) "color:#0f5132;font-weight:bold;" else ""
                    "<tr><td>${escapeXml(MonthKey.formatShortDate(exp.dateMillis))}</td><td>${escapeXml(exp.title)}</td><td>${escapeXml(exp.categoryDisplayName())}</td><td>$typeText</td><td style='text-align:right;$amtColor'>$signedAmt</td></tr>"
                }
            }
            """<div class="section"><h2>Itemized Budget Ledger (${expenses.size} entries)</h2><table><thead><tr><th>Date</th><th>Description</th><th>Category</th><th>Type</th><th style='text-align:right'>Amount</th></tr></thead><tbody>$rows</tbody></table></div>"""
        } else ""

        val generatedDate = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date())
        return """
            <!DOCTYPE html>
            <html>
            <head>
            <meta charset="utf-8"/>
            <style>
              body { font-family: sans-serif; color: #181a18; margin: 24px; }
              .header { background: #0f5132; color: #fff; padding: 18px 20px; border-radius: 10px; }
              .header h1 { margin: 0 0 4px 0; font-size: 20px; }
              .header p { margin: 0; color: #d6f2e3; font-size: 12px; }
              .kpis { display: flex; gap: 10px; margin: 16px 0; }
              .kpi { flex: 1; background: #f7f5f0; border: 1px solid #d6d1c4; border-radius: 8px; padding: 10px; }
              .kpi-label { font-size: 10px; color: #5a615b; font-weight: bold; }
              .kpi-val { font-size: 16px; font-weight: bold; margin-top: 4px; }
              .section { margin-top: 18px; }
              h2 { font-size: 14px; color: #0f5132; border-bottom: 1px solid #d6d1c4; padding-bottom: 4px; }
              table { width: 100%; border-collapse: collapse; font-size: 11px; margin-top: 8px; }
              th { background: #0f5132; color: #fff; text-align: left; padding: 6px 8px; }
              td { padding: 6px 8px; border-bottom: 1px solid #e4e0d5; }
              tr:nth-child(even) td { background: #f7f5f0; }
            </style>
            </head>
            <body>
              <div class="header">
                <h1>LedgerWise Word Document Report (DOCX Layout)</h1>
                <p>${escapeXml(metrics.monthKey.displayLabel())} • Generated $generatedDate</p>
              </div>
              <div class="kpis">
                <div class="kpi"><div class="kpi-label">AVAILABLE (BASE+IN)</div><div class="kpi-val">${SmartBudgetAnalyzer.formatCurrency(metrics.monthlyBudget)}</div></div>
                <div class="kpi"><div class="kpi-label">INCOME ADDED</div><div class="kpi-val">+${SmartBudgetAnalyzer.formatCurrency(metrics.totalIncome)}</div></div>
                <div class="kpi"><div class="kpi-label">TOTAL SPENT</div><div class="kpi-val">−${SmartBudgetAnalyzer.formatCurrency(metrics.totalSpent)}</div></div>
                <div class="kpi"><div class="kpi-label">${if (metrics.remaining >= 0) "REMAINING" else "OVER BUDGET"}</div><div class="kpi-val">${SmartBudgetAnalyzer.formatCurrency(kotlin.math.abs(metrics.remaining))}</div></div>
              </div>
              $chartImgTag
              $insightsHtml
              <div class="section">
                <h2>Category Allocation</h2>
                <table><thead><tr><th>Category</th><th>Spent</th><th>Cap</th><th>Used</th><th>Status</th></tr></thead><tbody>$categoryRows</tbody></table>
              </div>
              $ledgerHtml
            </body>
            </html>
        """.trimIndent()
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, data: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(data)
        zip.closeEntry()
    }

    private fun buildContentTypesXml(hasChartImage: Boolean): String {
        val pngDefault = if (hasChartImage) """<Default Extension="png" ContentType="image/png"/>""" else ""
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  $pngDefault
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
</Types>"""
    }

    private fun buildRootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

    private fun buildDocumentRelsXml(hasChartImage: Boolean): String {
        val imageRel = if (hasChartImage) {
            """<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/chart.png"/>"""
        } else ""
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
  $imageRel
</Relationships>"""
    }

    private fun buildStylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:style w:type="paragraph" w:default="1" w:styleId="Normal">
    <w:name w:val="Normal"/>
    <w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri"/><w:sz w:val="21"/><w:color w:val="181A18"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="DocTitle">
    <w:name w:val="DocTitle"/>
    <w:pPr><w:spacing w:after="60"/></w:pPr>
    <w:rPr><w:b/><w:sz w:val="36"/><w:color w:val="0F5132"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="SectionHeading">
    <w:name w:val="SectionHeading"/>
    <w:pPr><w:spacing w:before="220" w:after="100"/></w:pPr>
    <w:rPr><w:b/><w:sz w:val="26"/><w:color w:val="0F5132"/></w:rPr>
  </w:style>
</w:styles>"""

    private fun buildDocumentXml(
        metrics: SmartMonthMetrics,
        expenses: List<ExpenseEntity>,
        aiReport: AiCoachingReport?,
        options: ReportExportOptions,
        hasChartImage: Boolean
    ): String {
        val generatedDate = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date())
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append(
            """<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" """ +
                """xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" """ +
                """xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" """ +
                """xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" """ +
                """xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture"><w:body>"""
        )

        // Title & Subtitle
        sb.append(paragraph("LedgerWise Monthly Budget Report", styleId = "DocTitle"))
        sb.append(paragraph("${metrics.monthKey.displayLabel()}  •  Generated $generatedDate", colorHex = "5A615B", sizeHalfPts = 20))

        // Executive KPI Table
        sb.append(paragraph("Executive Summary", styleId = "SectionHeading"))
        val kpiRows = listOf(
            listOf("Available (Base+In)", "Income Added", "Total Spent", if (metrics.remaining >= 0) "Remaining" else "Over Budget"),
            listOf(
                SmartBudgetAnalyzer.formatCurrency(metrics.monthlyBudget),
                "+" + SmartBudgetAnalyzer.formatCurrency(metrics.totalIncome),
                "−" + SmartBudgetAnalyzer.formatCurrency(metrics.totalSpent),
                SmartBudgetAnalyzer.formatCurrency(kotlin.math.abs(metrics.remaining))
            )
        )
        sb.append(buildTableXml(kpiRows, colWidths = listOf(2340, 2340, 2340, 2340), firstRowHeader = true))

        // Embedded Chart Image
        if (options.includeCharts && hasChartImage) {
            sb.append(paragraph("Visual Spending Breakdown", styleId = "SectionHeading"))
            sb.append(buildImageParagraphXml("rId2", cx = 5943600L, cy = 2575560L))
        }

        // Smart Insights
        if (options.includeSmartInsights) {
            sb.append(paragraph("Smart Insights & Coaching", styleId = "SectionHeading"))
            metrics.alerts.forEach { alert ->
                sb.append(paragraph("• ${alert.title}: ${alert.message}", spacingAfter = 80))
            }
            if (aiReport != null) {
                sb.append(paragraph("Gemini Coach — ${aiReport.headline}: ${aiReport.summary}", spacingAfter = 80, bold = true))
                aiReport.recommendations.forEach { rec ->
                    sb.append(paragraph("  – $rec", colorHex = "5A615B", sizeHalfPts = 19, spacingAfter = 60))
                }
            }
        }

        // Category Allocation Table
        sb.append(paragraph("Category Allocation", styleId = "SectionHeading"))
        val catRows = mutableListOf(listOf("Category", "Spent", "Monthly Cap", "Used", "Status"))
        metrics.categoryBreakdowns
            .filter { it.spent > 0.0 || it.limit > 0.0 }
            .forEach { row ->
                val statusLabel = when (row.status) {
                    BudgetHealthStatus.ON_TRACK -> "On Track"
                    BudgetHealthStatus.CAUTION -> "Near Cap"
                    BudgetHealthStatus.OVER_BUDGET -> "Over Cap"
                }
                catRows.add(
                    listOf(
                        row.category.displayName,
                        SmartBudgetAnalyzer.formatCurrency(row.spent),
                        SmartBudgetAnalyzer.formatCurrency(row.limit),
                        "${(row.utilizationRatio * 100).toInt()}%",
                        statusLabel
                    )
                )
            }
        sb.append(buildTableXml(catRows, colWidths = listOf(2600, 1750, 1750, 1300, 1960), firstRowHeader = true))

        // Itemized Budget Ledger Table
        if (options.includeLedger) {
            sb.append(paragraph("Itemized Budget Ledger (${expenses.size} entries)", styleId = "SectionHeading"))
            val ledgerRows = mutableListOf(listOf("Date", "Description", "Category", "Type", "Amount"))
            if (expenses.isEmpty()) {
                ledgerRows.add(listOf("-", "No entries recorded for this month", "-", "-", "$0.00"))
            } else {
                expenses.forEach { exp ->
                    val typeText = when {
                        exp.isIncome && exp.recurring -> "Income • Rec"
                        exp.isIncome -> "Income (+)"
                        exp.recurring -> "Recurring"
                        else -> "Expense (−)"
                    }
                    val signedAmt = (if (exp.isIncome) "+" else "−") + SmartBudgetAnalyzer.formatCurrency(exp.amount)
                    ledgerRows.add(
                        listOf(
                            MonthKey.formatShortDate(exp.dateMillis),
                            exp.title,
                            exp.categoryDisplayName(),
                            typeText,
                            signedAmt
                        )
                    )
                }
            }
            sb.append(buildTableXml(ledgerRows, colWidths = listOf(1400, 3460, 1650, 1350, 1500), firstRowHeader = true))
        }

        sb.append("""<w:sectPr><w:pgSz w:w="12240" w:h="15840"/><w:pgMar w:top="1080" w:right="1080" w:bottom="1080" w:left="1080"/></w:sectPr>""")
        sb.append("</w:body></w:document>")
        return sb.toString()
    }

    private fun paragraph(
        text: String,
        styleId: String? = null,
        bold: Boolean = false,
        colorHex: String? = null,
        sizeHalfPts: Int? = null,
        spacingAfter: Int = 80
    ): String {
        val styleXml = if (styleId != null) """<w:pStyle w:val="$styleId"/>""" else ""
        val boldXml = if (bold) "<w:b/>" else ""
        val colorXml = if (colorHex != null) """<w:color w:val="$colorHex"/>""" else ""
        val sizeXml = if (sizeHalfPts != null) """<w:sz w:val="$sizeHalfPts"/>""" else ""
        return """<w:p><w:pPr>$styleXml<w:spacing w:after="$spacingAfter"/></w:pPr><w:r><w:rPr>$boldXml$colorXml$sizeXml</w:rPr><w:t xml:space="preserve">${escapeXml(text)}</w:t></w:r></w:p>"""
    }

    private fun buildImageParagraphXml(relId: String, cx: Long, cy: Long): String {
        return """<w:p><w:pPr><w:spacing w:after="160"/></w:pPr><w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0"><wp:extent cx="$cx" cy="$cy"/><wp:docPr id="1" name="SpendingChart"/><a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture"><pic:pic><pic:nvPicPr><pic:cNvPr id="1" name="chart.png"/><pic:cNvPicPr/></pic:nvPicPr><pic:blipFill><a:blip r:embed="$relId"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill><pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr></pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>"""
    }

    private fun buildTableXml(
        rows: List<List<String>>,
        colWidths: List<Int>,
        firstRowHeader: Boolean
    ): String {
        val sb = StringBuilder()
        sb.append(
            """<w:tbl><w:tblPr><w:tblW w:w="9360" w:type="dxa"/><w:tblBorders>""" +
                """<w:top w:val="single" w:sz="4" w:space="0" w:color="D6D1C4"/>""" +
                """<w:bottom w:val="single" w:sz="4" w:space="0" w:color="D6D1C4"/>""" +
                """<w:insideH w:val="single" w:sz="4" w:space="0" w:color="E4E0D5"/>""" +
                """</w:tblBorders></w:tblPr>"""
        )
        rows.forEachIndexed { rowIndex, cells ->
            val isHeader = firstRowHeader && rowIndex == 0
            val fillHex = when {
                isHeader -> "0F5132"
                rowIndex % 2 == 0 -> "F7F5F0"
                else -> "FFFFFF"
            }
            sb.append("<w:tr>")
            cells.forEachIndexed { colIndex, cellText ->
                val width = colWidths.getOrElse(colIndex) { 1800 }
                val textColor = if (isHeader) "FFFFFF" else "181A18"
                val boldTag = if (isHeader) "<w:b/>" else ""
                sb.append(
                    """<w:tc><w:tcPr><w:tcW w:w="$width" w:type="dxa"/><w:shd w:val="clear" w:color="auto" w:fill="$fillHex"/>""" +
                        """<w:tcMar><w:top w:w="90" w:type="dxa"/><w:bottom w:w="90" w:type="dxa"/><w:left w:w="120" w:type="dxa"/><w:right w:w="120" w:type="dxa"/></w:tcMar></w:tcPr>""" +
                        """<w:p><w:pPr><w:spacing w:after="0"/></w:pPr><w:r><w:rPr>$boldTag<w:color w:val="$textColor"/><w:sz w:val="19"/></w:rPr><w:t xml:space="preserve">${escapeXml(cellText)}</w:t></w:r></w:p></w:tc>"""
                )
            }
            sb.append("</w:tr>")
        }
        sb.append("</w:tbl>")
        return sb.toString()
    }

    internal fun escapeXml(input: String): String {
        return input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}
