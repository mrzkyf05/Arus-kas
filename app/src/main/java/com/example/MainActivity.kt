package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.BillReminder
import com.example.data.FinanceRepository
import com.example.data.FinanceTransaction
import com.example.data.PreferencesManager
import com.example.data.ThemePreference
import com.example.data.TransactionType
import com.example.notifications.BillReminderScheduler
import com.example.ui.FinanceDashboardSnapshot
import com.example.ui.FinanceViewModel
import com.example.ui.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.BillEditorSheet
import com.example.ui.screens.BillsScreen
import com.example.ui.screens.CustomCategoryManagerSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.TransactionEditorSheet
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.ArusKasTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class ArusKasTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    TRANSACTIONS(R.string.nav_transactions, Icons.Rounded.SwapVert, Icons.Outlined.SwapVert, "nav_transactions"),
    ANALYTICS(R.string.nav_analytics, Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_analytics"),
    BILLS(R.string.nav_bills, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_bills")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        BillReminderScheduler.ensureNotificationChannel(this)
        val prefs = PreferencesManager(this)

        setContent {
            val themePreference by prefs.themePreference.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (themePreference) {
                ThemePreference.SYSTEM -> systemDark
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }

            ArusKasTheme(darkTheme = useDarkTheme) {
                ArusKasRoot(
                    prefs = prefs,
                    themePreference = themePreference,
                    isDarkTheme = useDarkTheme
                )
            }
        }
    }
}

@Composable
private fun ArusKasRoot(
    prefs: PreferencesManager,
    themePreference: ThemePreference,
    isDarkTheme: Boolean
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedArusKasApp(
                currentUserId = uid,
                userName = user.displayName ?: user.email?.substringBefore("@") ?: "Sahabat",
                userEmail = user.email ?: "",
                prefs = prefs,
                themePreference = themePreference,
                isDarkTheme = isDarkTheme
            )
        }
    }
}

