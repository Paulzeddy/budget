package com.example.export

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.data.smart.BudgetHealthStatus
import com.example.data.smart.SmartBudgetAnalyzer
import com.example.data.smart.SmartMonthMetrics
import kotlin.math.min

object ReportChartRenderer {

    fun renderSummaryChartBitmap(metrics: SmartMonthMetrics): Bitmap {
        val width = 1200
        val height = 520
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#FFFFFF"))

        drawChartsOnCanvas(
            canvas = canvas,
            bounds = RectF(16f, 16f, (width - 16).toFloat(), (height - 16).toFloat()),
            metrics = metrics,
            scale = 2.0f
        )
        return bitmap
    }

    fun drawChartsOnCanvas(
        canvas: Canvas,
        bounds: RectF,
        metrics: SmartMonthMetrics,
        scale: Float = 1.0f
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F7F5F0")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D6D1C4")
            style = Paint.Style.STROKE
            strokeWidth = 1f * scale
        }
        canvas.drawRoundRect(bounds, 10f * scale, 10f * scale, bgPaint)
        canvas.drawRoundRect(bounds, 10f * scale, 10f * scale, borderPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#181A18")
            textSize = 11f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A615B")
            textSize = 8.5f * scale
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#181A18")
            textSize = 9f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val active = metrics.categoryBreakdowns.filter { it.spent > 0.0 }
        val leftWidth = bounds.width() * 0.44f
        val pad = 14f * scale

        // Left: Donut Chart
        canvas.drawText("Spending Distribution", bounds.left + pad, bounds.top + pad + 8f * scale, titlePaint)

        val donutCenterX = bounds.left + leftWidth * 0.5f
        val donutCenterY = bounds.top + bounds.height() * 0.56f
        val radius = min(leftWidth * 0.34f, bounds.height() * 0.32f)
        val strokeW = radius * 0.38f
        val arcRect = RectF(
            donutCenterX - radius,
            donutCenterY - radius,
            donutCenterX + radius,
            donutCenterY + radius
        )

        if (active.isEmpty() || metrics.totalSpent <= 0.0) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D6D1C4")
                style = Paint.Style.STROKE
                strokeWidth = strokeW
            }
            canvas.drawCircle(donutCenterX, donutCenterY, radius, emptyPaint)
        } else {
            var startAngle = -90f
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                strokeCap = Paint.Cap.BUTT
            }
            active.forEach { item ->
                val sweep = (item.shareOfTotalSpend * 360f).coerceAtLeast(2f)
                arcPaint.color = item.category.colorInt
                canvas.drawArc(arcRect, startAngle, sweep - 1.5f, false, arcPaint)
                startAngle += sweep
            }
        }

        val centerLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A615B")
            textSize = 7.5f * scale
            textAlign = Paint.Align.CENTER
        }
        val centerAmountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F5132")
            textSize = 10.5f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("TOTAL SPENT", donutCenterX, donutCenterY - 4f * scale, centerLabelPaint)
        canvas.drawText(
            SmartBudgetAnalyzer.formatCompactCurrency(metrics.totalSpent),
            donutCenterX,
            donutCenterY + 10f * scale,
            centerAmountPaint
        )

        // Divider
        val dividerX = bounds.left + leftWidth
        canvas.drawLine(
            dividerX,
            bounds.top + pad,
            dividerX,
            bounds.bottom - pad,
            borderPaint
        )

        // Right: Top Category Bars vs Cap
        val rightLeft = dividerX + pad
        val rightRight = bounds.right - pad
        canvas.drawText("Category Spend vs. Monthly Cap", rightLeft, bounds.top + pad + 8f * scale, titlePaint)

        val topCats = metrics.categoryBreakdowns.take(6)
        val listTop = bounds.top + pad + 22f * scale
        val availableH = (bounds.bottom - pad) - listTop
        val rowH = availableH / topCats.size.coerceAtLeast(1)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E4E0D5")
            style = Paint.Style.FILL
        }
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        topCats.forEachIndexed { idx, item ->
            val y = listTop + idx * rowH
            val labelText = item.category.displayName
            val amountText = "${SmartBudgetAnalyzer.formatCurrency(item.spent)} / ${SmartBudgetAnalyzer.formatCompactCurrency(item.limit)}"

            canvas.drawText(labelText, rightLeft, y + 9f * scale, subPaint)
            valuePaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(amountText, rightRight, y + 9f * scale, valuePaint)
            valuePaint.textAlign = Paint.Align.LEFT

            val barTop = y + 13f * scale
            val barBottom = (barTop + 6.5f * scale).coerceAtMost(y + rowH - 3f * scale)
            val barW = (rightRight - rightLeft).coerceAtLeast(10f)
            val trackRect = RectF(rightLeft, barTop, rightRight, barBottom)
            canvas.drawRoundRect(trackRect, 3f * scale, 3f * scale, trackPaint)

            val ratio = item.utilizationRatio.coerceIn(0f, 1f)
            if (ratio > 0f) {
                barPaint.color = when (item.status) {
                    BudgetHealthStatus.OVER_BUDGET -> Color.parseColor("#DC2626")
                    BudgetHealthStatus.CAUTION -> Color.parseColor("#D97706")
                    BudgetHealthStatus.ON_TRACK -> item.category.colorInt
                }
                val fillRect = RectF(rightLeft, barTop, rightLeft + barW * ratio, barBottom)
                canvas.drawRoundRect(fillRect, 3f * scale, 3f * scale, barPaint)
            }
        }
    }
}
