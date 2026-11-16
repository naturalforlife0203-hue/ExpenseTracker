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
    val type: String = "EXPENSE",
    val category: String = "",
    val itemsDetail: String = "",
    val isMainIncome: Boolean = false,
    val date: Long = System.currentTimeMillis()
)

data class JarItem(
    val id: String = "",
    val name: String = "",
    val groupType: String = "EXPENSE",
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
    val isOnboarded: Boolean = true,
    val expenseMasterPercent: Int = 67,
    val monthlyFixedBase: Double = 0.0,
    val monthlyBudgetBase: Double = 3_000_000.0,
    val dailyLimitAmount: Double = 100_000.0,
    val rolloverSurplusAmount: Double = 0.0,
    val activeMonthKey: String = "",
    val userName: String = "Neko",
    val userTierBadge: String = "NGƯỜI CỪ KHÔI",
    val userMotto: String = "I luv Messi",
    val avatarEmoji: String = "🦊",
    val avatarBase64: String = "",
    val tetThemeActive: Boolean = false, // Không đặt tên "is..." để Firestore deserialize chính xác
    val accountEmail: String = "khoigia@vku.udn.vn",
    val accountPassword: String = "123456",
    val loggedIn: Boolean = true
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
}