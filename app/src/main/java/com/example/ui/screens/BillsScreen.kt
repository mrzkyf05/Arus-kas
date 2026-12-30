package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BillReminder
import com.example.data.ThemePreference
import com.example.notifications.BillReminderScheduler
import com.example.ui.FinanceDashboardSnapshot
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.LocalFinancePalette
import com.example.util.FormatUtils

@Composable
fun BillsScreen(
    snapshot: FinanceDashboardSnapshot,
    userEmail: String,
    themePreference: ThemePreference,
    globalRemindersEnabled: Boolean,
    onChangeThemePreference: (ThemePreference) -> Unit,
    onToggleGlobalReminders: (Boolean) -> Unit,
    onAddBill: () -> Unit,
    onEditBill: (BillReminder) -> Unit,
    onDeleteBill: (String) -> Unit,
    onToggleBillPaid: (BillReminder, Boolean) -> Unit,
    onToggleBillReminder: (BillReminder, Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalFinancePalette.current
    var hasPermission by remember { mutableStateOf(BillReminderScheduler.hasNotificationPermission(context)) }
    var billPendingPay by remember { mutableStateOf<BillReminder?>(null) }
    var billPendingDelete by remember { mutableStateOf<BillReminder?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (granted) {
            onToggleGlobalReminders(true)
            BillReminderScheduler.sendTestNotification(context, snapshot.bills.firstOrNull())
        }
    }

    val unpaidBills = snapshot.bills.filter { !it.paidForPeriod(snapshot.currentPeriodKey) }
    val paidBills = snapshot.bills.filter { it.paidForPeriod(snapshot.currentPeriodKey) }
    val unpaidTotal = unpaidBills.sumOf { it.amount }
    val paidTotal = paidBills.sumOf { it.amount }

    billPendingPay?.let { bill ->
        val isPaid = bill.paidForPeriod(snapshot.currentPeriodKey)
        if (!isPaid) {
            AlertDialog(
                onDismissRequest = { billPendingPay = null },
                title = { Text("Tandai Tagihan Lunas") },
                text = {
                    Text("Apakah \"${bill.title}\" (${FormatUtils.formatRupiah(bill.amount)}) juga ingin langsung dicatat sebagai pengeluaran bulan ini?")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onToggleBillPaid(bill, true)
                            billPendingPay = null
                        }
                    ) { Text("Lunas & Catat") }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            onToggleBillPaid(bill, false)
                            billPendingPay = null
                        }
                    ) { Text("Lunas Saja") }
                }
            )
        } else {
            onToggleBillPaid(bill, false)
            billPendingPay = null
        }
    }

    billPendingDelete?.let { bill ->
        AlertDialog(
            onDismissRequest = { billPendingDelete = null },
            title = { Text("Hapus Tagihan?") },
            text = { Text("Tagihan \"${bill.title}\" dan jadwal pengingatnya akan dihapus.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteBill(bill.id)
                        billPendingDelete = null
                    }
                ) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { billPendingDelete = null }) { Text("Batal") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Tagihan & Pengaturan",
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        text = "Pinjol, PayLater, & pengingat otomatis",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onAddBill,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_bill_header_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tambah")
                }
            }
        }

        // Summary Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "Belum Dibayar",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            FormatUtils.formatCompactRupiah(unpaidTotal),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.expense
                        )
                        Text(
                            "${unpaidBills.size} tagihan aktif",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "Lunas Bulan Ini",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            FormatUtils.formatCompactRupiah(paidTotal),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.income
                        )
                        Text(
                            "${paidBills.size} tagihan selesai",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Automated Notification Settings Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (globalRemindersEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    "Pengingat Tagihan Otomatis",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    if (hasPermission) "Aktif setiap pukul 08.30 sesuai H-jadwal"
                                    else "Izinkan notifikasi agar pengingat masuk tepat waktu",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = globalRemindersEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPermission) {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onToggleGlobalReminders(enabled)
                                }
                            },
                            modifier = Modifier.testTag("global_reminder_switch")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPermission) {
                            Button(
                                onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Izinkan Notifikasi")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPermission) {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    BillReminderScheduler.sendTestNotification(
                                        context = context,
                                        upcomingBill = unpaidBills.firstOrNull()
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_notification_button")
                        ) {
                            Text("Uji Notifikasi")
                        }
                    }
                }
            }
        }

        // Bills List
        if (snapshot.bills.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "Belum ada jadwal tagihan",
                    subtitle = "Tambahkan tagihan pinjol, paylater, listrik, atau internet untuk menerima notifikasi pengingat otomatis sebelum jatuh tempo.",
                    actionLabel = "Tambah Tagihan Pertama",
                    onAction = onAddBill
                )
            }
        } else {
            items(snapshot.bills, key = { it.id }) { bill ->
                val isPaid = bill.paidForPeriod(snapshot.currentPeriodKey)
                val catColor = FormatUtils.parseColor(bill.parsedCategoryType.colorHex)
                val daysDiff = FormatUtils.daysUntilDue(bill.dueDay.toInt())

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onEditBill(bill) }
                        .testTag("bill_item_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(catColor.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = FormatUtils.categoryIcon(bill.parsedCategoryType.iconKey),
                                    contentDescription = bill.parsedCategoryType.labelId,
                                    tint = catColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bill.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "${bill.parsedCategoryType.labelId} • Tgl ${bill.dueDay}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "• ${FormatUtils.dueBadgeText(bill.dueDay.toInt(), isPaid)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = when {
                                            isPaid -> palette.income
                                            daysDiff <= 3 -> palette.expense
                                            else -> MaterialTheme.colorScheme.secondary
                                        }
                                    )
                                }
                            }
                            IconButton(onClick = { billPendingDelete = bill }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus tagihan",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = FormatUtils.formatRupiah(bill.amount),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isPaid) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = { onToggleBillReminder(bill, !bill.reminderEnabled) }
                                ) {
                                    Icon(
                                        imageVector = if (bill.reminderEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                        contentDescription = "Toggle pengingat tagihan",
                                        tint = if (bill.reminderEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (isPaid) {
                                    OutlinedButton(
                                        onClick = { billPendingPay = bill },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = palette.income,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Lunas", color = palette.income)
                                    }
                                } else {
                                    Button(
                                        onClick = { billPendingPay = bill },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Tandai Lunas")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Theme & Account Settings Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tampilan Mode Gelap / Terang", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemePreference.entries.forEach { pref ->
                            FilterChip(
                                selected = themePreference == pref,
                                onClick = { onChangeThemePreference(pref) },
                                label = { Text(pref.labelId) },
                                modifier = Modifier.testTag("theme_chip_${pref.name.lowercase()}")
                            )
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
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Akun Google", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = userEmail.ifBlank { "Tersambung" },
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("sign_out_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Keluar", color = Color(0xFFDC2626))
                            }
                        }
                    }
                }
            }
        }
    }
}
