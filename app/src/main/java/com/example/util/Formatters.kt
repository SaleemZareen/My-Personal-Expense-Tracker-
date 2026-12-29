package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

enum class PeriodFilter(val label: String) {
    TODAY("Today"),
    THIS_WEEK("This Week"),
    THIS_MONTH("Monthly"),
    LAST_MONTH("Last Month"),
    QUARTERLY("Quarterly"),
    HALF_YEARLY("Half Yearly"),
    THIS_YEAR("Yearly"),
    LAST_YEAR("Last Year"),
    ALL_TIME("All Time"),
    CUSTOM("Custom")
}

data class DateRange(val startMillis: Long, val endMillis: Long)

data class CurrencyOption(val code: String, val symbol: String, val name: String)

object SupportedCurrencies {
    val list = listOf(
        CurrencyOption("PKR", "Rs.", "Pakistani Rupee"),
        CurrencyOption("USD", "$", "US Dollar"),
        CurrencyOption("EUR", "€", "Euro"),
        CurrencyOption("GBP", "£", "British Pound"),
        CurrencyOption("AED", "AED", "UAE Dirham"),
        CurrencyOption("SAR", "SAR", "Saudi Riyal"),
        CurrencyOption("CAD", "C$", "Canadian Dollar"),
        CurrencyOption("AUD", "A$", "Australian Dollar")
    )
}

object Formatters {
    fun formatAmount(
        value: Double,
        symbol: String = "Rs.",
        numberFormat: String = "PK",
        showDecimals: Boolean = true,
        includeSign: Boolean = false,
        hidden: Boolean = false
    ): String = formatAmountWithPrecision(
        value = value,
        symbol = symbol,
        numberFormat = numberFormat,
        decimalPlaces = if (showDecimals) 2 else 0,
        stripZeroDecimals = showDecimals,
        includeSign = includeSign,
        hidden = hidden
    )

    fun formatAmountWithPrecision(
        value: Double,
        symbol: String = "Rs.",
        numberFormat: String = "PK",
        decimalPlaces: Int = 2,
        stripZeroDecimals: Boolean = false,
        includeSign: Boolean = false,
        hidden: Boolean = false
    ): String {
        if (hidden) return "$symbol ••••••"
        val places = decimalPlaces.coerceIn(0, 3)
        val isNegative = value < -0.0001
        val absVal = abs(value)
        val factor = when (places) {
            0 -> 1.0
            1 -> 10.0
            2 -> 100.0
            else -> 1000.0
        }
        val roundedScaled = round(absVal * factor)
        val effectivePlaces = if (places > 0 && stripZeroDecimals && (roundedScaled % factor) == 0.0) 0 else places
        val formattedNumber = if (numberFormat == "PK") {
            formatSouthAsian(absVal, effectivePlaces)
        } else {
            val pattern = if (effectivePlaces > 0) "#,##0." + "0".repeat(effectivePlaces) else "#,##0"
            DecimalFormat(pattern, DecimalFormatSymbols(Locale.US)).format(absVal)
        }
        val sign = when {
            isNegative -> "-"
            includeSign && absVal > 0.0001 -> "+"
            else -> ""
        }
        return "$sign$symbol $formattedNumber"
    }

    private fun formatSouthAsian(value: Double, decimalPlaces: Int): String {
        val places = decimalPlaces.coerceIn(0, 3)
        val rounded = String.format(Locale.US, "%.${places}f", value)
        val parts = rounded.split(".")
        val intPart = parts[0]
        val fracPart = if (parts.size > 1 && places > 0) ".${parts[1]}" else ""

        if (intPart.length <= 3) return intPart + fracPart
        val lastThree = intPart.takeLast(3)
        val remaining = intPart.dropLast(3)
        val grouped = buildString {
            for (i in remaining.indices) {
                append(remaining[i])
                val posFromRight = remaining.length - 1 - i
                if (posFromRight > 0 && posFromRight % 2 == 0) {
                    append(',')
                }
            }
        }
        return "$grouped,$lastThree$fracPart"
    }

    fun formatCompactAmount(value: Double, symbol: String = "Rs."): String {
        val absVal = abs(value)
        val sign = if (value < 0) "-" else ""
        return when {
            absVal >= 10_000_000 -> "$sign$symbol ${String.format(Locale.US, "%.1f", absVal / 10_000_000)}Cr"
            absVal >= 100_000 -> "$sign$symbol ${String.format(Locale.US, "%.1f", absVal / 100_000)}L"
            absVal >= 1_000 -> "$sign$symbol ${String.format(Locale.US, "%.1f", absVal / 1_000)}K"
            else -> "$sign$symbol ${String.format(Locale.US, "%.0f", absVal)}"
        }
    }

