package com.example.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object FormatUtils {
    private val indoLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()

    private val idrFormat: DecimalFormat by lazy {
        val symbols = DecimalFormatSymbols(indoLocale).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }
        DecimalFormat("#,###", symbols)
    }

    fun formatRupiah(amount: Long, showPlus: Boolean = false): String {
        val formatted = idrFormat.format(abs(amount))
        return when {
            amount < 0L -> "-Rp$formatted"
            showPlus && amount > 0L -> "+Rp$formatted"
            else -> "Rp$formatted"
        }
    }

    fun formatCompactRupiah(amount: Long): String {
        val absVal = abs(amount).toDouble()
        val prefix = if (amount < 0L) "-Rp" else "Rp"
        return when {
            absVal >= 1_000_000_000.0 -> {
                val v = absVal / 1_000_000_000.0
                "${prefix}${formatOneDecimal(v)} M"
            }
            absVal >= 1_000_000.0 -> {
                val v = absVal / 1_000_000.0
                "${prefix}${formatOneDecimal(v)} jt"
            }
            absVal >= 1_000.0 -> {
                val v = absVal / 1_000.0
                "${prefix}${formatOneDecimal(v)} rb"
            }
            else -> "${prefix}${abs(amount)}"
        }
    }

    private fun formatOneDecimal(value: Double): String {
        val rounded = Math.round(value * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toLong().toString()
        } else {
            rounded.toString().replace('.', ',')
        }
    }

    fun formatDigitsInput(raw: String): String {
        val digits = raw.filter { it.isDigit() }.take(12)
        if (digits.isEmpty()) return ""
        val value = digits.toLongOrNull() ?: return ""
        return idrFormat.format(value)
    }

    fun parseRupiahDigits(raw: String): Long =
        raw.filter { it.isDigit() }.toLongOrNull() ?: 0L

    fun formatDateShort(millis: Long): String =
        SimpleDateFormat("dd MMM yyyy", indoLocale).format(Date(millis))

    fun formatDayHeader(millis: Long): String {
        val target = Calendar.getInstance().apply { timeInMillis = millis }
        val today = Calendar.getInstance()
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        return when {
            isSameDay(target, today) -> "Hari ini"
            isSameDay(target, yesterday) -> "Kemarin"
            else -> SimpleDateFormat("EEEE, dd MMM yyyy", indoLocale).format(Date(millis))
        }
    }

    fun formatMonthYear(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", indoLocale).format(cal.time)
    }

    fun formatMonthShort(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMM", indoLocale).format(cal.time)
    }

    fun formatDayShort(millis: Long): String =
        SimpleDateFormat("dd/MM", indoLocale).format(Date(millis))

    fun formatDayNameShort(millis: Long): String =
        SimpleDateFormat("EEE", indoLocale).format(Date(millis)).take(3)

    fun periodKey(year: Int, monthZeroBased: Int): String =
        String.format(Locale.US, "%04d-%02d", year, monthZeroBased + 1)

    fun currentPeriodKey(): String {
        val cal = Calendar.getInstance()
        return periodKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
    }

    fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    fun parseColor(hex: String, fallback: Color = Color(0xFF059669)): Color {
        return try {
            Color(android.graphics.Color.parseColor(hex))
        } catch (_: Exception) {
            fallback
        }
    }

    fun categoryIcon(iconKey: String): ImageVector = when (iconKey) {
        "restaurant" -> Icons.Rounded.Restaurant
        "directions_car" -> Icons.Rounded.DirectionsCar
        "movie" -> Icons.Rounded.Movie
        "account_balance" -> Icons.Rounded.AccountBalance
        "credit_card" -> Icons.Rounded.CreditCard
        "shopping_bag" -> Icons.Rounded.ShoppingBag
        "receipt_long" -> Icons.Rounded.ReceiptLong
        "payments" -> Icons.Rounded.Payments
        "work" -> Icons.Rounded.Work
        "storefront" -> Icons.Rounded.Storefront
        "trending_up" -> Icons.Rounded.TrendingUp
        "savings" -> Icons.Rounded.Savings
        "coffee" -> Icons.Rounded.LocalCafe
        "medical_services" -> Icons.Rounded.MedicalServices
        "school" -> Icons.Rounded.School
        "home" -> Icons.Rounded.Home
        "pets" -> Icons.Rounded.Pets
        "flight" -> Icons.Rounded.Flight
        "card_giftcard" -> Icons.Rounded.CardGiftcard
        "event_repeat" -> Icons.Rounded.EventRepeat
        else -> Icons.Rounded.Category
    }

    fun daysUntilDue(dueDay: Int, now: Calendar = Calendar.getInstance()): Int {
        val maxDayThisMonth = now.getActualMaximum(Calendar.DAY_OF_MONTH)
        val clampedDueDay = dueDay.coerceIn(1, maxDayThisMonth)
        return clampedDueDay - now.get(Calendar.DAY_OF_MONTH)
    }

    fun dueBadgeText(dueDay: Int, paid: Boolean): String {
        if (paid) return "Lunas bulan ini"
        val diff = daysUntilDue(dueDay)
        return when {
            diff < 0 -> "Terlambat ${abs(diff)} hari"
            diff == 0 -> "Jatuh tempo hari ini!"
            diff == 1 -> "Besok (H-1)"
            else -> "H-$diff"
        }
    }
}
