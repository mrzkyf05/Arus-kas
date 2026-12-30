package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BillCategoryType
import com.example.data.BillReminder
import com.example.data.CategoryOption
import com.example.data.CustomCategory
import com.example.data.DefaultCategories
import com.example.data.FinanceTransaction
import com.example.data.TransactionFrequency
import com.example.data.TransactionType
import com.example.ui.components.MiniCategoryEditRow
import com.example.ui.theme.LocalFinancePalette
import com.example.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionEditorSheet(
    existing: FinanceTransaction?,
    initialType: TransactionType,
    customCategories: List<CustomCategory>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onOpenCategoryManager: () -> Unit,
    onSave: (
        existingId: String?,
        title: String,
        amount: Long,
        type: TransactionType,
        frequency: TransactionFrequency,
        category: CategoryOption,
        occurredAtMillis: Long,
        note: String?
    ) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = LocalFinancePalette.current

    var selectedType by remember(existing, initialType) {
        mutableStateOf(existing?.parsedType ?: initialType)
    }
    val availableCategories = remember(selectedType, customCategories) {
        DefaultCategories.forType(selectedType, customCategories)
    }
    var selectedCategory by remember(existing, selectedType, customCategories) {
        mutableStateOf(
            availableCategories.firstOrNull { it.id == existing?.categoryId }
                ?: availableCategories.first()
        )
    }
    var frequency by remember(existing, selectedCategory) {
        mutableStateOf(existing?.parsedFrequency ?: selectedCategory.defaultFrequency)
    }
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var amountInput by remember(existing) {
        mutableStateOf(existing?.amount?.let { FormatUtils.formatDigitsInput(it.toString()) } ?: "")
    }
    var note by remember(existing) { mutableStateOf(existing?.note ?: "") }
    var occurredAtMillis by remember(existing) {
        mutableLongStateOf(existing?.occurredAtMillis ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = occurredAtMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { occurredAtMillis = it }
                        showDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) "Catat Transaksi Cepat" else "Ubah Transaksi",
                    style = MaterialTheme.typography.headlineMedium
                )
                if (existing != null && onDelete != null) {
                    IconButton(onClick = { onDelete(existing.id) }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus transaksi",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Type Toggle
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TransactionType.entries.forEach { t ->
                        val active = t == selectedType
                        val activeBg = if (t == TransactionType.INCOME) palette.income else palette.expense
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) activeBg else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedType = t
                                    val firstCat = DefaultCategories.forType(t, customCategories).first()
                                    selectedCategory = firstCat
                                    frequency = firstCat.defaultFrequency
                                }
                                .testTag("tx_type_${t.name.lowercase()}")
                        ) {
                            Text(
                                text = t.labelId,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 10.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Amount Input + Quick Presets
            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = FormatUtils.formatDigitsInput(it) },
                label = { Text("Nominal (Rp)") },
                prefix = { Text("Rp ", fontWeight = FontWeight.Bold) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_amount_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val presets = if (selectedType == TransactionType.INCOME) {
                    listOf(50_000L to "50rb", 100_000L to "100rb", 500_000L to "500rb", 1_000_000L to "1jt", 5_000_000L to "5jt")
                } else {
                    listOf(15_000L to "15rb", 25_000L to "25rb", 50_000L to "50rb", 100_000L to "100rb", 250_000L to "250rb")
                }
                presets.forEach { (preset, label) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                amountInput = FormatUtils.formatDigitsInput(preset.toString())
                            }
                    ) {
                        Text(
                            text = "+$label",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            // Title Input
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80) },
                label = { Text("Nama transaksi") },
                placeholder = {
                    Text(
                        if (selectedType == TransactionType.INCOME) "Contoh: Gaji bulanan, proyek freelance"
                        else "Contoh: Makan siang, ojek, cicilan PayLater"
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_title_input")
            )

            // Frequency Chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Frekuensi", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TransactionFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = frequency == freq,
                            onClick = { frequency = freq },
                            label = { Text(freq.labelId) },
                            modifier = Modifier.testTag("tx_freq_${freq.name.lowercase()}")
                        )
                    }
                }
            }

            // Category Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Kategori", style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = onOpenCategoryManager) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Kategori Kustom")
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableCategories.forEach { cat ->
                        val isSelected = cat.id == selectedCategory.id
                        val catColor = FormatUtils.parseColor(cat.colorHex)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) catColor.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) catColor else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedCategory = cat
                                    if (existing == null) frequency = cat.defaultFrequency
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = FormatUtils.categoryIcon(cat.iconKey),
                                    contentDescription = null,
                                    tint = catColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Date Picker Row
            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Tanggal: ${FormatUtils.formatDateShort(occurredAtMillis)}")
            }

            // Optional Note
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(200) },
                label = { Text("Catatan (opsional)") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val amount = FormatUtils.parseRupiahDigits(amountInput)
                    onSave(
                        existing?.id,
                        title.ifBlank { selectedCategory.name },
                        amount,
                        selectedType,
                        frequency,
                        selectedCategory,
                        occurredAtMillis,
                        note.ifBlank { null }
                    )
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("tx_save_button")
            ) {
                Text(
                    text = if (isSaving) "Menyimpan..." else if (existing == null) "Simpan Transaksi" else "Simpan Perubahan",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomCategoryManagerSheet(
    customCategories: List<CustomCategory>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        name: String,
        type: TransactionType,
        frequency: TransactionFrequency,
        colorHex: String,
        iconKey: String
    ) -> Unit,
    onDelete: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editingId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(TransactionType.EXPENSE) }
    var frequency by remember { mutableStateOf(TransactionFrequency.DAILY) }
    var colorHex by remember { mutableStateOf(DefaultCategories.availableColorHexes.first()) }
    var iconKey by remember { mutableStateOf(DefaultCategories.availableIconKeys.first()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Kelola Kategori Kustom",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Buat kategori sesuai kebutuhan Anda untuk pemasukan maupun pengeluaran.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(40) },
                label = { Text(if (editingId == null) "Nama kategori baru" else "Ubah nama kategori") },
                placeholder = { Text("Contoh: Kopi, Bonus Proyek, Arisan") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_cat_name_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TransactionType.entries.forEach { t ->
                    FilterChip(
                        selected = type == t,
                        onClick = { type = t },
                        label = { Text(t.labelId) }
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                TransactionFrequency.entries.forEach { f ->
                    FilterChip(
                        selected = frequency == f,
                        onClick = { frequency = f },
                        label = { Text(f.labelId) }
                    )
                }
            }

            Text("Pilih Warna", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DefaultCategories.availableColorHexes.forEach { hex ->
                    val c = FormatUtils.parseColor(hex)
                    val selected = colorHex == hex
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .background(c, CircleShape)
                            .border(
                                width = if (selected) 3.dp else 0.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                shape = CircleShape
                            )
                            .clip(CircleShape)
                            .clickable { colorHex = hex },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "Warna dipilih",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Text("Pilih Ikon", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DefaultCategories.availableIconKeys.forEach { key ->
                    val selected = iconKey == key
                    val c = FormatUtils.parseColor(colorHex)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .background(
                                if (selected) c.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                RoundedCornerShape(10.dp)
                            )
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) c else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { iconKey = key },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = FormatUtils.categoryIcon(key),
                            contentDescription = key,
                            tint = if (selected) c else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (editingId != null) {
                    OutlinedButton(
                        onClick = {
                            editingId = null
                            name = ""
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Batal Ubah")
                    }
                }
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onSave(editingId, name, type, frequency, colorHex, iconKey)
                            editingId = null
                            name = ""
                        }
                    },
                    enabled = !isSaving && name.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("custom_cat_save_button")
                ) {
                    Text(if (editingId == null) "Tambah Kategori" else "Simpan Perubahan")
                }
            }

            if (customCategories.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Kategori Kustom Tersimpan (${customCategories.size})",
                    style = MaterialTheme.typography.titleSmall
                )
                Column(
                    modifier = Modifier.heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    customCategories.forEach { cat ->
                        MiniCategoryEditRow(
                            iconKey = cat.iconKey,
                            colorHex = cat.colorHex,
                            name = cat.name,
                            subtitle = "${cat.parsedType.labelId} • ${cat.parsedFrequency.labelId}",
                            onEdit = {
                                editingId = cat.id
                                name = cat.name
                                type = cat.parsedType
                                frequency = cat.parsedFrequency
                                colorHex = cat.colorHex
                                iconKey = cat.iconKey
                            },
                            onDelete = { onDelete(cat.id) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BillEditorSheet(
    existing: BillReminder?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existing: BillReminder?,
        title: String,
        amount: Long,
        categoryType: BillCategoryType,
        dueDay: Int,
        reminderDaysBefore: Int,
        reminderEnabled: Boolean,
        note: String?
    ) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var amountInput by remember(existing) {
        mutableStateOf(existing?.amount?.let { FormatUtils.formatDigitsInput(it.toString()) } ?: "")
    }
    var categoryType by remember(existing) {
        mutableStateOf(existing?.parsedCategoryType ?: BillCategoryType.PAYLATER)
    }
    var dueDay by remember(existing) { mutableIntStateOf(existing?.dueDay?.toInt() ?: 25) }
    var reminderDaysBefore by remember(existing) {
        mutableIntStateOf(existing?.reminderDaysBefore?.toInt() ?: 3)
    }
    var reminderEnabled by remember(existing) { mutableStateOf(existing?.reminderEnabled ?: true) }
    var note by remember(existing) { mutableStateOf(existing?.note ?: "") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) "Tambah Tagihan & Pengingat" else "Ubah Tagihan",
                    style = MaterialTheme.typography.headlineMedium
                )
                if (existing != null && onDelete != null) {
                    IconButton(onClick = { onDelete(existing.id) }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus tagihan",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80) },
                label = { Text("Nama tagihan") },
                placeholder = { Text("Contoh: Shopee PayLater, Cicilan Pinjol, WiFi") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bill_title_input")
            )

            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = FormatUtils.formatDigitsInput(it) },
                label = { Text("Nominal tagihan (Rp)") },
                prefix = { Text("Rp ", fontWeight = FontWeight.Bold) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bill_amount_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Jenis Tagihan", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BillCategoryType.entries.forEach { t ->
                        FilterChip(
                            selected = categoryType == t,
                            onClick = { categoryType = t },
                            label = { Text(t.labelId) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Jatuh Tempo Setiap Tanggal: $dueDay", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..31).forEach { day ->
                        val active = dueDay == day
                        Surface(
                            shape = CircleShape,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { dueDay = day },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = day.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Notifikasi Pengingat Otomatis", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Kirim peringatan jam 08.30 sebelum jatuh tempo",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = reminderEnabled,
                        onCheckedChange = { reminderEnabled = it }
                    )
                }
            }

            if (reminderEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Ingatkan Kapan?", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "Hari H", 1 to "H-1", 3 to "H-3", 7 to "H-7").forEach { (days, label) ->
                            FilterChip(
                                selected = reminderDaysBefore == days,
                                onClick = { reminderDaysBefore = days },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(200) },
                label = { Text("Catatan (opsional)") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSave(
                        existing,
                        title,
                        FormatUtils.parseRupiahDigits(amountInput),
                        categoryType,
                        dueDay,
                        reminderDaysBefore,
                        reminderEnabled,
                        note.ifBlank { null }
                    )
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("bill_save_button")
            ) {
                Text(if (isSaving) "Menyimpan..." else if (existing == null) "Simpan Tagihan" else "Simpan Perubahan")
            }
        }
    }
}
