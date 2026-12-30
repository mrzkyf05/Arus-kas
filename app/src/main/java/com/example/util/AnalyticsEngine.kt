package com.example.util

import com.example.data.BillCategoryType
import com.example.data.BillReminder
import com.example.data.FinanceTransaction
import com.example.data.TimePeriodFilter
import com.example.data.TransactionFrequency
import com.example.data.TransactionType
import java.util.Calendar

data class ChartBucket(
    val label: String,
    val subtitle: String,
    val income: Long,
    val expense: Long
) {
    val net: Long get() = income - expense
}

data class CategoryBreakdownItem(
    val categoryId: String,
    val categoryName: String,
    val colorHex: String,
    val iconKey: String,
    val total: Long,
    val count: Int,
    val percentage: Float
)

data class AutoFinancialReport(
    val periodLabel: String,
    val totalIncome: Long,
    val totalExpense: Long,
    val netBalance: Long,
    val savingRatePercent: Int,
    val debtExpenseTotal: Long,
    val debtRatioPercent: Int,
    val debtStatusLabel: String,
    val dailyAverageExpense: Long,
    val topExpenseCategory: CategoryBreakdownItem?,
    val topIncomeCategory: CategoryBreakdownItem?,
    val unpaidBillsTotal: Long,
    val unpaidBillsCount: Int,
    val paidBillsCount: Int,
    val transactionCount: Int,
    val dailyIncomeTotal: Long,
    val monthlyIncomeTotal: Long,
    val dailyExpenseTotal: Long,
    val monthlyExpenseTotal: Long,
    val headlineAdvice: String
)

object AnalyticsEngine {