@Composable
private fun AuthenticatedArusKasApp(
    currentUserId: String,
    userName: String,
    userEmail: String,
    prefs: PreferencesManager,
    themePreference: ThemePreference,
    isDarkTheme: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: FinanceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                FinanceViewModel(FinanceRepository(db), currentUserId)
            }
        }
    )

    val dashboardUiState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val globalRemindersEnabled by prefs.globalRemindersEnabled.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by remember { mutableStateOf(ArusKasTab.HOME) }
    BackHandler(enabled = currentTab != ArusKasTab.HOME) {
        currentTab = ArusKasTab.HOME
    }

    var showTxSheet by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<FinanceTransaction?>(null) }
    var initialTxType by remember { mutableStateOf(TransactionType.EXPENSE) }

    var showCategoryManager by remember { mutableStateOf(false) }

    var showBillSheet by remember { mutableStateOf(false) }
    var editingBill by remember { mutableStateOf<BillReminder?>(null) }

    // Sync automated reminders whenever Firestore bills or global preference change
    val currentBills = (dashboardUiState as? UiState.Success)?.data?.bills
    LaunchedEffect(currentBills, globalRemindersEnabled) {
        if (currentBills != null) {
            prefs.saveCachedBills(currentBills)
            BillReminderScheduler.syncReminders(context, currentBills, globalRemindersEnabled)
        }
    }

    val toggleQuickTheme = {
        val next = if (isDarkTheme) ThemePreference.LIGHT else ThemePreference.DARK
        prefs.setThemePreference(next)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        ArusKasTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (dashboardUiState is UiState.Success && currentTab != ArusKasTab.ANALYTICS) {
                    FloatingActionButton(
                        onClick = {
                            if (currentTab == ArusKasTab.BILLS) {
                                editingBill = null
                                showBillSheet = true
                            } else {
                                editingTx = null
                                initialTxType = TransactionType.EXPENSE
                                showTxSheet = true
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("main_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = if (currentTab == ArusKasTab.BILLS) "Tambah tagihan" else "Tambah transaksi"
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        ArusKasTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    when (val state = dashboardUiState) {
                        is UiState.Loading -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator()
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    "Memuat data keuangan Anda...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is UiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Gagal memuat data",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = { signOutUser(credentialManager, scope) }
                                ) {
                                    Text("Masuk Ulang")
                                }
                            }
                        }

                        is UiState.Success -> {
                            val snapshot: FinanceDashboardSnapshot = state.data
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 760.dp)
                            ) {
                                when (currentTab) {
                                    ArusKasTab.HOME -> HomeScreen(
                                        snapshot = snapshot,
                                        userName = userName,
                                        isDarkTheme = isDarkTheme,
                                        onToggleTheme = toggleQuickTheme,
                                        onSelectPeriod = viewModel::selectPeriod,
                                        onQuickAddTransaction = { type ->
                                            editingTx = null
                                            initialTxType = type
                                            showTxSheet = true
                                        },
                                        onQuickAddBill = {
                                            editingBill = null
                                            showBillSheet = true
                                        },
                                        onEditTransaction = { tx ->
                                            editingTx = tx
                                            initialTxType = tx.parsedType
                                            showTxSheet = true
                                        },
                                        onOpenAllTransactions = { currentTab = ArusKasTab.TRANSACTIONS },
                                        onOpenAnalytics = { currentTab = ArusKasTab.ANALYTICS },
                                        onOpenBills = { currentTab = ArusKasTab.BILLS },
                                        onMarkBillPaid = { bill -> viewModel.toggleBillPaid(bill, recordExpense = true) }
                                    )

                                    ArusKasTab.TRANSACTIONS -> TransactionsScreen(
                                        snapshot = snapshot,
                                        onSelectPeriod = viewModel::selectPeriod,
                                        onShiftMonth = viewModel::shiftMonth,
                                        onOpenCategoryManager = { showCategoryManager = true },
                                        onAddTransaction = {
                                            editingTx = null
                                            initialTxType = TransactionType.EXPENSE
                                            showTxSheet = true
                                        },
                                        onEditTransaction = { tx ->
                                            editingTx = tx
                                            initialTxType = tx.parsedType
                                            showTxSheet = true
                                        },
                                        onDeleteTransaction = viewModel::deleteTransaction
                                    )

                                    ArusKasTab.ANALYTICS -> AnalyticsScreen(
                                        snapshot = snapshot,
                                        onSelectPeriod = viewModel::selectPeriod,
                                        onShiftMonth = viewModel::shiftMonth
                                    )

                                    ArusKasTab.BILLS -> BillsScreen(
                                        snapshot = snapshot,
                                        userEmail = userEmail,
                                        themePreference = themePreference,
                                        globalRemindersEnabled = globalRemindersEnabled,
                                        onChangeThemePreference = prefs::setThemePreference,
                                        onToggleGlobalReminders = { enabled ->
                                            prefs.setGlobalRemindersEnabled(enabled)
                                            BillReminderScheduler.syncReminders(context, snapshot.bills, enabled)
                                        },
                                        onAddBill = {
                                            editingBill = null
                                            showBillSheet = true
                                        },
                                        onEditBill = { bill ->
                                            editingBill = bill
                                            showBillSheet = true
                                        },
                                        onDeleteBill = viewModel::deleteBill,
                                        onToggleBillPaid = viewModel::toggleBillPaid,
                                        onToggleBillReminder = viewModel::toggleBillReminder,
                                        onSignOut = {
                                            signOutUser(credentialManager, scope)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val successSnapshot = (dashboardUiState as? UiState.Success)?.data
    if (showTxSheet && successSnapshot != null) {
        TransactionEditorSheet(
            existing = editingTx,
            initialType = initialTxType,
            customCategories = successSnapshot.customCategories,
            isSaving = isSaving,
            onDismiss = {
                showTxSheet = false
                editingTx = null
            },
            onOpenCategoryManager = {
                showCategoryManager = true
            },
            onSave = { existingId, title, amount, type, freq, category, occurredAt, note ->
                viewModel.saveTransaction(
                    existingId = existingId,
                    title = title,
                    amount = amount,
                    type = type,
                    frequency = freq,
                    category = category,
                    occurredAtMillis = occurredAt,
                    note = note,
                    onSuccess = {
                        showTxSheet = false
                        editingTx = null
                    }
                )
            },
            onDelete = { txId ->
                viewModel.deleteTransaction(txId)
                showTxSheet = false
                editingTx = null
            }
        )
    }

    if (showCategoryManager && successSnapshot != null) {
        CustomCategoryManagerSheet(
            customCategories = successSnapshot.customCategories,
            isSaving = isSaving,
            onDismiss = { showCategoryManager = false },
            onSave = { existingId, name, type, freq, colorHex, iconKey ->
                viewModel.saveCustomCategory(
                    existingId = existingId,
                    name = name,
                    type = type,
                    defaultFrequency = freq,
                    colorHex = colorHex,
                    iconKey = iconKey,
                    onSuccess = { /* keep sheet open so user sees saved custom category */ }
                )
            },
            onDelete = viewModel::deleteCustomCategory
        )
    }

    if (showBillSheet) {
        BillEditorSheet(
            existing = editingBill,
            isSaving = isSaving,
            onDismiss = {
                showBillSheet = false
                editingBill = null
            },
            onSave = { existing, title, amount, type, dueDay, daysBefore, enabled, note ->
                viewModel.saveBill(
                    existing = existing,
                    title = title,
                    amount = amount,
                    categoryType = type,
                    dueDay = dueDay,
                    reminderDaysBefore = daysBefore,
                    reminderEnabled = enabled,
                    note = note,
                    onSuccess = {
                        showBillSheet = false
                        editingBill = null
                    }
                )
            },
            onDelete = { billId ->
                viewModel.deleteBill(billId)
                showBillSheet = false
                editingBill = null
            }
        )
    }
}
