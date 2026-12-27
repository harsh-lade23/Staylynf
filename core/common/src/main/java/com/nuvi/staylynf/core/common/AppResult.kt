package com.nuvi.staylynf.core.common

import java.text.NumberFormat
import java.util.Locale

/**
 * Standard result wrapper for repository & network operations across StayLynf.
 */
sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Error(
        val message: String,
        val cause: Throwable? = null,
    ) : AppResult<Nothing>
}

/**
 * Formats amounts using Indian Rupee grouping (e.g., 142500.0 -> "₹1,42,500").
 */
object IndianCurrencyFormatter {
    private val indianLocale: Locale = Locale.Builder()
        .setLanguage("en")
        .setRegion("IN")
        .build()

    fun format(amount: Double, showDecimals: Boolean = false): String {
        val formatter = NumberFormat.getCurrencyInstance(indianLocale).apply {
            maximumFractionDigits = if (showDecimals) 2 else 0
            minimumFractionDigits = if (showDecimals) 2 else 0
        }
        return formatter.format(amount)
    }
}
