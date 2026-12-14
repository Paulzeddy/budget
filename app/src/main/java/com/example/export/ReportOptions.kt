package com.example.export

data class ReportExportOptions(
    val includeCharts: Boolean = true,
    val includeSmartInsights: Boolean = true,
    val includeLedger: Boolean = true
)
