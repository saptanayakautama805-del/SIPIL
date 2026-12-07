package com.example.core

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object Formatters {
    private val indonesiaLocale = Locale.forLanguageTag("id-ID")
    private val currencyFormat = NumberFormat.getNumberInstance(indonesiaLocale)
    private val dateFormat = SimpleDateFormat("dd MMM yyyy", indonesiaLocale)
    private val dateTimeFormat = SimpleDateFormat("dd MMM yyyy HH:mm", indonesiaLocale)

    fun formatIdr(amount: Double): String {
        val rounded = amount.roundToLong()
        return "Rp ${currencyFormat.format(rounded)}"
    }

    fun formatCompactIdr(amount: Double): String {
        return when {
            amount >= 1_000_000_000.0 -> String.format(Locale.US, "Rp %.2f M", amount / 1_000_000_000.0)
            amount >= 1_000_000.0 -> String.format(Locale.US, "Rp %.1f Jt", amount / 1_000_000.0)
            else -> formatIdr(amount)
        }
    }

    fun formatDecimal(value: Double, decimals: Int = 2): String =
        String.format(Locale.US, "%.${decimals}f", value)

    fun formatDate(epochMs: Long): String = dateFormat.format(Date(epochMs))

    fun formatDateTime(epochMs: Long): String = dateTimeFormat.format(Date(epochMs))
}