    fun formatDate(millis: Long, pattern: String = "dd MMM yyyy"): String {
        return try {
            SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
        } catch (_: Exception) {
            SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))
        }
    }

    fun formatMonthYear(millis: Long): String {
        return SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(Date(millis))
    }

    fun formatShortMonth(millis: Long): String {
        return SimpleDateFormat("MMM", Locale.getDefault()).format(Date(millis))
    }

    fun formatTimeNow(): String {
        return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
    }

    fun periodDateRange(
        period: PeriodFilter,
        customStart: Long? = null,
        customEnd: Long? = null
    ): DateRange {
        val cal = Calendar.getInstance()
        val endOfDay = { c: Calendar ->
            c.set(Calendar.HOUR_OF_DAY, 23)
            c.set(Calendar.MINUTE, 59)
            c.set(Calendar.SECOND, 59)
            c.set(Calendar.MILLISECOND, 999)
            c.timeInMillis
        }
        val startOfDay = { c: Calendar ->
            c.set(Calendar.HOUR_OF_DAY, 0)
            c.set(Calendar.MINUTE, 0)
            c.set(Calendar.SECOND, 0)
            c.set(Calendar.MILLISECOND, 0)
            c.timeInMillis
        }

        return when (period) {
            PeriodFilter.TODAY -> {
                val s = startOfDay(cal.clone() as Calendar)
                val e = endOfDay(cal.clone() as Calendar)
                DateRange(s, e)
            }
            PeriodFilter.THIS_WEEK -> {
                val sCal = cal.clone() as Calendar
                sCal.set(Calendar.DAY_OF_WEEK, sCal.firstDayOfWeek)
                val s = startOfDay(sCal)
                val eCal = sCal.clone() as Calendar
                eCal.add(Calendar.DAY_OF_YEAR, 6)
                val e = endOfDay(eCal)
                DateRange(s, e)
            }
            PeriodFilter.THIS_MONTH -> {
                val sCal = cal.clone() as Calendar
                sCal.set(Calendar.DAY_OF_MONTH, 1)
                val s = startOfDay(sCal)
                val eCal = cal.clone() as Calendar
                eCal.set(Calendar.DAY_OF_MONTH, eCal.getActualMaximum(Calendar.DAY_OF_MONTH))
                val e = endOfDay(eCal)
                DateRange(s, e)
            }
            PeriodFilter.LAST_MONTH -> {
                val sCal = cal.clone() as Calendar
                sCal.add(Calendar.MONTH, -1)
                sCal.set(Calendar.DAY_OF_MONTH, 1)
                val s = startOfDay(sCal)
                val eCal = sCal.clone() as Calendar
                eCal.set(Calendar.DAY_OF_MONTH, eCal.getActualMaximum(Calendar.DAY_OF_MONTH))
                val e = endOfDay(eCal)
                DateRange(s, e)
            }
            PeriodFilter.QUARTERLY -> {
                val qStartMonth = (cal.get(Calendar.MONTH) / 3) * 3
                val sCal = cal.clone() as Calendar
                sCal.set(Calendar.MONTH, qStartMonth)
                sCal.set(Calendar.DAY_OF_MONTH, 1)
                val s = startOfDay(sCal)
                val eCal = sCal.clone() as Calendar
                eCal.add(Calendar.MONTH, 2)
                eCal.set(Calendar.DAY_OF_MONTH, eCal.getActualMaximum(Calendar.DAY_OF_MONTH))
                val e = endOfDay(eCal)
                DateRange(s, e)
            }
            PeriodFilter.HALF_YEARLY -> {
                val hStartMonth = if (cal.get(Calendar.MONTH) < 6) Calendar.JANUARY else Calendar.JULY
                val sCal = cal.clone() as Calendar
                sCal.set(Calendar.MONTH, hStartMonth)
                sCal.set(Calendar.DAY_OF_MONTH, 1)
                val s = startOfDay(sCal)
                val eCal = sCal.clone() as Calendar
                eCal.add(Calendar.MONTH, 5)
                eCal.set(Calendar.DAY_OF_MONTH, eCal.getActualMaximum(Calendar.DAY_OF_MONTH))
                val e = endOfDay(eCal)
                DateRange(s, e)
            }
            PeriodFilter.THIS_YEAR -> {
                val sCal = cal.clone() as Calendar
                sCal.set(Calendar.MONTH, Calendar.JANUARY)
                sCal.set(Calendar.DAY_OF_MONTH, 1)
                val s = startOfDay(sCal)
                val eCal = cal.clone() as Calendar
                eCal.set(Calendar.MONTH, Calendar.DECEMBER)
                eCal.set(Calendar.DAY_OF_MONTH, 31)
                val e = endOfDay(eCal)
                DateRange(s, e)
            }
            PeriodFilter.LAST_YEAR -> {
                val sCal = cal.clone() as Calendar
                sCal.add(Calendar.YEAR, -1)
                sCal.set(Calendar.MONTH, Calendar.JANUARY)
                sCal.set(Calendar.DAY_OF_MONTH, 1)
                val s = startOfDay(sCal)
                val eCal = sCal.clone() as Calendar
                eCal.set(Calendar.MONTH, Calendar.DECEMBER)
                eCal.set(Calendar.DAY_OF_MONTH, 31)
                val e = endOfDay(eCal)
                DateRange(s, e)
            }
            PeriodFilter.ALL_TIME -> DateRange(0L, Long.MAX_VALUE / 2)
            PeriodFilter.CUSTOM -> DateRange(
                customStart ?: startOfDay(cal.clone() as Calendar),
                customEnd ?: endOfDay(cal.clone() as Calendar)
            )
        }
    }

    fun monthDateRange(year: Int, monthZeroBased: Int): DateRange {
        val sCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val eCal = (sCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return DateRange(sCal.timeInMillis, eCal.timeInMillis)
    }

    fun startOfCurrentMonth(): Long = periodDateRange(PeriodFilter.THIS_MONTH).startMillis
    fun endOfCurrentMonth(): Long = periodDateRange(PeriodFilter.THIS_MONTH).endMillis
    fun startOfCurrentQuarter(): Long = periodDateRange(PeriodFilter.QUARTERLY).startMillis
    fun endOfCurrentQuarter(): Long = periodDateRange(PeriodFilter.QUARTERLY).endMillis
    fun startOfCurrentHalfYear(): Long = periodDateRange(PeriodFilter.HALF_YEARLY).startMillis
    fun endOfCurrentHalfYear(): Long = periodDateRange(PeriodFilter.HALF_YEARLY).endMillis
    fun startOfCurrentYear(): Long = periodDateRange(PeriodFilter.THIS_YEAR).startMillis
    fun endOfCurrentYear(): Long = periodDateRange(PeriodFilter.THIS_YEAR).endMillis

    fun monthKey(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return "${cal.get(Calendar.YEAR)}-${String.format(Locale.US, "%02d", cal.get(Calendar.MONTH) + 1)}"
    }

    fun parseFlexibleDate(raw: String): Long? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return null
        // Check Excel serial date number
        val asDouble = cleaned.toDoubleOrNull()
        if (asDouble != null && asDouble.isFinite() && asDouble > 20000.0 && asDouble < 80000.0) {
            // Excel epoch: 1899-12-30 local noon to avoid DST boundary drift
            val cal = Calendar.getInstance().apply {
                clear()
                set(1899, Calendar.DECEMBER, 30, 12, 0, 0)
                add(Calendar.DAY_OF_YEAR, asDouble.toInt())
            }
            return cal.timeInMillis
        }
        val patterns = listOf(
            "yyyy-MM-dd HH:mm:ss",
            "dd/MM/yyyy HH:mm:ss",
            "dd MMM yyyy HH:mm",
            "yyyy-MM-dd",
            "dd/MM/yyyy",
            "dd-MM-yyyy",
            "MM/dd/yyyy",
            "d/M/yyyy",
            "d-M-yyyy",
            "dd MMM yyyy",
            "dd-MMM-yyyy",
            "dd MMM, yyyy",
            "yyyy/MM/dd",
            "EEE MMM dd HH:mm:ss zzz yyyy"
        )
        for (p in patterns) {
            try {
                val sdf = SimpleDateFormat(p, Locale.US)
                sdf.isLenient = false
                val parsed = sdf.parse(cleaned)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return null
    }
}
