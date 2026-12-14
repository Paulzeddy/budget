package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class MonthKey(
    val year: Int,
    val month: Int // 1..12
) : Comparable<MonthKey> {

    val storageKey: String
        get() = String.format(Locale.US, "%04d-%02d", year, month)

    fun displayLabel(): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun shortLabel(): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMM yy", Locale.getDefault()).format(cal.time)
    }

    fun previous(): MonthKey {
        return if (month == 1) MonthKey(year - 1, 12) else MonthKey(year, month - 1)
    }

    fun next(): MonthKey {
        return if (month == 12) MonthKey(year + 1, 1) else MonthKey(year, month + 1)
    }

    fun daysInMonth(): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun elapsedDaysInMonth(nowMillis: Long = System.currentTimeMillis()): Int {
        val current = fromMillis(nowMillis)
        return when {
            this < current -> daysInMonth()
            this > current -> 1
            else -> {
                val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
                cal.get(Calendar.DAY_OF_MONTH).coerceIn(1, daysInMonth())
            }
        }
    }

    fun defaultTimestampMillis(dayOfMonth: Int = 15): Long {
        val now = Calendar.getInstance()
        val current = fromMillis(now.timeInMillis)
        return if (this == current) {
            now.timeInMillis
        } else {
            Calendar.getInstance().apply {
                clear()
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month - 1)
                set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceIn(1, daysInMonth()))
                set(Calendar.HOUR_OF_DAY, 12)
            }.timeInMillis
        }
    }

    fun recentWindow(count: Int): List<MonthKey> {
        val result = mutableListOf<MonthKey>()
        var cursor = this
        repeat(count) {
            result.add(cursor)
            cursor = cursor.previous()
        }
        return result.reversed()
    }

    override fun compareTo(other: MonthKey): Int {
        return if (year != other.year) year.compareTo(other.year) else month.compareTo(other.month)
    }

    companion object {
        fun current(nowMillis: Long = System.currentTimeMillis()): MonthKey = fromMillis(nowMillis)

        fun fromMillis(millis: Long): MonthKey {
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            return MonthKey(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1
            )
        }

        fun parse(key: String): MonthKey {
            val parts = key.split("-")
            if (parts.size == 2) {
                val y = parts[0].toIntOrNull()
                val m = parts[1].toIntOrNull()
                if (y != null && m != null && m in 1..12) {
                    return MonthKey(y, m)
                }
            }
            return current()
        }

        fun formatShortDate(millis: Long): String {
            return SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
        }

        fun formatFullDate(millis: Long): String {
            return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))
        }

        fun dayOfMonth(millis: Long): Int {
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            return cal.get(Calendar.DAY_OF_MONTH)
        }
    }
}
