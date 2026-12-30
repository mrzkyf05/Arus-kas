package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.BillCategoryType
import com.example.data.BillReminder
import com.example.data.PreferencesManager
import com.example.util.FormatUtils
import java.util.Calendar

object BillReminderScheduler {
    const val CHANNEL_ID = "aruskas_bill_reminders"
    private const val EXTRA_BILL_ID = "extra_bill_id"
    private const val EXTRA_BILL_TITLE = "extra_bill_title"
    private const val EXTRA_BILL_AMOUNT = "extra_bill_amount"
    private const val EXTRA_BILL_TYPE = "extra_bill_type"
    private const val EXTRA_DUE_DAY = "extra_due_day"
    private const val EXTRA_DAYS_BEFORE = "extra_days_before"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun syncReminders(
        context: Context,
        bills: List<BillReminder>,
        globalEnabled: Boolean
    ) {
        ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val currentPeriod = FormatUtils.currentPeriodKey()

        bills.forEach { bill ->
            val requestCode = (bill.id.hashCode() and 0x7FFFFFFF)
            val intent = Intent(context, BillReminderReceiver::class.java).apply {
                putExtra(EXTRA_BILL_ID, bill.id)
                putExtra(EXTRA_BILL_TITLE, bill.title)
                putExtra(EXTRA_BILL_AMOUNT, bill.amount)
                putExtra(EXTRA_BILL_TYPE, bill.categoryType)
                putExtra(EXTRA_DUE_DAY, bill.dueDay.toInt())
                putExtra(EXTRA_DAYS_BEFORE, bill.reminderDaysBefore.toInt())
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            if (!globalEnabled || !bill.reminderEnabled || bill.paidForPeriod(currentPeriod)) {
                alarmManager.cancel(pendingIntent)
                return@forEach
            }

            val triggerAt = computeNextTriggerMillis(
                dueDay = bill.dueDay.toInt(),
                daysBefore = bill.reminderDaysBefore.toInt()
            )
            // Use standard non-exact AlarmManager scheduling (Play-policy compliant, no SCHEDULE_EXACT_ALARM)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        }
    }

    fun computeNextTriggerMillis(dueDay: Int, daysBefore: Int): Long {
        val now = Calendar.getInstance()
        val candidate = Calendar.getInstance().apply {
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, dueDay.coerceIn(1, maxDay))
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -daysBefore.coerceIn(0, 14))
        }
        if (candidate.timeInMillis <= now.timeInMillis) {
            candidate.set(Calendar.YEAR, now.get(Calendar.YEAR))
            candidate.set(Calendar.MONTH, now.get(Calendar.MONTH))
            candidate.add(Calendar.MONTH, 1)
            val nextMaxDay = candidate.getActualMaximum(Calendar.DAY_OF_MONTH)
            candidate.set(Calendar.DAY_OF_MONTH, dueDay.coerceIn(1, nextMaxDay))
            candidate.set(Calendar.HOUR_OF_DAY, 8)
            candidate.set(Calendar.MINUTE, 30)
            candidate.set(Calendar.SECOND, 0)
            candidate.set(Calendar.MILLISECOND, 0)
            candidate.add(Calendar.DAY_OF_YEAR, -daysBefore.coerceIn(0, 14))
        }
        return candidate.timeInMillis
    }

    fun showBillNotification(
        context: Context,
        notificationId: Int,
        title: String,
        amount: Long,
        categoryType: BillCategoryType,
        dueDay: Int,
        daysBefore: Int
    ) {
        if (!hasNotificationPermission(context)) return
        ensureNotificationChannel(context)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val tapPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val timingText = when (daysBefore) {
            0 -> "jatuh tempo hari ini"
            1 -> "jatuh tempo besok"
            else -> "jatuh tempo $daysBefore hari lagi (tgl $dueDay)"
        }
        val body = "${categoryType.labelId} sebesar ${FormatUtils.formatRupiah(amount)} $timingText."

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_aruskas)
            .setContentTitle("Pengingat Tagihan: $title")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(tapPendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    fun sendTestNotification(context: Context, upcomingBill: BillReminder?) {
        val sampleTitle = upcomingBill?.title ?: "Contoh Tagihan PayLater"
        val sampleAmount = upcomingBill?.amount ?: 350_000L
        val sampleType = upcomingBill?.parsedCategoryType ?: BillCategoryType.PAYLATER
        val sampleDue = upcomingBill?.dueDay?.toInt() ?: 25
        val sampleBefore = upcomingBill?.reminderDaysBefore?.toInt() ?: 3
        showBillNotification(
            context = context,
            notificationId = 9001,
            title = sampleTitle,
            amount = sampleAmount,
            categoryType = sampleType,
            dueDay = sampleDue,
            daysBefore = sampleBefore
        )
    }
}

class BillReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val billId = intent.getStringExtra("extra_bill_id") ?: return
        val title = intent.getStringExtra("extra_bill_title") ?: "Tagihan Bulanan"
        val amount = intent.getLongExtra("extra_bill_amount", 0L)
        val typeRaw = intent.getStringExtra("extra_bill_type")
        val dueDay = intent.getIntExtra("extra_due_day", 1)
        val daysBefore = intent.getIntExtra("extra_days_before", 3)

        val categoryType = BillCategoryType.safeParse(typeRaw)
        BillReminderScheduler.showBillNotification(
            context = context,
            notificationId = (billId.hashCode() and 0x7FFFFFFF),
            title = title,
            amount = amount,
            categoryType = categoryType,
            dueDay = dueDay,
            daysBefore = daysBefore
        )

        // Automatically schedule next month's reminder
        val prefs = PreferencesManager(context)
        if (prefs.globalRemindersEnabled.value) {
            val cached = prefs.readCachedBills()
            BillReminderScheduler.syncReminders(context, cached, globalEnabled = true)
        }
    }
}

class BillBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val prefs = PreferencesManager(context)
            if (prefs.globalRemindersEnabled.value) {
                BillReminderScheduler.syncReminders(
                    context = context,
                    bills = prefs.readCachedBills(),
                    globalEnabled = true
                )
            }
        }
    }
}
