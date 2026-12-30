package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BillCategoryType
import com.example.data.BillReminder
import com.example.data.CategoryOption
import com.example.data.CustomCategory
import com.example.data.DefaultCategories
import com.example.data.FinanceRepository
import com.example.data.FinanceTransaction
import com.example.data.TimePeriodFilter
import com.example.data.TransactionFrequency
import com.example.data.TransactionType
import com.example.util.AnalyticsEngine
import com.example.util.AutoFinancialReport
import com.example.util.CategoryBreakdownItem
import com.example.util.ChartBucket
import com.example.util.FormatUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class FinanceDashboardSnapshot(
    val transactions: List<FinanceTransaction>,
    val periodTransactions: List<FinanceTransaction>,
    val customCategories: List<CustomCategory>,
    val allCategories: List<CategoryOption>,
    val bills: List<BillReminder>,
    val periodFilter: TimePeriodFilter,
    val selectedYear: Int,
    val selectedMonthZeroBased: Int,
    val selectedPeriodKey: String,
    val currentPeriodKey: String,
    val periodLabel: String,
    val totalIncome: Long,
    val totalExpense: Long,
    val netBalance: Long,
    val pinjolPaylaterTotal: Long,
    val chartBuckets: List<ChartBucket>,
    val expenseBreakdown: List<CategoryBreakdownItem>,
    val incomeBreakdown: List<CategoryBreakdownItem>,
    val report: AutoFinancialReport
)

