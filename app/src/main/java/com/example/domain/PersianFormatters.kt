package com.example.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PersianFormatters {

    private val numberFormat: DecimalFormat = DecimalFormat(
        "#,###",
        DecimalFormatSymbols(Locale.US)
    )

    private val timeFormat = SimpleDateFormat("HH:mm - yyyy/MM/dd", Locale.US)

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val mapped = when (ch) {
                '0' -> '۰'
                '1' -> '۱'
                '2' -> '۲'
                '3' -> '۳'
                '4' -> '۴'
                '5' -> '۵'
                '6' -> '۶'
                '7' -> '۷'
                '8' -> '۸'
                '9' -> '۹'
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString()
    }

    fun formatAmount(amount: Long): String {
        val formatted = numberFormat.format(amount)
        return toPersianDigits(formatted)
    }

    fun formatTimestamp(epochMillis: Long): String {
        val formatted = timeFormat.format(Date(epochMillis))
        return toPersianDigits(formatted)
    }

    fun generateUniqueTomanAmount(
        baseAmountToman: Long,
        existingPendingAmounts: Set<Long>
    ): Long {
        val safeBase = baseAmountToman.coerceAtLeast(1000L)
        for (attempt in 0 until 80) {
            val offset = (111..989).random().toLong()
            val candidate = safeBase + offset
            if (candidate !in existingPendingAmounts) {
                return candidate
            }
        }
        var fallback = safeBase + 101L
        while (fallback in existingPendingAmounts) {
            fallback++
        }
        return fallback
    }

    fun formatTelegramInvoiceText(
        orderId: Long,
        customerName: String,
        telegramUsername: String,
        uniqueAmountToman: Long,
        statusLabel: String
    ): String {
        val cleanUser = telegramUsername.trim().let {
            if (it.isBlank()) "مهمان" else if (it.startsWith("@")) it else "@$it"
        }
        return buildString {
            appendLine("🧾 فاکتور پرداخت کارت به کارت | رسیدبان")
            appendLine("━━━━━━━━━━━━━━")
            appendLine("• شماره سفارش: #${toPersianDigits(orderId.toString())}")
            appendLine("• خریدار: $customerName ($cleanUser)")
            appendLine("• مبلغ دقیق واریز: ${formatAmount(uniqueAmountToman)} تومان")
            appendLine("• معادل ریالی: ${formatAmount(uniqueAmountToman * 10L)} ریال")
            appendLine("• وضعیت: $statusLabel")
            appendLine("━━━━━━━━━━━━━━")
            append("⚠️ لطفاً دقیقاً همین مبلغ یکتا را کارت به کارت کنید تا پرداخت شما به‌صورت خودکار تایید شود.")
        }
    }
}
