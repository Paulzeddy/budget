package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.smart.SmartBudgetAnalyzer
import com.example.export.ReportChartRenderer
import com.example.export.ReportExportOptions
import com.example.ui.BudgetUiState
import com.example.ui.components.MonthHeaderBar
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun ReportsScreen(
    uiState: BudgetUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onEditBudget: () -> Unit,
    onUpdateOptions: (ReportExportOptions) -> Unit,
    onPrintPdf: () -> Unit,
    onSavePdf: () -> Unit,
    onSharePdf: () -> Unit,
    onPrintDocx: () -> Unit,
    onSaveDocx: () -> Unit,
    onShareDocx: () -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = uiState.metrics
    val options = uiState.reportOptions

    val previewBitmap: Bitmap = remember(metrics, options.includeCharts) {
        ReportChartRenderer.renderSummaryChartBitmap(metrics)
    }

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

            if (uiState.isExporting) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            // Live Report Preview Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shadowElevation = 1.dp
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Report Preview • ${uiState.selectedMonth.displayLabel()}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${uiState.expenses.size} entries • +${SmartBudgetAnalyzer.formatCompactCurrency(metrics.totalIncome)} income • −${SmartBudgetAnalyzer.formatCurrency(metrics.totalSpent)} spent (${SmartBudgetAnalyzer.formatCurrency(metrics.remaining)} left)",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.primary
                        )

                        if (options.includeCharts) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Image(
                                bitmap = previewBitmap.asImageBitmap(),
                                contentDescription = "Embedded report chart preview",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                            )
                        }
                    }
                }
            }

            // Report Sections Configuration
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Report Sections",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        ReportToggleRow(
                            title = "Visual Charts",
                            subtitle = "Embed spending donut & category cap bars",
                            checked = options.includeCharts,
                            onCheckedChange = { onUpdateOptions(options.copy(includeCharts = it)) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ReportToggleRow(
                            title = "Smart Insights & Coaching",
                            subtitle = "Include pace forecasts, alerts, and summary",
                            checked = options.includeSmartInsights,
                            onCheckedChange = { onUpdateOptions(options.copy(includeSmartInsights = it)) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ReportToggleRow(
                            title = "Itemized Expense Ledger",
                            subtitle = "Include full table of all ${uiState.expenses.size} entries",
                            checked = options.includeLedger,
                            onCheckedChange = { onUpdateOptions(options.copy(includeLedger = it)) }
                        )
                    }
                }
            }

            // PDF Export & Print Card
            item {
                FormatActionCard(
                    title = "PDF Report (.pdf)",
                    subtitle = "Print-ready multi-page A4 document with crisp vector charts and paginated tables",
                    icon = Icons.Rounded.PictureAsPdf,
                    accentColor = MaterialTheme.colorScheme.primary,
                    printTag = "print_pdf_button",
                    saveTag = "export_pdf_button",
                    shareTag = "share_pdf_button",
                    onPrint = onPrintPdf,
                    onSave = onSavePdf,
                    onShare = onSharePdf
                )
            }

            // DOCX Export & Print Card
            item {
                FormatActionCard(
                    title = "Word Document (.docx)",
                    subtitle = "Editable Office Open XML document with styled KPI tables, embedded chart, and itemized ledger",
                    icon = Icons.Rounded.Description,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    printTag = "print_docx_button",
                    saveTag = "export_docx_button",
                    shareTag = "share_docx_button",
                    onPrint = onPrintDocx,
                    onSave = onSaveDocx,
                    onShare = onShareDocx
                )
            }
        }
    }
}

@Composable
private fun ReportToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun FormatActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: androidx.compose.ui.graphics.Color,
    printTag: String,
    saveTag: String,
    shareTag: String,
    onPrint: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onPrint,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    modifier = Modifier
                        .weight(1f)
                        .testTag(printTag)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Print,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Print")
                }

                OutlinedButton(
                    onClick = onSave,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(saveTag)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save")
                }

                OutlinedButton(
                    onClick = onShare,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(shareTag)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }
    }
}
