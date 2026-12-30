package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.TimePeriodFilter
import com.example.data.TransactionType
import com.example.ui.FinanceDashboardSnapshot
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InteractiveCashflowBarChart
import com.example.ui.components.InteractiveCategoryDonutChart
import com.example.ui.components.MonthNavigatorBar
import com.example.ui.components.PeriodSegmentedSelector
import com.example.ui.theme.LocalFinancePalette
import com.example.util.AnalyticsEngine
import com.example.util.FormatUtils

@Composable
fun AnalyticsScreen(
    snapshot: FinanceDashboardSnapshot,
    onSelectPeriod: (TimePeriodFilter) -> Unit,
    onShiftMonth: (Int) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalFinancePalette.current
    var donutType by remember { mutableStateOf(TransactionType.EXPENSE) }

    val donutItems = if (donutType == TransactionType.EXPENSE) {
        snapshot.expenseBreakdown
    } else {
        snapshot.incomeBreakdown
    }
    val donutTotal = if (donutType == TransactionType.EXPENSE) {
        snapshot.totalExpense
    } else {
        snapshot.totalIncome
    }
    val report = snapshot.report

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Analitik & Laporan",
                    style = MaterialTheme.typography.headlineLarge
                )
                Text(
                    text = "Pantau grafik interaktif & ringkasan keuangan otomatis",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            PeriodSegmentedSelector(
                selected = snapshot.periodFilter,
                onSelect = onSelectPeriod
            )
        }

        if (snapshot.periodFilter == TimePeriodFilter.MONTHLY) {
            item {
                MonthNavigatorBar(
                    year = snapshot.selectedYear,
                    monthZeroBased = snapshot.selectedMonthZeroBased,
                    onPrevious = { onShiftMonth(-1) },
                    onNext = { onShiftMonth(1) }
                )
            }
        }

        // Interactive Cashflow Bar Chart
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = when (snapshot.periodFilter) {
                            TimePeriodFilter.DAILY -> "Grafik Harian (7 Hari Terakhir)"
                            TimePeriodFilter.WEEKLY -> "Grafik Mingguan (4 Minggu)"
                            TimePeriodFilter.MONTHLY -> "Grafik Bulanan (6 Bulan)"
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Bandingkan pemasukan vs pengeluaran secara interaktif",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    InteractiveCashflowBarChart(
                        buckets = snapshot.chartBuckets,
                        chartHeightDp = 195
                    )
                }
            }
        }

        // Interactive Category Donut Breakdown
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Distribusi Kategori",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = donutType == TransactionType.EXPENSE,
                            onClick = { donutType = TransactionType.EXPENSE },
                            label = { Text("Pengeluaran") }
                        )
                        FilterChip(
                            selected = donutType == TransactionType.INCOME,
                            onClick = { donutType = TransactionType.INCOME },
                            label = { Text("Pemasukan") }
                        )
                    }
                    if (donutItems.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Rounded.DonutLarge,
                            title = "Belum ada data ${donutType.labelId.lowercase()}",
                            subtitle = "Catat transaksi pada periode ini untuk melihat komposisi kategori."
                        )
                    } else {
                        InteractiveCategoryDonutChart(
                            items = donutItems,
                            centerLabel = "Total ${donutType.labelId}",
                            totalAmount = donutTotal
                        )
                    }
                }
            }
        }

        // Automated Financial Report Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auto_financial_report_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Assessment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Laporan Keuangan Otomatis",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = report.periodLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Advice Callout
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = report.headlineAdvice,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    // Saving Rate Progress
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Rasio Tabungan", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "${report.savingRatePercent}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (report.savingRatePercent >= 20) palette.income else if (report.savingRatePercent >= 0) MaterialTheme.colorScheme.secondary else palette.expense
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (report.savingRatePercent.coerceIn(0, 100)) / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }

                    // Debt Ratio Progress
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Rasio Pinjol & PayLater", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "${report.debtRatioPercent}% • ${report.debtStatusLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    report.debtRatioPercent == 0 -> palette.income
                                    report.debtRatioPercent <= 20 -> palette.income
                                    report.debtRatioPercent <= 35 -> MaterialTheme.colorScheme.secondary
                                    else -> palette.expense
                                }
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (report.debtRatioPercent.coerceIn(0, 100)) / 100f },
                            color = if (report.debtRatioPercent > 35) palette.expense else palette.pinjol,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }

                    HorizontalDivider()

                    ReportLineRow("Total Pemasukan", FormatUtils.formatRupiah(report.totalIncome), palette.income)
                    ReportLineRow("  • Pemasukan Harian", FormatUtils.formatRupiah(report.dailyIncomeTotal))
                    ReportLineRow("  • Pemasukan Bulanan", FormatUtils.formatRupiah(report.monthlyIncomeTotal))
                    ReportLineRow("Total Pengeluaran", FormatUtils.formatRupiah(report.totalExpense), palette.expense)
                    ReportLineRow("  • Pengeluaran Harian", FormatUtils.formatRupiah(report.dailyExpenseTotal))
                    ReportLineRow("  • Pengeluaran Bulanan", FormatUtils.formatRupiah(report.monthlyExpenseTotal))
                    ReportLineRow("Rata-rata Pengeluaran / Hari", FormatUtils.formatRupiah(report.dailyAverageExpense))
                    ReportLineRow(
                        "Beban Pinjol & PayLater",
                        FormatUtils.formatRupiah(report.debtExpenseTotal),
                        palette.pinjol
                    )
                    report.topExpenseCategory?.let {
                        ReportLineRow("Pengeluaran Terbesar", "${it.categoryName} (${FormatUtils.formatCompactRupiah(it.total)})")
                    }
                    report.topIncomeCategory?.let {
                        ReportLineRow("Pemasukan Terbesar", "${it.categoryName} (${FormatUtils.formatCompactRupiah(it.total)})")
                    }
                    ReportLineRow(
                        "Tagihan Bulan Ini",
                        "${report.paidBillsCount} lunas • ${report.unpaidBillsCount} belum dibayar"
                    )

                    Button(
                        onClick = {
                            val text = AnalyticsEngine.formatShareableReport(
                                report = report,
                                bills = snapshot.bills,
                                periodKey = snapshot.currentPeriodKey
                            )
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_SUBJECT, "Laporan Keuangan ArusKas - ${report.periodLabel}")
                                putExtra(Intent.EXTRA_TEXT, text)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Bagikan Laporan Keuangan"))
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("share_report_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Bagikan Laporan Otomatis")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportLineRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = valueColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}