    fun filterByPeriod(
        transactions: List<FinanceTransaction>,
        period: TimePeriodFilter,
        selectedYear: Int,
        selectedMonthZeroBased: Int
    ): List<FinanceTransaction> {
        val now = Calendar.getInstance()
        return when (period) {
            TimePeriodFilter.DAILY -> {
                transactions.filter { tx ->
                    val cal = Calendar.getInstance().apply { timeInMillis = tx.occurredAtMillis }
                    FormatUtils.isSameDay(cal, now)
                }
            }
            TimePeriodFilter.WEEKLY -> {
                val startOfWeek = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    add(Calendar.DAY_OF_YEAR, -6)
                }.timeInMillis
                transactions.filter { it.occurredAtMillis >= startOfWeek }
            }
            TimePeriodFilter.MONTHLY -> {
                transactions.filter { tx ->
                    val cal = Calendar.getInstance().apply { timeInMillis = tx.occurredAtMillis }
                    cal.get(Calendar.YEAR) == selectedYear &&
                        cal.get(Calendar.MONTH) == selectedMonthZeroBased
                }
            }
        }
    }

    fun buildChartBuckets(
        transactions: List<FinanceTransaction>,
        period: TimePeriodFilter,
        selectedYear: Int,
        selectedMonthZeroBased: Int
    ): List<ChartBucket> {
        return when (period) {
            TimePeriodFilter.DAILY -> {
                // Last 7 days trend
                (6 downTo 0).map { offset ->
                    val dayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
                    val dayTxs = transactions.filter { tx ->
                        val c = Calendar.getInstance().apply { timeInMillis = tx.occurredAtMillis }
                        FormatUtils.isSameDay(c, dayCal)
                    }
                    ChartBucket(
                        label = FormatUtils.formatDayNameShort(dayCal.timeInMillis),
                        subtitle = FormatUtils.formatDateShort(dayCal.timeInMillis),
                        income = dayTxs.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount },
                        expense = dayTxs.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
                    )
                }
            }
            TimePeriodFilter.WEEKLY -> {
                // 4 weeks ending today
                (3 downTo 0).map { weekOffset ->
                    val endCal = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, 23)
                        set(Calendar.MINUTE, 59)
                        set(Calendar.SECOND, 59)
                        set(Calendar.MILLISECOND, 999)
                        add(Calendar.DAY_OF_YEAR, -(weekOffset * 7))
                    }
                    val startCal = Calendar.getInstance().apply {
                        timeInMillis = endCal.timeInMillis
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                        add(Calendar.DAY_OF_YEAR, -6)
                    }
                    val bucketTxs = transactions.filter {
                        it.occurredAtMillis in startCal.timeInMillis..endCal.timeInMillis
                    }
                    ChartBucket(
                        label = "M${4 - weekOffset}",
                        subtitle = "${FormatUtils.formatDayShort(startCal.timeInMillis)} - ${FormatUtils.formatDayShort(endCal.timeInMillis)}",
                        income = bucketTxs.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount },
                        expense = bucketTxs.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
                    )
                }
            }
            TimePeriodFilter.MONTHLY -> {
                // 6 months ending at selectedYear/selectedMonthZeroBased
                (5 downTo 0).map { monthOffset ->
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.YEAR, selectedYear)
                        set(Calendar.MONTH, selectedMonthZeroBased)
                        set(Calendar.DAY_OF_MONTH, 1)
                        add(Calendar.MONTH, -monthOffset)
                    }
                    val y = cal.get(Calendar.YEAR)
                    val m = cal.get(Calendar.MONTH)
                    val monthTxs = transactions.filter { tx ->
                        val c = Calendar.getInstance().apply { timeInMillis = tx.occurredAtMillis }
                        c.get(Calendar.YEAR) == y && c.get(Calendar.MONTH) == m
                    }
                    ChartBucket(
                        label = FormatUtils.formatMonthShort(y, m),
                        subtitle = FormatUtils.formatMonthYear(y, m),
                        income = monthTxs.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount },
                        expense = monthTxs.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
                    )
                }
            }
        }
    }

    fun buildCategoryBreakdown(
        transactions: List<FinanceTransaction>,
        type: TransactionType
    ): List<CategoryBreakdownItem> {
        val filtered = transactions.filter { it.parsedType == type }
        val grandTotal = filtered.sumOf { it.amount }.coerceAtLeast(1L)
        if (filtered.isEmpty()) return emptyList()

        return filtered
            .groupBy { it.categoryId.ifBlank { it.categoryName } }
            .map { (key, list) ->
                val sample = list.first()
                val sum = list.sumOf { it.amount }
                CategoryBreakdownItem(
                    categoryId = key,
                    categoryName = sample.categoryName.ifBlank { "Lainnya" },
                    colorHex = sample.categoryColorHex,
                    iconKey = sample.categoryIconKey,
                    total = sum,
                    count = list.size,
                    percentage = (sum.toFloat() / grandTotal.toFloat()) * 100f
                )
            }
            .sortedByDescending { it.total }
    }

    fun buildAutoReport(
        periodTransactions: List<FinanceTransaction>,
        bills: List<BillReminder>,
        periodLabel: String,
        periodDaysCount: Int,
        activePeriodKey: String
    ): AutoFinancialReport {
        val incomes = periodTransactions.filter { it.parsedType == TransactionType.INCOME }
        val expenses = periodTransactions.filter { it.parsedType == TransactionType.EXPENSE }
        val totalIncome = incomes.sumOf { it.amount }
        val totalExpense = expenses.sumOf { it.amount }
        val netBalance = totalIncome - totalExpense

        val savingRatePercent = if (totalIncome > 0L) {
            (((totalIncome - totalExpense).toDouble() / totalIncome.toDouble()) * 100.0).toInt()
        } else {
            0
        }

        val debtExpenseTotal = expenses.filter {
            it.categoryId == "exp_pinjol" ||
                it.categoryId == "exp_paylater" ||
                it.categoryName.contains("pinjol", ignoreCase = true) ||
                it.categoryName.contains("paylater", ignoreCase = true)
        }.sumOf { it.amount }

        val debtRatioPercent = if (totalIncome > 0L) {
            ((debtExpenseTotal.toDouble() / totalIncome.toDouble()) * 100.0).toInt()
        } else if (debtExpenseTotal > 0L) {
            100
        } else {
            0
        }

        val debtStatusLabel = when {
            debtExpenseTotal == 0L -> "Bebas Cicilan"
            debtRatioPercent <= 20 -> "Sehat & Terkendali"
            debtRatioPercent <= 35 -> "Perlu Waspada"
            else -> "Beban Tinggi"
        }

        val dailyAverage = if (periodDaysCount > 0) totalExpense / periodDaysCount else totalExpense
        val expenseBreakdown = buildCategoryBreakdown(periodTransactions, TransactionType.EXPENSE)
        val incomeBreakdown = buildCategoryBreakdown(periodTransactions, TransactionType.INCOME)

        val unpaidBills = bills.filter { !it.paidForPeriod(activePeriodKey) }
        val paidBills = bills.filter { it.paidForPeriod(activePeriodKey) }
        val unpaidTotal = unpaidBills.sumOf { it.amount }

        val dailyIncomeTotal = incomes.filter { it.parsedFrequency == TransactionFrequency.DAILY }.sumOf { it.amount }
        val monthlyIncomeTotal = incomes.filter { it.parsedFrequency == TransactionFrequency.MONTHLY }.sumOf { it.amount }
        val dailyExpenseTotal = expenses.filter { it.parsedFrequency == TransactionFrequency.DAILY }.sumOf { it.amount }
        val monthlyExpenseTotal = expenses.filter { it.parsedFrequency == TransactionFrequency.MONTHLY }.sumOf { it.amount }

        val advice = when {
            periodTransactions.isEmpty() ->
                "Belum ada transaksi pada periode ini. Tambahkan pemasukan atau pengeluaran untuk melihat analisis otomatis."
            netBalance < 0L ->
                "Pengeluaran melebihi pemasukan sebesar ${FormatUtils.formatRupiah(kotlin.math.abs(netBalance))}. Tinjau pos ${expenseBreakdown.firstOrNull()?.categoryName ?: "terbesar"} dan prioritaskan tagihan wajib."
            debtRatioPercent > 35 ->
                "Porsi Pinjol & PayLater mencapai $debtRatioPercent% dari pemasukan. Hindari cicilan baru hingga beban turun di bawah 30%."
            savingRatePercent >= 20 ->
                "Arus kas sangat sehat! Rasio tabungan Anda $savingRatePercent% dengan surplus ${FormatUtils.formatRupiah(netBalance)}."
            unpaidTotal > netBalance && unpaidTotal > 0L ->
                "Saldo surplus saat ini belum cukup menutup sisa tagihan (${FormatUtils.formatRupiah(unpaidTotal)}). Siapkan dana sebelum jatuh tempo."
            else ->
                "Arus kas positif (${FormatUtils.formatRupiah(netBalance)}). Pertahankan pencatatan harian agar target tabungan 20% tercapai."
        }

        return AutoFinancialReport(
            periodLabel = periodLabel,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netBalance = netBalance,
            savingRatePercent = savingRatePercent,
            debtExpenseTotal = debtExpenseTotal,
            debtRatioPercent = debtRatioPercent,
            debtStatusLabel = debtStatusLabel,
            dailyAverageExpense = dailyAverage,
            topExpenseCategory = expenseBreakdown.firstOrNull(),
            topIncomeCategory = incomeBreakdown.firstOrNull(),
            unpaidBillsTotal = unpaidTotal,
            unpaidBillsCount = unpaidBills.size,
            paidBillsCount = paidBills.size,
            transactionCount = periodTransactions.size,
            dailyIncomeTotal = dailyIncomeTotal,
            monthlyIncomeTotal = monthlyIncomeTotal,
            dailyExpenseTotal = dailyExpenseTotal,
            monthlyExpenseTotal = monthlyExpenseTotal,
            headlineAdvice = advice
        )
    }

    fun formatShareableReport(report: AutoFinancialReport, bills: List<BillReminder>, periodKey: String): String {
        val sb = StringBuilder()
        sb.appendLine("LAPORAN KEUANGAN OTOMATIS - ARUSKAS")
        sb.appendLine("Periode: ${report.periodLabel}")
        sb.appendLine("--------------------------------")
        sb.appendLine("Total Pemasukan  : ${FormatUtils.formatRupiah(report.totalIncome)}")
        sb.appendLine("  - Harian       : ${FormatUtils.formatRupiah(report.dailyIncomeTotal)}")
        sb.appendLine("  - Bulanan      : ${FormatUtils.formatRupiah(report.monthlyIncomeTotal)}")
        sb.appendLine("Total Pengeluaran: ${FormatUtils.formatRupiah(report.totalExpense)}")
        sb.appendLine("  - Harian       : ${FormatUtils.formatRupiah(report.dailyExpenseTotal)}")
        sb.appendLine("  - Bulanan      : ${FormatUtils.formatRupiah(report.monthlyExpenseTotal)}")
        sb.appendLine("Arus Kas Bersih  : ${FormatUtils.formatRupiah(report.netBalance, showPlus = true)}")
        sb.appendLine("Rasio Tabungan   : ${report.savingRatePercent}%")
        sb.appendLine("Rata-rata Harian : ${FormatUtils.formatRupiah(report.dailyAverageExpense)}")
        sb.appendLine()
        sb.appendLine("Beban Pinjol & PayLater: ${FormatUtils.formatRupiah(report.debtExpenseTotal)} (${report.debtRatioPercent}% - ${report.debtStatusLabel})")
        report.topExpenseCategory?.let {
            sb.appendLine("Pengeluaran Terbesar: ${it.categoryName} (${FormatUtils.formatRupiah(it.total)})")
        }
        report.topIncomeCategory?.let {
            sb.appendLine("Pemasukan Terbesar  : ${it.categoryName} (${FormatUtils.formatRupiah(it.total)})")
        }
        if (bills.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Status Tagihan Bulan Ini:")
            bills.forEach { bill ->
                val status = if (bill.paidForPeriod(periodKey)) "LUNAS" else "BELUM DIBAYAR"
                val type = BillCategoryType.safeParse(bill.categoryType).labelId
                sb.appendLine("- ${bill.title} ($type): ${FormatUtils.formatRupiah(bill.amount)} | Tgl ${bill.dueDay} [$status]")
            }
        }
        sb.appendLine()
        sb.appendLine("Catatan: ${report.headlineAdvice}")
        return sb.toString()
    }
}
