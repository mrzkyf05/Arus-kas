package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FinanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")

    private fun validateColorHex(hex: String): String =
        if (hex.matches(Regex("^#[0-9a-fA-F]{6,8}$"))) hex else "#059669"

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeTransactions(userId: String): Flow<List<FinanceTransaction>> = flow {
        val path = "users/$userId/transactions"
        emitAll(
            userDoc(userId).collection("transactions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FinanceTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<FinanceTransaction> { it.occurredAtMillis }
                            .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCategories(userId: String): Flow<List<CustomCategory>> = flow {
        val path = "users/$userId/categories"
        emitAll(
            userDoc(userId).collection("categories")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CustomCategory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBills(userId: String): Flow<List<BillReminder>> = flow {
        val path = "users/$userId/bills"
        emitAll(
            userDoc(userId).collection("bills")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BillReminder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.dueDay }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addTransaction(
        title: String,
        amount: Long,
        type: TransactionType,
        frequency: TransactionFrequency,
        category: CategoryOption,
        occurredAtMillis: Long,
        note: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Nama transaksi tidak boleh kosong." }
            require(amount in 1L..100_000_000_000L) { "Nominal harus lebih dari Rp0." }
            require(occurredAtMillis > 0L) { "Tanggal transaksi tidak valid." }

            val docRef = userDoc(uid).collection("transactions").document()
            docPath = docRef.path
            val cleanNote = note?.trim()?.take(200)?.takeIf { it.isNotEmpty() }

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to cleanTitle,
                "amount" to amount,
                "type" to type.name,
                "frequency" to frequency.name,
                "categoryId" to category.id.take(80).ifBlank { "other" },
                "categoryName" to category.name.take(40).ifBlank { "Lainnya" },
                "categoryColorHex" to validateColorHex(category.colorHex),
                "categoryIconKey" to category.iconKey.take(30).ifBlank { "category" },
                "occurredAtMillis" to occurredAtMillis,
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(
        transactionId: String,
        title: String,
        amount: Long,
        type: TransactionType,
        frequency: TransactionFrequency,
        category: CategoryOption,
        occurredAtMillis: Long,
        note: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            require(transactionId.isNotBlank()) { "ID transaksi tidak valid." }
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Nama transaksi tidak boleh kosong." }
            require(amount in 1L..100_000_000_000L) { "Nominal harus lebih dari Rp0." }
            require(occurredAtMillis > 0L) { "Tanggal transaksi tidak valid." }

            val docRef = userDoc(uid).collection("transactions").document(transactionId)
            docPath = docRef.path
            val cleanNote = note?.trim()?.take(200)?.takeIf { it.isNotEmpty() }

            val updates = mutableMapOf<String, Any?>(
                "title" to cleanTitle,
                "amount" to amount,
                "type" to type.name,
                "frequency" to frequency.name,
                "categoryId" to category.id.take(80).ifBlank { "other" },
                "categoryName" to category.name.take(40).ifBlank { "Lainnya" },
                "categoryColorHex" to validateColorHex(category.colorHex),
                "categoryIconKey" to category.iconKey.take(30).ifBlank { "category" },
                "occurredAtMillis" to occurredAtMillis,
                "note" to (cleanNote ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(transactionId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("transactions").document(transactionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addCategory(
        name: String,
        type: TransactionType,
        defaultFrequency: TransactionFrequency,
        colorHex: String,
        iconKey: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/categories"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(40)
            require(cleanName.isNotEmpty()) { "Nama kategori tidak boleh kosong." }

            val docRef = userDoc(uid).collection("categories").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "type" to type.name,
                "defaultFrequency" to defaultFrequency.name,
                "colorHex" to validateColorHex(colorHex),
                "iconKey" to iconKey.take(30).ifBlank { "category" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCategory(
        categoryId: String,
        name: String,
        type: TransactionType,
        defaultFrequency: TransactionFrequency,
        colorHex: String,
        iconKey: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/categories/$categoryId"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(40)
            require(cleanName.isNotEmpty()) { "Nama kategori tidak boleh kosong." }
            val docRef = userDoc(uid).collection("categories").document(categoryId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "name" to cleanName,
                    "type" to type.name,
                    "defaultFrequency" to defaultFrequency.name,
                    "colorHex" to validateColorHex(colorHex),
                    "iconKey" to iconKey.take(30).ifBlank { "category" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/categories/$categoryId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("categories").document(categoryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addBill(
        title: String,
        amount: Long,
        categoryType: BillCategoryType,
        dueDay: Int,
        reminderDaysBefore: Int,
        reminderEnabled: Boolean,
        note: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bills"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Nama tagihan tidak boleh kosong." }
            require(amount in 1L..100_000_000_000L) { "Nominal tagihan harus lebih dari Rp0." }
            require(dueDay in 1..31) { "Tanggal jatuh tempo harus 1 sampai 31." }
            require(reminderDaysBefore in 0..14) { "Pengingat maksimal 14 hari sebelum jatuh tempo." }

            val docRef = userDoc(uid).collection("bills").document()
            docPath = docRef.path
            val cleanNote = note?.trim()?.take(200)?.takeIf { it.isNotEmpty() }

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to cleanTitle,
                "amount" to amount,
                "categoryType" to categoryType.name,
                "dueDay" to dueDay.toLong(),
                "reminderDaysBefore" to reminderDaysBefore.toLong(),
                "reminderEnabled" to reminderEnabled,
                "paidPeriod" to "",
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBill(
        billId: String,
        title: String,
        amount: Long,
        categoryType: BillCategoryType,
        dueDay: Int,
        reminderDaysBefore: Int,
        reminderEnabled: Boolean,
        paidPeriod: String,
        note: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bills/$billId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Nama tagihan tidak boleh kosong." }
            require(amount in 1L..100_000_000_000L) { "Nominal tagihan harus lebih dari Rp0." }
            require(dueDay in 1..31) { "Tanggal jatuh tempo harus 1 sampai 31." }
            require(reminderDaysBefore in 0..14) { "Pengingat maksimal 14 hari sebelum jatuh tempo." }

            val docRef = userDoc(uid).collection("bills").document(billId)
            docPath = docRef.path
            val cleanNote = note?.trim()?.take(200)?.takeIf { it.isNotEmpty() }

            val updates = mutableMapOf<String, Any?>(
                "title" to cleanTitle,
                "amount" to amount,
                "categoryType" to categoryType.name,
                "dueDay" to dueDay.toLong(),
                "reminderDaysBefore" to reminderDaysBefore.toLong(),
                "reminderEnabled" to reminderEnabled,
                "paidPeriod" to paidPeriod,
                "note" to (cleanNote ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setBillPaidPeriod(billId: String, paidPeriod: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bills/$billId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("bills").document(billId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "paidPeriod" to paidPeriod,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setBillReminderEnabled(billId: String, enabled: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bills/$billId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("bills").document(billId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "reminderEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBill(billId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bills/$billId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("bills").document(billId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
