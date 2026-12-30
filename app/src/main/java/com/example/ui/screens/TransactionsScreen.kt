package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.FinanceTransaction
import com.example.data.TimePeriodFilter
import com.example.data.TransactionFrequency
import com.example.data.TransactionType
import com.example.ui.FinanceDashboardSnapshot
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthNavigatorBar
import com.example.ui.components.PeriodSegmentedSelector
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.LocalFinancePalette
import com.example.util.FormatUtils

@Composable
fun TransactionsScreen(
    snapshot: FinanceDashboardSnapshot,
    onSelectPeriod: (TimePeriodFilter) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onOpenCategoryManager: () -> Unit,
    onAddTransaction: () -> Unit,
    onEditTransaction: (FinanceTransaction) -> Unit,
    onDeleteTransaction: (String) -> Unit
) {
    val palette = LocalFinancePalette.current
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf<TransactionType?>(null) }
    var freqFilter by remember { mutableStateOf<TransactionFrequency?>(null) }
    var categoryFilterId by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<FinanceTransaction?>(null) }

    val filtered = remember(snapshot.periodTransactions, searchQuery, typeFilter, freqFilter, categoryFilterId) {
        snapshot.periodTransactions.filter { tx ->
            val matchType = typeFilter == null || tx.parsedType == typeFilter
            val matchFreq = freqFilter == null || tx.parsedFrequency == freqFilter
            val matchCat = categoryFilterId == null || tx.categoryId == categoryFilterId
            val matchQuery = searchQuery.isBlank() ||
                tx.title.contains(searchQuery, ignoreCase = true) ||
                tx.categoryName.contains(searchQuery, ignoreCase = true) ||
                (tx.note?.contains(searchQuery, ignoreCase = true) == true)
            matchType && matchFreq && matchCat && matchQuery
        }
    }

    val totalIn = filtered.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
    val totalOut = filtered.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
    val grouped = remember(filtered) {
        filtered.groupBy { FormatUtils.formatDayHeader(it.occurredAtMillis) }
    }

    pendingDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Hapus Transaksi?") },
            text = { Text("Transaksi \"${tx.title}\" sebesar ${FormatUtils.formatRupiah(tx.amount)} akan dihapus permanen.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTransaction(tx.id)
                        pendingDelete = null
                    }
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Batal") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Transaksi",
                    style = MaterialTheme.typography.headlineLarge
                )
                OutlinedButton(
                    onClick = onOpenCategoryManager,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("manage_categories_button")
                ) {
                    Icon(Icons.Rounded.Category, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Kategori")
                }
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

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari makan, transportasi, pinjol, gaji...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Bersihkan pencarian")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_search_input")
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = typeFilter == null,
                        onClick = { typeFilter = null },
                        label = { Text("Semua") }
                    )
                    FilterChip(
                        selected = typeFilter == TransactionType.INCOME,
                        onClick = { typeFilter = if (typeFilter == TransactionType.INCOME) null else TransactionType.INCOME },
                        label = { Text("Pemasukan") }
                    )
                    FilterChip(
                        selected = typeFilter == TransactionType.EXPENSE,
                        onClick = { typeFilter = if (typeFilter == TransactionType.EXPENSE) null else TransactionType.EXPENSE },
                        label = { Text("Pengeluaran") }
                    )
                    FilterChip(
                        selected = freqFilter == TransactionFrequency.DAILY,
                        onClick = { freqFilter = if (freqFilter == TransactionFrequency.DAILY) null else TransactionFrequency.DAILY },
                        label = { Text("Harian") }
                    )
                    FilterChip(
                        selected = freqFilter == TransactionFrequency.MONTHLY,
                        onClick = { freqFilter = if (freqFilter == TransactionFrequency.MONTHLY) null else TransactionFrequency.MONTHLY },
                        label = { Text("Bulanan") }
                    )
                }

                // Category Chips Filter
                val usedCategories = snapshot.allCategories.filter { cat ->
                    snapshot.periodTransactions.any { it.categoryId == cat.id } || categoryFilterId == cat.id
                }
                if (usedCategories.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        usedCategories.forEach { cat ->
                            FilterChip(
                                selected = categoryFilterId == cat.id,
                                onClick = {
                                    categoryFilterId = if (categoryFilterId == cat.id) null else cat.id
                                },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }
            }
        }

        // Filtered Summary Strip
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Masuk", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            FormatUtils.formatCompactRupiah(totalIn),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.income,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Keluar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            FormatUtils.formatCompactRupiah(totalOut),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.expense,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Selisih", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            FormatUtils.formatCompactRupiah(totalIn - totalOut),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (totalIn - totalOut >= 0L) palette.income else palette.expense,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.SwapVert,
                    title = "Tidak ada transaksi ditemukan",
                    subtitle = "Ubah filter periode atau tambahkan catatan pemasukan dan pengeluaran baru.",
                    actionLabel = "Tambah Transaksi",
                    onAction = onAddTransaction
                )
            }
        } else {
            grouped.forEach { (dateHeader, itemsInDay) ->
                item(key = "hdr_$dateHeader") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = dateHeader,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val netDay = itemsInDay.sumOf {
                            if (it.parsedType == TransactionType.INCOME) it.amount else -it.amount
                        }
                        Text(
                            text = FormatUtils.formatRupiah(netDay, showPlus = netDay > 0L),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (netDay >= 0L) palette.income else palette.expense
                        )
                    }
                }
                items(itemsInDay, key = { it.id }) { tx ->
                    TransactionRowCard(
                        transaction = tx,
                        onEdit = { onEditTransaction(tx) },
                        onDelete = { pendingDelete = tx }
                    )
                }
            }
        }
    }
}
