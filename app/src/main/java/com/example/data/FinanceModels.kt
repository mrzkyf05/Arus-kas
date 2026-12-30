package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TransactionType(val labelId: String) {
    INCOME("Pemasukan"),
    EXPENSE("Pengeluaran");

    companion object {
        fun safeParse(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class TransactionFrequency(val labelId: String) {
    DAILY("Harian"),
    MONTHLY("Bulanan");

    companion object {
        fun safeParse(raw: String?): TransactionFrequency =
            entries.firstOrNull { it.name == raw } ?: DAILY
    }
}

enum class BillCategoryType(val labelId: String, val colorHex: String, val iconKey: String) {
    PINJOL("Pinjol", "#7C3AED", "account_balance"),
    PAYLATER("PayLater", "#D97706", "credit_card"),
    UTILITY("Tagihan Rutin", "#0284C7", "receipt_long"),
    OTHER("Cicilan Lain", "#0D9488", "event_repeat");

    companion object {
        fun safeParse(raw: String?): BillCategoryType =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class TimePeriodFilter(val labelId: String) {
    DAILY("Harian"),
    WEEKLY("Mingguan"),
    MONTHLY("Bulanan")
}

enum class ThemePreference(val labelId: String) {
    SYSTEM("Sistem"),
    LIGHT("Terang"),
    DARK("Gelap")
}

@Keep
@IgnoreExtraProperties
data class FinanceTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Long = 0L,
    val type: String = TransactionType.EXPENSE.name,
    val frequency: String = TransactionFrequency.DAILY.name,
    val categoryId: String = "",
    val categoryName: String = "",
    val categoryColorHex: String = "#059669",
    val categoryIconKey: String = "category",
    val occurredAtMillis: Long = 0L,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: TransactionType get() = TransactionType.safeParse(type)
    val parsedFrequency: TransactionFrequency get() = TransactionFrequency.safeParse(frequency)
}

@Keep
@IgnoreExtraProperties
data class CustomCategory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val defaultFrequency: String = TransactionFrequency.DAILY.name,
    val colorHex: String = "#059669",
    val iconKey: String = "category",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: TransactionType get() = TransactionType.safeParse(type)
    val parsedFrequency: TransactionFrequency get() = TransactionFrequency.safeParse(defaultFrequency)
}

@Keep
@IgnoreExtraProperties
data class BillReminder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Long = 0L,
    val categoryType: String = BillCategoryType.PAYLATER.name,
    val dueDay: Long = 1L,
    val reminderDaysBefore: Long = 3L,
    val reminderEnabled: Boolean = true,
    val paidPeriod: String = "",
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategoryType: BillCategoryType get() = BillCategoryType.safeParse(categoryType)
    fun paidForPeriod(periodKey: String): Boolean = paidPeriod == periodKey
}

data class CategoryOption(
    val id: String,
    val name: String,
    val type: TransactionType,
    val defaultFrequency: TransactionFrequency,
    val colorHex: String,
    val iconKey: String,
    val customRecord: CustomCategory? = null
)

object DefaultCategories {
    val income: List<CategoryOption> = listOf(
        CategoryOption("inc_salary", "Gaji", TransactionType.INCOME, TransactionFrequency.MONTHLY, "#059669", "payments"),
        CategoryOption("inc_bonus", "Bonus", TransactionType.INCOME, TransactionFrequency.MONTHLY, "#0D9488", "card_giftcard"),
        CategoryOption("inc_freelance", "Freelance", TransactionType.INCOME, TransactionFrequency.DAILY, "#0284C7", "work"),
        CategoryOption("inc_business", "Usaha / Jualan", TransactionType.INCOME, TransactionFrequency.DAILY, "#16A34A", "storefront"),
        CategoryOption("inc_invest", "Investasi", TransactionType.INCOME, TransactionFrequency.MONTHLY, "#CA8A04", "trending_up"),
        CategoryOption("inc_pocket", "Uang Saku", TransactionType.INCOME, TransactionFrequency.DAILY, "#0891B2", "savings")
    )

    val expense: List<CategoryOption> = listOf(
        CategoryOption("exp_food", "Makan Harian", TransactionType.EXPENSE, TransactionFrequency.DAILY, "#EF4444", "restaurant"),
        CategoryOption("exp_transport", "Transportasi", TransactionType.EXPENSE, TransactionFrequency.DAILY, "#F97316", "directions_car"),
        CategoryOption("exp_entertainment", "Hiburan", TransactionType.EXPENSE, TransactionFrequency.DAILY, "#EC4899", "movie"),
        CategoryOption("exp_pinjol", "Pinjol", TransactionType.EXPENSE, TransactionFrequency.MONTHLY, "#7C3AED", "account_balance"),
        CategoryOption("exp_paylater", "PayLater", TransactionType.EXPENSE, TransactionFrequency.MONTHLY, "#D97706", "credit_card"),
        CategoryOption("exp_shopping", "Belanja", TransactionType.EXPENSE, TransactionFrequency.DAILY, "#E11D48", "shopping_bag"),
        CategoryOption("exp_utility", "Tagihan & Utilitas", TransactionType.EXPENSE, TransactionFrequency.MONTHLY, "#0284C7", "receipt_long"),
        CategoryOption("exp_health", "Kesehatan", TransactionType.EXPENSE, TransactionFrequency.DAILY, "#10B981", "medical_services"),
        CategoryOption("exp_education", "Pendidikan", TransactionType.EXPENSE, TransactionFrequency.MONTHLY, "#4F46E5", "school")
    )

    fun all(customCategories: List<CustomCategory>): List<CategoryOption> {
        val customOptions = customCategories.map {
            CategoryOption(
                id = it.id,
                name = it.name,
                type = it.parsedType,
                defaultFrequency = it.parsedFrequency,
                colorHex = it.colorHex,
                iconKey = it.iconKey,
                customRecord = it
            )
        }
        return income + expense + customOptions
    }

    fun forType(type: TransactionType, customCategories: List<CustomCategory>): List<CategoryOption> =
        all(customCategories).filter { it.type == type }

    val availableColorHexes = listOf(
        "#059669", "#0284C7", "#7C3AED", "#D97706",
        "#EF4444", "#EC4899", "#0D9488", "#4F46E5",
        "#F97316", "#16A34A", "#E11D48", "#64748B"
    )

    val availableIconKeys = listOf(
        "restaurant", "directions_car", "movie", "account_balance",
        "credit_card", "shopping_bag", "receipt_long", "payments",
        "work", "storefront", "trending_up", "savings",
        "coffee", "medical_services", "school", "home",
        "pets", "flight", "card_giftcard", "category"
    )
}
