package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BillReminder
import com.example.data.FinanceTransaction
import com.example.data.TimePeriodFilter
import com.example.data.TransactionType
import com.example.ui.FinanceDashboardSnapshot
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InteractiveCashflowBarChart
import com.example.ui.components.PeriodSegmentedSelector
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.HeroEmeraldEnd
import com.example.ui.theme.HeroEmeraldMid
import com.example.ui.theme.HeroEmeraldStart
import com.example.ui.theme.HeroGoldAccent
import com.example.ui.theme.LocalFinancePalette
import com.example.util.FormatUtils

@Composable
fun HomeScreen(
    snapshot: FinanceDashboardSnapshot,
    userName: String,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSelectPeriod: (TimePeriodFilter) -> Unit,
    onQuickAddTransaction: (TransactionType) -> Unit,
    onQuickAddBill: () -> Unit,
    onEditTransaction: (FinanceTransaction) -> Unit,
    onOpenAllTransactions: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenBills: () -> Unit,
    onMarkBillPaid: (BillReminder) -> Unit
) {
    val palette = LocalFinancePalette.current
    val upcomingBills = snapshot.bills
        .filter { !it.paidForPeriod(snapshot.currentPeriodKey) }
        .sortedBy { FormatUtils.daysUntilDue(it.dueDay.toInt()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 104.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Halo, ${userName.substringBefore(" ").ifBlank { "Sahabat" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Ringkasan ArusKas",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("home_theme_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (isDarkTheme) "Ganti ke mode terang" else "Ganti ke mode gelap",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(
                    onClick = onOpenBills,
                    modifier = Modifier.testTag("home_notifications_button")
                ) {
                    Box {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = "Pengingat tagihan",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        if (upcomingBills.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .background(palette.expense, CircleShape)
                                    .align(Alignment.TopEnd)
                            )
                        }
                    }
                }
            }
        }

        // Period Segmented Selector
        item {
            PeriodSegmentedSelector(
                selected = snapshot.periodFilter,
                onSelect = onSelectPeriod
            )
        }

        // Emerald Hero Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(HeroEmeraldStart, HeroEmeraldMid, HeroEmeraldEnd)
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Arus Kas Bersih • ${snapshot.periodLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFB7E4D3)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = FormatUtils.formatRupiah(snapshot.netBalance, showPlus = snapshot.netBalance > 0L),
                                style = MaterialTheme.typography.displayMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (snapshot.netBalance >= 0L) "Surplus" else "Defisit",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (snapshot.netBalance >= 0L) Color(0xFF6EE7B7) else Color(0xFFFCA5A5),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeroKpiTile(
                            icon = Icons.Rounded.ArrowDownward,
                            iconTint = Color(0xFF6EE7B7),
                            label = "Pemasukan",
                            amount = FormatUtils.formatCompactRupiah(snapshot.totalIncome),
                            modifier = Modifier.weight(1f)
                        )
                        HeroKpiTile(
                            icon = Icons.Rounded.ArrowUpward,
                            iconTint = Color(0xFFFCA5A5),
                            label = "Pengeluaran",
                            amount = FormatUtils.formatCompactRupiah(snapshot.totalExpense),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (snapshot.pinjolPaylaterTotal > 0L) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = HeroGoldAccent.copy(alpha = 0.18f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = HeroGoldAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Pinjol & PayLater periode ini: ${FormatUtils.formatRupiah(snapshot.pinjolPaylaterTotal)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFFEF3C7)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Add Action Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.AddCircleOutline,
                    label = "+ Pemasukan",
                    color = palette.income,
                    onClick = { onQuickAddTransaction(TransactionType.INCOME) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_income_button")
                )
                QuickActionTile(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    label = "+ Pengeluaran",
                    color = palette.expense,
                    onClick = { onQuickAddTransaction(TransactionType.EXPENSE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_expense_button")
                )
                QuickActionTile(
                    icon = Icons.Rounded.ReceiptLong,
                    label = "+ Tagihan",
                    color = palette.pinjol,
                    onClick = onQuickAddBill,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_bill_button")
                )
            }
        }

        // Interactive Chart Preview Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Tren Arus Kas",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Ketuk batang grafik untuk detail nominal",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = onOpenAnalytics) {
                            Text("Laporan")
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    InteractiveCashflowBarChart(
                        buckets = snapshot.chartBuckets,
                        chartHeightDp = 155
                    )
                }
            }
        }

        // Upcoming Bill Reminders
        if (upcomingBills.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tagihan Jatuh Tempo (${upcomingBills.size})",
                            style = MaterialTheme.typography.titleLarge
                        )
                        TextButton(onClick = onOpenBills) {
                            Text("Kelola")
                        }
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(upcomingBills.take(6), key = { it.id }) { bill ->
                            val badgeColor = FormatUtils.parseColor(bill.parsedCategoryType.colorHex)
                            val diff = FormatUtils.daysUntilDue(bill.dueDay.toInt())
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .width(230.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onOpenBills() }
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = badgeColor.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = bill.parsedCategoryType.labelId,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = badgeColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            text = FormatUtils.dueBadgeText(bill.dueDay.toInt(), paid = false),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (diff <= 3) palette.expense else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = bill.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = FormatUtils.formatRupiah(bill.amount),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onMarkBillPaid(bill) }
                                        ) {
                                            Text(
                                                text = "Lunas",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions Section Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Transaksi Terbaru",
                    style = MaterialTheme.typography.titleLarge
                )
                if (snapshot.transactions.isNotEmpty()) {
                    TextButton(onClick = onOpenAllTransactions) {
                        Text("Lihat Semua")
                    }
                }
            }
        }

        if (snapshot.transactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = "Mulai catat keuangan pertama Anda",
                    subtitle = "Tambahkan pemasukan harian, gaji bulanan, makan, transportasi, hiburan, pinjol, atau paylater untuk melihat grafik otomatis.",
                    actionLabel = "Catat Transaksi Pertama",
                    onAction = { onQuickAddTransaction(TransactionType.EXPENSE) }
                )
            }
        } else {
            items(snapshot.transactions.take(6), key = { it.id }) { tx ->
                TransactionRowCard(
                    transaction = tx,
                    onEdit = { onEditTransaction(tx) }
                )
            }
        }
    }
}

@Composable
private fun HeroKpiTile(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    amount: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.11f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(Color.White.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFCDEEE2)
                )
                Text(
                    text = amount,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(color.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = color,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