class FinanceViewModel(
    private val repository: FinanceRepository,
    private val currentUserId: String
) : ViewModel() {

    private val initialCalendar = Calendar.getInstance()
    private val _selectedPeriod = MutableStateFlow(TimePeriodFilter.MONTHLY)
    val selectedPeriod: StateFlow<TimePeriodFilter> = _selectedPeriod.asStateFlow()

    private val _selectedYear = MutableStateFlow(initialCalendar.get(Calendar.YEAR))
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    private val _selectedMonth = MutableStateFlow(initialCalendar.get(Calendar.MONTH))
    val selectedMonth: StateFlow<Int> = _selectedMonth.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val transactionsState: StateFlow<UiState<List<FinanceTransaction>>> =
        repository.observeTransactions(currentUserId)
            .map<List<FinanceTransaction>, UiState<List<FinanceTransaction>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing transactions", rootError)
                emit(UiState.Error(rootError.message ?: "Gagal memuat transaksi."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val categoriesState: StateFlow<UiState<List<CustomCategory>>> =
        repository.observeCategories(currentUserId)
            .map<List<CustomCategory>, UiState<List<CustomCategory>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing categories", rootError)
                emit(UiState.Error(rootError.message ?: "Gagal memuat kategori kustom."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val billsState: StateFlow<UiState<List<BillReminder>>> =
        repository.observeBills(currentUserId)
            .map<List<BillReminder>, UiState<List<BillReminder>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing bills", rootError)
                emit(UiState.Error(rootError.message ?: "Gagal memuat tagihan."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val dateFilterFlow = combine(
        _selectedPeriod,
        _selectedYear,
        _selectedMonth
    ) { period, year, month -> Triple(period, year, month) }

    val dashboardState: StateFlow<UiState<FinanceDashboardSnapshot>> = combine(
        transactionsState,
        categoriesState,
        billsState,
        dateFilterFlow
    ) { txState, catState, billState, (period, year, month) ->
        if (txState is UiState.Error) {
            return@combine UiState.Error(txState.message)
        }
        if (catState is UiState.Error) {
            return@combine UiState.Error(catState.message)
        }
        if (billState is UiState.Error) {
            return@combine UiState.Error(billState.message)
        }
        if (txState is UiState.Loading || catState is UiState.Loading || billState is UiState.Loading) {
            return@combine UiState.Loading
        }

        val txs = (txState as UiState.Success).data
        val cats = (catState as UiState.Success).data
        val bills = (billState as UiState.Success).data
        val allCats = DefaultCategories.all(cats)

        val periodTxs = AnalyticsEngine.filterByPeriod(txs, period, year, month)
        val totalIncome = periodTxs.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
        val totalExpense = periodTxs.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
        val pinjolPaylater = periodTxs.filter {
            it.parsedType == TransactionType.EXPENSE && (
                it.categoryId == "exp_pinjol" ||
                    it.categoryId == "exp_paylater" ||
                    it.categoryName.contains("pinjol", ignoreCase = true) ||
                    it.categoryName.contains("paylater", ignoreCase = true)
                )
        }.sumOf { it.amount }

        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val periodDaysCount = when (period) {
            TimePeriodFilter.DAILY -> 1
            TimePeriodFilter.WEEKLY -> 7
            TimePeriodFilter.MONTHLY -> {
                val now = Calendar.getInstance()
                if (now.get(Calendar.YEAR) == year && now.get(Calendar.MONTH) == month) {
                    now.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
                } else {
                    cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                }
            }
        }
        val periodLabel = when (period) {
            TimePeriodFilter.DAILY -> "Hari Ini (${FormatUtils.formatDateShort(System.currentTimeMillis())})"
            TimePeriodFilter.WEEKLY -> "7 Hari Terakhir"
            TimePeriodFilter.MONTHLY -> FormatUtils.formatMonthYear(year, month)
        }
        val activePeriodKey = FormatUtils.currentPeriodKey()
        val selectedPeriodKey = FormatUtils.periodKey(year, month)

        val buckets = AnalyticsEngine.buildChartBuckets(txs, period, year, month)
        val expBreakdown = AnalyticsEngine.buildCategoryBreakdown(periodTxs, TransactionType.EXPENSE)
        val incBreakdown = AnalyticsEngine.buildCategoryBreakdown(periodTxs, TransactionType.INCOME)
        val report = AnalyticsEngine.buildAutoReport(
            periodTransactions = periodTxs,
            bills = bills,
            periodLabel = periodLabel,
            periodDaysCount = periodDaysCount,
            activePeriodKey = activePeriodKey
        )

        UiState.Success(
            FinanceDashboardSnapshot(
                transactions = txs,
                periodTransactions = periodTxs,
                customCategories = cats,
                allCategories = allCats,
                bills = bills,
                periodFilter = period,
                selectedYear = year,
                selectedMonthZeroBased = month,
                selectedPeriodKey = selectedPeriodKey,
                currentPeriodKey = activePeriodKey,
                periodLabel = periodLabel,
                totalIncome = totalIncome,
                totalExpense = totalExpense,
                netBalance = totalIncome - totalExpense,
                pinjolPaylaterTotal = pinjolPaylater,
                chartBuckets = buckets,
                expenseBreakdown = expBreakdown,
                incomeBreakdown = incBreakdown,
                report = report
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    fun selectPeriod(period: TimePeriodFilter) {
        _selectedPeriod.value = period
    }

    fun shiftMonth(delta: Int) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, _selectedYear.value)
            set(Calendar.MONTH, _selectedMonth.value)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        _selectedYear.value = cal.get(Calendar.YEAR)
        _selectedMonth.value = cal.get(Calendar.MONTH)
    }

    fun saveTransaction(
        existingId: String?,
        title: String,
        amount: Long,
        type: TransactionType,
        frequency: TransactionFrequency,
        category: CategoryOption,
        occurredAtMillis: Long,
        note: String?,
        onSuccess: () -> Unit
    ) {
        if (title.isBlank()) {
            _snackbarEvents.tryEmit("Nama transaksi tidak boleh kosong.")
            return
        }
        if (amount <= 0L) {
            _snackbarEvents.tryEmit("Masukkan nominal lebih dari Rp0.")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.addTransaction(
                    title = title,
                    amount = amount,
                    type = type,
                    frequency = frequency,
                    category = category,
                    occurredAtMillis = occurredAtMillis,
                    note = note
                )
            } else {
                repository.updateTransaction(
                    transactionId = existingId,
                    title = title,
                    amount = amount,
                    type = type,
                    frequency = frequency,
                    category = category,
                    occurredAtMillis = occurredAtMillis,
                    note = note
                )
            }
            _isSaving.value = false
            result.onSuccess {
                _snackbarEvents.tryEmit(
                    if (existingId.isNullOrBlank()) "Transaksi tersimpan." else "Transaksi diperbarui."
                )
                onSuccess()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menyimpan transaksi.")
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            val result = repository.deleteTransaction(transactionId)
            result.onSuccess {
                _snackbarEvents.tryEmit("Transaksi dihapus.")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menghapus transaksi.")
            }
        }
    }

    fun saveCustomCategory(
        existingId: String?,
        name: String,
        type: TransactionType,
        defaultFrequency: TransactionFrequency,
        colorHex: String,
        iconKey: String,
        onSuccess: () -> Unit
    ) {
        if (name.isBlank()) {
            _snackbarEvents.tryEmit("Nama kategori tidak boleh kosong.")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.addCategory(name, type, defaultFrequency, colorHex, iconKey)
            } else {
                repository.updateCategory(existingId, name, type, defaultFrequency, colorHex, iconKey)
            }
            _isSaving.value = false
            result.onSuccess {
                _snackbarEvents.tryEmit(
                    if (existingId.isNullOrBlank()) "Kategori kustom ditambahkan." else "Kategori diperbarui."
                )
                onSuccess()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menyimpan kategori.")
            }
        }
    }

    fun deleteCustomCategory(categoryId: String) {
        viewModelScope.launch {
            val result = repository.deleteCategory(categoryId)
            result.onSuccess {
                _snackbarEvents.tryEmit("Kategori kustom dihapus.")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menghapus kategori.")
            }
        }
    }

    fun saveBill(
        existing: BillReminder?,
        title: String,
        amount: Long,
        categoryType: BillCategoryType,
        dueDay: Int,
        reminderDaysBefore: Int,
        reminderEnabled: Boolean,
        note: String?,
        onSuccess: () -> Unit
    ) {
        if (title.isBlank()) {
            _snackbarEvents.tryEmit("Nama tagihan tidak boleh kosong.")
            return
        }
        if (amount <= 0L) {
            _snackbarEvents.tryEmit("Nominal tagihan harus lebih dari Rp0.")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (existing == null) {
                repository.addBill(
                    title = title,
                    amount = amount,
                    categoryType = categoryType,
                    dueDay = dueDay,
                    reminderDaysBefore = reminderDaysBefore,
                    reminderEnabled = reminderEnabled,
                    note = note
                )
            } else {
                repository.updateBill(
                    billId = existing.id,
                    title = title,
                    amount = amount,
                    categoryType = categoryType,
                    dueDay = dueDay,
                    reminderDaysBefore = reminderDaysBefore,
                    reminderEnabled = reminderEnabled,
                    paidPeriod = existing.paidPeriod,
                    note = note
                )
            }
            _isSaving.value = false
            result.onSuccess {
                _snackbarEvents.tryEmit(
                    if (existing == null) "Pengingat tagihan ditambahkan." else "Tagihan diperbarui."
                )
                onSuccess()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menyimpan tagihan.")
            }
        }
    }

    fun toggleBillPaid(bill: BillReminder, recordExpense: Boolean) {
        val periodKey = FormatUtils.currentPeriodKey()
        val currentlyPaid = bill.paidForPeriod(periodKey)
        val newPaidPeriod = if (currentlyPaid) "" else periodKey

        viewModelScope.launch {
            val result = repository.setBillPaidPeriod(bill.id, newPaidPeriod)
            result.onSuccess {
                if (!currentlyPaid && recordExpense) {
                    val matchedCategory = when (bill.parsedCategoryType) {
                        BillCategoryType.PINJOL -> DefaultCategories.expense.first { it.id == "exp_pinjol" }
                        BillCategoryType.PAYLATER -> DefaultCategories.expense.first { it.id == "exp_paylater" }
                        BillCategoryType.UTILITY -> DefaultCategories.expense.first { it.id == "exp_utility" }
                        BillCategoryType.OTHER -> DefaultCategories.expense.first { it.id == "exp_utility" }
                    }
                    repository.addTransaction(
                        title = "Bayar ${bill.title}",
                        amount = bill.amount,
                        type = TransactionType.EXPENSE,
                        frequency = TransactionFrequency.MONTHLY,
                        category = matchedCategory,
                        occurredAtMillis = System.currentTimeMillis(),
                        note = "Dicatat otomatis dari pembayaran tagihan"
                    )
                    _snackbarEvents.tryEmit("${bill.title} ditandai lunas & dicatat ke pengeluaran.")
                } else if (!currentlyPaid) {
                    _snackbarEvents.tryEmit("${bill.title} ditandai lunas bulan ini.")
                } else {
                    _snackbarEvents.tryEmit("Status ${bill.title} dikembalikan ke belum dibayar.")
                }
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal memperbarui status tagihan.")
            }
        }
    }

    fun toggleBillReminder(bill: BillReminder, enabled: Boolean) {
        viewModelScope.launch {
            repository.setBillReminderEnabled(bill.id, enabled)
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal mengubah pengingat.")
                }
        }
    }

    fun deleteBill(billId: String) {
        viewModelScope.launch {
            repository.deleteBill(billId)
                .onSuccess { _snackbarEvents.tryEmit("Tagihan dihapus.") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menghapus tagihan.") }
        }
    }

    companion object {
        private const val TAG = "FinanceVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
