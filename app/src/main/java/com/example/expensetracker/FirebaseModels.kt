package com.example.expensetracker

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Calendar

data class TransactionItem(
    val id: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val type: String = "EXPENSE", // "EXPENSE" hoặc "INCOME"
    val category: String = "",
    val itemsDetail: String = "",
    val isMainIncome: Boolean = false,
    val date: Long = System.currentTimeMillis()
)

data class JarItem(
    val id: String = "",
    val name: String = "",
    val groupType: String = "EXPENSE", // "FIXED" (Cố định tháng), "EXPENSE" (Sinh hoạt ngày), "SAVING" (Tiết kiệm)
    val subPercent: Int = 0,
    val targetAmount: Double = 0.0,
    val deadlineMillis: Long = 0L
)

data class IncomeSchedule(
    val id: String = "",
    val title: String = "",
    val totalAmount: Double = 0.0,
    val perInstallmentAmount: Double = 0.0,
    val totalInstallments: Int = 1,
    val receivedInstallments: Int = 1,
    val intervalDays: Int = 10,
    val expenseRatio: Int = 60,
    val nextReceiveMillis: Long = 0L
)

data class AllocationConfig(
    val isOnboarded: Boolean = false,
    val expenseMasterPercent: Int = 67,
    val monthlyFixedBase: Double = 0.0,     // Tiền cố định đầu tháng (VD: 3tr tiền trọ)
    val monthlyBudgetBase: Double = 0.0,    // Tiền sinh hoạt hàng tháng (VD: 3tr tiền SH)
    val dailyLimitAmount: Double = 0.0,     // Hạn mức chi tiêu 1 ngày
    val activeMonthKey: String = ""
) {
    companion object {
        fun currentMonthKey(): String {
            val cal = Calendar.getInstance()
            return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH) + 1}"
        }
    }
}

class FirestoreRepository {
    private val db = FirebaseFirestore.getInstance()
    private val txCollection = db.collection("transactions")
    private val jarCollection = db.collection("jars")
    private val scheduleCollection = db.collection("income_schedules")
    private val configDoc = db.collection("settings").document("allocation")

    fun getTransactionsFlow(): Flow<List<TransactionItem>> = callbackFlow {
        val listener = txCollection.addSnapshotListener { snapshot, error ->
            if (error != null) return@addSnapshotListener
            val list = snapshot?.documents?.mapNotNull { doc ->
                doc.toObject(TransactionItem::class.java)?.copy(id = doc.id)
            }?.sortedByDescending { it.date } ?: emptyList()
            trySend(list)
        }
        awaitClose { listener.remove() }
    }

    fun getJarsFlow(): Flow<List<JarItem>> = callbackFlow {
        val listener = jarCollection.addSnapshotListener { snapshot, error ->
            if (error != null) return@addSnapshotListener
            val list = snapshot?.documents?.mapNotNull { doc ->
                doc.toObject(JarItem::class.java)?.copy(id = doc.id)
            } ?: emptyList()
            trySend(list)
        }
        awaitClose { listener.remove() }
    }

    fun getSchedulesFlow(): Flow<List<IncomeSchedule>> = callbackFlow {
        val listener = scheduleCollection.addSnapshotListener { snapshot, error ->
            if (error != null) return@addSnapshotListener
            val list = snapshot?.documents?.mapNotNull { doc ->
                doc.toObject(IncomeSchedule::class.java)?.copy(id = doc.id)
            } ?: emptyList()
            trySend(list)
        }
        awaitClose { listener.remove() }
    }

    fun getConfigFlow(): Flow<AllocationConfig> = callbackFlow {
        val listener = configDoc.addSnapshotListener { snapshot, error ->
            if (error != null) return@addSnapshotListener
            val cfg = snapshot?.toObject(AllocationConfig::class.java) ?: AllocationConfig()
            trySend(cfg)
        }
        awaitClose { listener.remove() }
    }

    suspend fun addTransaction(tx: TransactionItem) {
        val docRef = txCollection.document()
        docRef.set(tx.copy(id = docRef.id)).await()
    }

    suspend fun deleteTransaction(id: String) {
        if (id.isNotBlank()) txCollection.document(id).delete().await()
    }

    suspend fun saveJar(jar: JarItem) {
        val docRef = if (jar.id.isBlank()) jarCollection.document() else jarCollection.document(jar.id)
        docRef.set(jar.copy(id = docRef.id)).await()
    }

    suspend fun saveAllJars(jars: List<JarItem>) {
        val batch = db.batch()
        for (jar in jars) {
            val docRef = if (jar.id.isBlank()) jarCollection.document() else jarCollection.document(jar.id)
            batch.set(docRef, jar.copy(id = docRef.id))
        }
        batch.commit().await()
    }

    suspend fun deleteJar(id: String) {
        if (id.isNotBlank()) jarCollection.document(id).delete().await()
    }

    suspend fun saveSchedule(schedule: IncomeSchedule) {
        val docRef = if (schedule.id.isBlank()) scheduleCollection.document() else scheduleCollection.document(schedule.id)
        docRef.set(schedule.copy(id = docRef.id)).await()
    }

    suspend fun deleteSchedule(id: String) {
        if (id.isNotBlank()) scheduleCollection.document(id).delete().await()
    }

    suspend fun updateConfig(config: AllocationConfig) {
        configDoc.set(config).await()
    }

    suspend fun resetAllData() {
        val txs = txCollection.get().await()
        val jars = jarCollection.get().await()
        val schs = scheduleCollection.get().await()
        val batch = db.batch()
        txs.documents.forEach { batch.delete(it.reference) }
        jars.documents.forEach { batch.delete(it.reference) }
        schs.documents.forEach { batch.delete(it.reference) }
        batch.set(configDoc, AllocationConfig(isOnboarded = false))
        batch.commit().await()
    }
}