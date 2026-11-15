package com.example.expensetracker

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

data class ExpenseUiState(
    val transactions: List<TransactionItem> = emptyList(),
    val jars: List<JarItem> = emptyList(),
    val schedules: List<IncomeSchedule> = emptyList(),
    val config: AllocationConfig = AllocationConfig(),
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val balance: Double = 0.0,
    val insights: List<String> = emptyList()
)

data class ChatMessage(
    val id: Long = System.nanoTime(),
    val text: String,
    val isUser: Boolean,
    val imageBitmap: Bitmap? = null,
    val scannedReceipt: ScannedReceiptResult? = null
)

class ExpenseViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = FirestoreRepository()

    val uiState: StateFlow<ExpenseUiState> = combine(
        repo.getTransactionsFlow(),
        repo.getJarsFlow(),
        repo.getSchedulesFlow(),
        repo.getConfigFlow()
    ) { transactions, jars, schedules, config ->
        val totalIncome = transactions.filter { it.type == "INCOME" }.sumOf { it.amount }
        val totalExpense = transactions.filter { it.type == "EXPENSE" }.sumOf { it.amount }
        val insights = LocalAiEngine.generateFinancialAdvice(transactions, jars)

        ExpenseUiState(
            transactions = transactions,
            jars = jars,
            schedules = schedules,
            config = config,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            balance = totalIncome - totalExpense,
            insights = insights
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ExpenseUiState()
    )

    // Cờ cục bộ giúp chuyển thẳng vào app sau khi bấm "Bắt đầu thôi!" mà không bị kẹt chờ mạng
    var localOnboardedOverride by mutableStateOf(false)
        private set

    var showSetupSplash by mutableStateOf(false)
        private set

    var isThinking by mutableStateOf(false)
        private set

    var pendingImageBitmap by mutableStateOf<Bitmap?>(null)
        private set

    private var lastScannedReceipt: ScannedReceiptResult? = null

    var chatMessages by mutableStateOf(
        listOf(ChatMessage(text = "Chào bạn, hôm nay thế nào?", isUser = false))
    )
        private set

    fun attachPendingImage(bitmap: Bitmap) {
        pendingImageBitmap = bitmap
    }

    fun clearPendingImage() {
        pendingImageBitmap = null
    }

    // Hoàn tất Onboarding 3 bước: Lưu cấu hình hũ, tiền tháng, hạn mức ngày & chạy Splash Animation
    fun completeOnboarding(
        fixedEstimates: Map<String, Double>,
        expenseEstimates: Map<String, Double>,
        savingGoals: Map<String, Double>,
        monthlyLivingIncome: Double,
        expenseMasterPct: Int,
        dailyLimit: Double
    ) {
        localOnboardedOverride = true
        showSetupSplash = true

        viewModelScope.launch {
            try {
                val fixedJars = fixedEstimates.entries.map { entry ->
                    JarItem(
                        name = entry.key,
                        groupType = "FIXED",
                        subPercent = 100,
                        targetAmount = entry.value
                    )
                }

                val totalExpEst = expenseEstimates.values.sum().coerceAtLeast(1.0)
                val expJars = expenseEstimates.entries.mapIndexed { idx, entry ->
                    val pct = ((entry.value / totalExpEst) * 100).toInt()
                    val sumPrev = expenseEstimates.entries.take(idx).sumOf { ((it.value / totalExpEst) * 100).toInt() }
                    JarItem(
                        name = entry.key,
                        groupType = "EXPENSE",
                        subPercent = if (idx == expenseEstimates.size - 1) (100 - sumPrev).coerceAtLeast(0) else pct,
                        targetAmount = entry.value
                    )
                }

                val totalSavEst = savingGoals.values.sum().coerceAtLeast(1.0)
                val savJars = savingGoals.entries.mapIndexed { idx, entry ->
                    val pct = ((entry.value / totalSavEst) * 100).toInt()
                    val sumPrev = savingGoals.entries.take(idx).sumOf { ((it.value / totalSavEst) * 100).toInt() }
                    JarItem(
                        name = entry.key,
                        groupType = "SAVING",
                        subPercent = if (idx == savingGoals.size - 1) (100 - sumPrev).coerceAtLeast(0) else pct,
                        targetAmount = entry.value,
                        deadlineMillis = System.currentTimeMillis() + 90L * 24 * 60 * 60 * 1000
                    )
                }

                repo.saveAllJars(fixedJars + expJars + savJars)

                val totalFixed = fixedEstimates.values.sum()
                for ((name, amt) in fixedEstimates) {
                    if (amt > 0) {
                        repo.addTransaction(
                            TransactionItem(
                                title = "Quỹ cố định: $name",
                                amount = amt,
                                type = "INCOME",
                                category = name,
                                isMainIncome = true
                            )
                        )
                    }
                }

                if (monthlyLivingIncome > 0) {
                    val expPool = monthlyLivingIncome * (expenseMasterPct / 100.0)
                    val savPool = monthlyLivingIncome * ((100 - expenseMasterPct) / 100.0)
                    val expSum = expJars.sumOf { it.subPercent }.coerceAtLeast(1)
                    val savSum = savJars.sumOf { it.subPercent }.coerceAtLeast(1)

                    for (j in expJars) {
                        val share = expPool * (j.subPercent.toDouble() / expSum)
                        if (share > 0) {
                            repo.addTransaction(
                                TransactionItem(
                                    title = "Ngân sách SH (${j.subPercent}%)",
                                    amount = share,
                                    type = "INCOME",
                                    category = j.name,
                                    isMainIncome = true
                                )
                            )
                        }
                    }
                    for (j in savJars) {
                        val share = savPool * (j.subPercent.toDouble() / savSum)
                        if (share > 0) {
                            repo.addTransaction(
                                TransactionItem(
                                    title = "Tích lũy tháng (${j.subPercent}%)",
                                    amount = share,
                                    type = "INCOME",
                                    category = j.name,
                                    isMainIncome = true
                                )
                            )
                        }
                    }
                }

                repo.updateConfig(
                    AllocationConfig(
                        isOnboarded = true,
                        expenseMasterPercent = expenseMasterPct,
                        monthlyFixedBase = totalFixed,
                        monthlyBudgetBase = monthlyLivingIncome,
                        dailyLimitAmount = dailyLimit,
                        activeMonthKey = AllocationConfig.currentMonthKey()
                    )
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun finishSetupSplash() {
        showSetupSplash = false
    }

    fun resetAllToOnboarding() {
        localOnboardedOverride = false
        viewModelScope.launch {
            try {
                repo.resetAllData()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private suspend fun streamReply(fullText: String, receipt: ScannedReceiptResult? = null) {
        val msgId = System.nanoTime()
        chatMessages = chatMessages + ChatMessage(id = msgId, text = "", isUser = false)
        val sb = StringBuilder()
        for (c in fullText) {
            sb.append(c)
            chatMessages = chatMessages.map { if (it.id == msgId) it.copy(text = sb.toString()) else it }
            delay(12L)
        }
        if (receipt != null) {
            lastScannedReceipt = receipt
            chatMessages = chatMessages.map { if (it.id == msgId) it.copy(scannedReceipt = receipt) else it }
        }
    }

    fun sendMessage(text: String) {
        val attached = pendingImageBitmap
        if ((text.isBlank() && attached == null) || isThinking) return
        pendingImageBitmap = null
        val displayMsg = text.trim()

        chatMessages = chatMessages + ChatMessage(text = displayMsg, isUser = true, imageBitmap = attached)

        viewModelScope.launch {
            isThinking = true
            val state = uiState.value
            if (attached != null) {
                try {
                    val res = LocalAiEngine.scanReceiptFromBitmap(attached, displayMsg, state.transactions, state.jars)
                    delay(400L)
                    isThinking = false
                    val fmt = NumberFormat.getNumberInstance(Locale("vi", "VN"))
                    val reply = if (res.amount > 0) {
                        "Hóa đơn '${res.title}' • ${fmt.format(res.amount)} đ (${res.category})\n${res.budgetAnalysis}"
                    } else {
                        "Chưa đọc rõ tổng tiền của '${res.title}', bạn kiểm tra lại giúp mình nhé:"
                    }
                    streamReply(reply, res)
                } catch (e: Exception) {
                    isThinking = false
                    chatMessages = chatMessages + ChatMessage(text = "Lỗi đọc ảnh: ${e.message}", isUser = false)
                }
            } else {
                val action = LocalAiEngine.processChatMessage(displayMsg, state.transactions, state.jars, lastScannedReceipt)
                delay(400L)
                isThinking = false
                streamReply(action.replyText, action.updatedReceipt)
                action.autoSavedTransaction?.let { tx -> repo.addTransaction(tx) }
            }
        }
    }

    private suspend fun distributeMainIncomeBatch(batchTitle: String, batchAmount: Double, expenseRatio: Int) {
        val state = uiState.value
        val expPool = batchAmount * (expenseRatio / 100.0)
        val savPool = batchAmount * ((100 - expenseRatio) / 100.0)

        val expJars = state.jars.filter { it.groupType == "EXPENSE" }
        val savJars = state.jars.filter { it.groupType == "SAVING" }

        val totalExpSub = expJars.sumOf { it.subPercent }.coerceAtLeast(1)
        val totalSavSub = savJars.sumOf { it.subPercent }.coerceAtLeast(1)

        for (j in expJars) {
            val share = expPool * (j.subPercent.toDouble() / totalExpSub)
            if (share > 0) {
                repo.addTransaction(
                    TransactionItem(
                        title = "$batchTitle (${j.subPercent}%)",
                        amount = share,
                        type = "INCOME",
                        category = j.name,
                        isMainIncome = true
                    )
                )
            }
        }
        for (j in savJars) {
            val share = savPool * (j.subPercent.toDouble() / totalSavSub)
            if (share > 0) {
                repo.addTransaction(
                    TransactionItem(
                        title = "$batchTitle (${j.subPercent}%)",
                        amount = share,
                        type = "INCOME",
                        category = j.name,
                        isMainIncome = true
                    )
                )
            }
        }
    }

    fun addTransaction(
        title: String,
        amount: Double,
        type: String,
        category: String,
        itemsDetail: String = "",
        isMainIncome: Boolean = false,
        customExpenseRatio: Int = 67,
        installmentsCount: Int = 1,
        intervalDays: Int = 10
    ) {
        if (title.isBlank() || amount <= 0) return
        viewModelScope.launch {
            if (type == "INCOME" && isMainIncome) {
                val safeInstallments = installmentsCount.coerceAtLeast(1)
                val firstBatchAmount = amount / safeInstallments
                val batchLabel = if (safeInstallments > 1) "$title (Đợt 1/$safeInstallments)" else title.trim()

                distributeMainIncomeBatch(batchLabel, firstBatchAmount, customExpenseRatio)

                if (safeInstallments > 1) {
                    val nextDate = System.currentTimeMillis() + intervalDays * 24L * 60 * 60 * 1000
                    repo.saveSchedule(
                        IncomeSchedule(
                            title = title.trim(),
                            totalAmount = amount,
                            perInstallmentAmount = firstBatchAmount,
                            totalInstallments = safeInstallments,
                            receivedInstallments = 1,
                            intervalDays = intervalDays,
                            expenseRatio = customExpenseRatio,
                            nextReceiveMillis = nextDate
                        )
                    )
                }
                return@launch
            }

            repo.addTransaction(
                TransactionItem(
                    title = title.trim(),
                    amount = amount,
                    type = type,
                    category = category,
                    itemsDetail = itemsDetail,
                    isMainIncome = false
                )
            )
        }
    }

    fun receiveNextInstallment(schedule: IncomeSchedule) {
        if (schedule.receivedInstallments >= schedule.totalInstallments) return
        viewModelScope.launch {
            val nextIndex = schedule.receivedInstallments + 1
            val batchLabel = "${schedule.title} (Đợt $nextIndex/${schedule.totalInstallments})"
            distributeMainIncomeBatch(batchLabel, schedule.perInstallmentAmount, schedule.expenseRatio)

            if (nextIndex >= schedule.totalInstallments) {
                repo.deleteSchedule(schedule.id)
            } else {
                val nextDate = System.currentTimeMillis() + schedule.intervalDays * 24L * 60 * 60 * 1000
                repo.saveSchedule(schedule.copy(receivedInstallments = nextIndex, nextReceiveMillis = nextDate))
            }
        }
    }

    fun sweepSurplusToReserveJar(surplusAmount: Double) {
        if (surplusAmount <= 0) return
        viewModelScope.launch {
            val jars = uiState.value.jars
            var reserveJar = jars.find { it.name.equals("Hũ Dư", ignoreCase = true) }
            if (reserveJar == null) {
                reserveJar = JarItem(name = "Hũ Dư", groupType = "SAVING", subPercent = 0, targetAmount = 5_000_000.0)
                repo.saveJar(reserveJar)
            }
            repo.addTransaction(
                TransactionItem(
                    title = "Chốt tiền dư ngày vào Hũ Dư",
                    amount = surplusAmount,
                    type = "INCOME",
                    category = reserveJar.name
                )
            )
        }
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch { repo.deleteTransaction(id) }
    }

    fun rebalanceJarPercent(targetJar: JarItem, newPercent: Int) {
        val clamped = newPercent.coerceIn(0, 100)
        val sameGroup = uiState.value.jars.filter { it.groupType == targetJar.groupType }
        if (sameGroup.size <= 1) {
            viewModelScope.launch { repo.saveJar(targetJar.copy(subPercent = 100)) }
            return
        }

        val remaining = 100 - clamped
        val others = sameGroup.filter { it.id != targetJar.id }
        val othersOldSum = others.sumOf { it.subPercent }

        val updatedList = mutableListOf<JarItem>()
        updatedList.add(targetJar.copy(subPercent = clamped))

        var distributed = 0
        others.forEachIndexed { index, jar ->
            val share = if (index == others.lastIndex) {
                (remaining - distributed).coerceAtLeast(0)
            } else if (othersOldSum > 0) {
                ((jar.subPercent.toDouble() / othersOldSum) * remaining).toInt()
            } else {
                remaining / others.size
            }
            distributed += share
            updatedList.add(jar.copy(subPercent = share))
        }

        viewModelScope.launch { repo.saveAllJars(updatedList) }
    }

    fun addOrEditJar(id: String, name: String, groupType: String, targetAmount: Double, deadlineMillis: Long = 0L) {
        if (name.isBlank()) return
        val sameGroup = uiState.value.jars.filter { it.groupType == groupType }
        val initialPercent = if (id.isBlank() && sameGroup.isEmpty()) 100 else if (id.isBlank()) 0 else (sameGroup.find { it.id == id }?.subPercent ?: 0)
        viewModelScope.launch {
            repo.saveJar(
                JarItem(
                    id = id,
                    name = name.trim(),
                    groupType = groupType,
                    subPercent = initialPercent,
                    targetAmount = targetAmount,
                    deadlineMillis = deadlineMillis
                )
            )
        }
    }

    fun deleteJar(jar: JarItem) {
        viewModelScope.launch {
            repo.deleteJar(jar.id)
            val remainingJars = uiState.value.jars.filter { it.groupType == jar.groupType && it.id != jar.id }
            if (remainingJars.isNotEmpty()) {
                rebalanceJarPercent(remainingJars.first(), remainingJars.first().subPercent)
            }
        }
    }
}