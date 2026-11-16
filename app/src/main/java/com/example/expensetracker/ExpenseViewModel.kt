package com.example.expensetracker

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

data class AssistantAlert(
    val title: String,
    val message: String,
    val isWarning: Boolean
)

data class ExpenseUiState(
    val transactions: List<TransactionItem> = emptyList(),
    val jars: List<JarItem> = emptyList(),
    val schedules: List<IncomeSchedule> = emptyList(),
    val config: AllocationConfig = AllocationConfig(),
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val balance: Double = 0.0,
    val fixedPaidAmount: Double = 0.0,
    val unspentSurplus: Double = 0.0,
    val activeAlert: AssistantAlert? = null,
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

    init {
        viewModelScope.launch {
            try {
                val currentJars = repo.getJarsFlow().first()
                if (currentJars.none { it.name.equals("Hũ Dư", ignoreCase = true) }) {
                    repo.saveJar(JarItem(name = "Hũ Dư", groupType = "SURPLUS", subPercent = 0, targetAmount = 0.0))
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    val uiState: StateFlow<ExpenseUiState> = combine(
        repo.getTransactionsFlow(),
        repo.getJarsFlow(),
        repo.getSchedulesFlow(),
        repo.getConfigFlow()
    ) { transactions, jars, schedules, config ->
        val totalIncome = transactions.filter { it.type == "INCOME" }.sumOf { it.amount }
        val totalExpense = transactions.filter { it.type == "EXPENSE" }.sumOf { it.amount }
        val insights = LocalAiEngine.generateFinancialAdvice(transactions, jars)

        val cal = Calendar.getInstance()
        val curMonth = cal.get(Calendar.MONTH)
        val curYear = cal.get(Calendar.YEAR)
        val remainingDays = (cal.getActualMaximum(Calendar.DAY_OF_MONTH) - cal.get(Calendar.DAY_OF_MONTH)).coerceAtLeast(1)

        val monthTxs = transactions.filter { tx ->
            val c = Calendar.getInstance().apply { timeInMillis = tx.date }
            c.get(Calendar.MONTH) == curMonth && c.get(Calendar.YEAR) == curYear
        }

        val fixedJars = jars.filter { it.groupType == "FIXED" || it.name.contains("trọ", ignoreCase = true) }
            .distinctBy { it.name.trim().lowercase() }
        val fixedTotal = fixedJars.sumOf { it.targetAmount }

        val expenseJars = jars.filter { it.groupType == "EXPENSE" && !it.name.contains("trọ", ignoreCase = true) }
            .distinctBy { it.name.trim().lowercase() }
        val totalTarget = expenseJars.sumOf { it.targetAmount } + config.rolloverSurplusAmount
        val monthExpSpent = monthTxs.filter { it.type == "EXPENSE" && expenseJars.any { j -> j.name.equals(it.category, true) } }.sumOf { it.amount }
        val surplusFromJars = (totalTarget - monthExpSpent).coerceAtLeast(0.0)

        val surplusJarIn = transactions.filter { it.type == "INCOME" && it.category.equals("Hũ Dư", true) }.sumOf { it.amount }
        val surplusJarOut = transactions.filter { it.type == "EXPENSE" && it.category.equals("Hũ Dư", true) }.sumOf { it.amount }
        val totalAvailableSurplus = (surplusFromJars + surplusJarIn - surplusJarOut).coerceAtLeast(0.0)

        val fmt = NumberFormat.getNumberInstance(Locale("vi", "VN"))
        val alert: AssistantAlert? = when {
            totalTarget > 0 && monthExpSpent > totalTarget -> AssistantAlert(
                title = "Cảnh báo vượt ngân sách!",
                message = "Bạn đã chi vượt mục tiêu tháng ${fmt.format((monthExpSpent - totalTarget).toLong())} đ. Hạn chế mua sắm phát sinh nhé!",
                isWarning = true
            )
            totalTarget > 0 && (surplusFromJars / totalTarget) < 0.20 && remainingDays >= 3 -> AssistantAlert(
                title = "Sắp cạn quỹ tiêu dùng!",
                message = "Còn $remainingDays ngày mới hết tháng mà quỹ chỉ còn ${fmt.format(surplusFromJars.toLong())} đ (~${fmt.format((surplusFromJars / remainingDays).toLong())} đ/ngày). Tiêu tiết kiệm kẻo lố nha!",
                isWarning = true
            )
            remainingDays <= 5 && surplusFromJars >= 200_000 -> AssistantAlert(
                title = "Chúc mừng! Tháng này bạn giữ tiền rất tốt 🎉",
                message = "Sắp hết tháng rồi mà các hũ vẫn còn dư ${fmt.format(surplusFromJars.toLong())} đ. Bạn có thể chuyển vào Hũ Tiết Kiệm hoặc cộng dồn sang tháng sau!",
                isWarning = false
            )
            surplusFromJars > 0 -> AssistantAlert(
                title = "Trợ lý theo dõi ngân sách",
                message = "Sau khi trừ tiền trọ, quỹ sinh hoạt còn dư ${fmt.format(surplusFromJars.toLong())} đ cho $remainingDays ngày còn lại (~${fmt.format((surplusFromJars / remainingDays).toLong())} đ/ngày).",
                isWarning = false
            )
            else -> null
        }

        ExpenseUiState(
            transactions = transactions,
            jars = jars,
            schedules = schedules,
            config = config,
            totalIncome = totalIncome,
            totalExpense = totalExpense + fixedTotal,
            balance = (totalIncome - totalExpense - fixedTotal),
            fixedPaidAmount = fixedTotal,
            unspentSurplus = totalAvailableSurplus,
            activeAlert = alert,
            insights = insights
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ExpenseUiState()
    )

    var isThinking by mutableStateOf(false)
        private set

    var pendingImageBitmap by mutableStateOf<Bitmap?>(null)
        private set

    private var lastScannedReceipt: ScannedReceiptResult? = null
    private var unknownStreakCount by mutableIntStateOf(0)

    var chatMessages by mutableStateOf(
        listOf(ChatMessage(text = "Hôm nay bạn tiêu gì rồi, kể mình nghe với?", isUser = false))
    )
        private set

    fun attachPendingImage(bitmap: Bitmap) { pendingImageBitmap = bitmap }
    fun clearPendingImage() { pendingImageBitmap = null }

    fun updateUserProfile(
        userName: String,
        tierBadge: String,
        motto: String,
        avatarEmoji: String,
        avatarBase64: String,
        tetThemeActive: Boolean
    ) {
        val currentCfg = uiState.value.config
        viewModelScope.launch {
            repo.updateConfig(
                currentCfg.copy(
                    userName = userName.trim().ifEmpty { "Neko" },
                    userTierBadge = tierBadge.trim().ifEmpty { "NGƯỜI CỪ KHÔI" },
                    userMotto = motto.trim().ifEmpty { "I luv Messi" },
                    avatarEmoji = avatarEmoji,
                    avatarBase64 = avatarBase64,
                    tetThemeActive = tetThemeActive
                )
            )
        }
    }

    fun toggleTetTheme(tetActive: Boolean) {
        val currentCfg = uiState.value.config
        viewModelScope.launch { repo.updateConfig(currentCfg.copy(tetThemeActive = tetActive)) }
    }

    fun changeAccountPassword(newPassword: String) {
        if (newPassword.length < 4) return
        val currentCfg = uiState.value.config
        viewModelScope.launch { repo.updateConfig(currentCfg.copy(accountPassword = newPassword)) }
    }

    fun setLoggedInState(loggedIn: Boolean, email: String = uiState.value.config.accountEmail) {
        val currentCfg = uiState.value.config
        viewModelScope.launch { repo.updateConfig(currentCfg.copy(loggedIn = loggedIn, accountEmail = email)) }
    }

    fun transferSurplusToSavingJar(amount: Double, targetSavingJarName: String) {
        if (amount <= 0 || targetSavingJarName.isBlank()) return
        viewModelScope.launch {
            repo.addTransaction(TransactionItem(title = "Rút Hũ Dư → $targetSavingJarName", amount = amount, type = "EXPENSE", category = "Hũ Dư"))
            repo.addTransaction(TransactionItem(title = "Nhận từ Hũ Dư cuối tháng", amount = amount, type = "INCOME", category = targetSavingJarName))
        }
    }

    fun rolloverSurplusToNextMonth(amount: Double) {
        if (amount <= 0) return
        val currentCfg = uiState.value.config
        viewModelScope.launch {
            repo.updateConfig(currentCfg.copy(rolloverSurplusAmount = currentCfg.rolloverSurplusAmount + amount))
            repo.addTransaction(TransactionItem(title = "Cộng dồn tiền dư sang tháng sau", amount = amount, type = "INCOME", category = "Hũ Dư"))
        }
    }

    fun pushAlertToAssistantChat(alert: AssistantAlert) {
        val prefix = if (alert.isWarning) "⚠️ " else "🎉 "
        val fullMsg = "$prefix${alert.title}\n${alert.message}"
        if (chatMessages.lastOrNull()?.text != fullMsg) {
            chatMessages = chatMessages + ChatMessage(text = fullMsg, isUser = false)
        }
    }

    private fun extractSmartVietnameseAmount(rawText: String): Double {
        val lower = rawText.lowercase().replace(",", ".").trim()

        val trRegex = Regex("""(\d+(?:\.\d+)?)\s*(?:tr|triệu|m)\s*(\d+)?""")
        trRegex.find(lower)?.let { m ->
            val main = m.groupValues[1].toDoubleOrNull() ?: 0.0
            val subStr = m.groupValues[2]
            val sub = if (subStr.isNotEmpty()) {
                when (subStr.length) {
                    1 -> subStr.toDouble() * 100_000.0
                    2 -> subStr.toDouble() * 10_000.0
                    else -> subStr.toDouble() * 1_000.0
                }
            } else 0.0
            return main * 1_000_000.0 + sub
        }

        val kRegex = Regex("""(\d+(?:\.\d+)?)\s*(?:k|nghìn|ngàn|nghin)""")
        kRegex.find(lower)?.let { m ->
            return (m.groupValues[1].toDoubleOrNull() ?: 0.0) * 1_000.0
        }

        val chucRegex = Regex("""(\d+)\s*(?:chục|lít|xị)""")
        chucRegex.find(lower)?.let { m ->
            val num = m.groupValues[1].toDoubleOrNull() ?: 0.0
            return if (lower.contains("lít") || lower.contains("xị")) num * 100_000.0 else num * 10_000.0
        }

        val plainNum = Regex("""\d[\d.]{2,}""").find(lower)?.value?.replace(".", "")?.toDoubleOrNull()
        if (plainNum != null && plainNum >= 1000.0) return plainNum

        val wordMap = mapOf(
            "một" to 1, "mốt" to 1, "hai" to 2, "ba" to 3, "bốn" to 4, "tư" to 4,
            "năm" to 5, "lăm" to 5, "sáu" to 6, "bảy" to 7, "tám" to 8, "chín" to 9, "mười" to 10
        )
        var parsedWordVal = 0.0
        val tokens = lower.split(Regex("""\s+"""))
        var currentNum = 0
        for (tok in tokens) {
            when {
                wordMap.containsKey(tok) -> {
                    val v = wordMap[tok]!!
                    currentNum = if (currentNum == 10) 10 + v else if (currentNum > 0) currentNum + v else v
                }
                tok == "mươi" -> if (currentNum > 0) currentNum *= 10
                tok == "trăm" -> {
                    parsedWordVal += (if (currentNum > 0) currentNum else 1) * 100
                    currentNum = 0
                }
                tok == "rưỡi" -> {
                    if (parsedWordVal >= 1_000_000) parsedWordVal += 500_000
                    else if (parsedWordVal >= 1_000) parsedWordVal += 500
                    else parsedWordVal += 0.5
                }
                tok in listOf("triệu", "tr") -> {
                    val base = (parsedWordVal + currentNum).let { if (it > 0) it else 1.0 }
                    parsedWordVal = base * 1_000_000.0
                    currentNum = 0
                }
                tok in listOf("nghìn", "ngàn", "k") -> {
                    val base = (parsedWordVal + currentNum).let { if (it > 0) it else 1.0 }
                    parsedWordVal = base * 1_000.0
                    currentNum = 0
                }
                tok == "chục" -> {
                    val base = (parsedWordVal + currentNum).let { if (it > 0) it else 1.0 }
                    parsedWordVal = base * 10_000.0
                    currentNum = 0
                }
                tok in listOf("lít", "xị") -> {
                    val base = (parsedWordVal + currentNum).let { if (it > 0) it else 1.0 }
                    parsedWordVal = base * 100_000.0
                    currentNum = 0
                }
            }
        }
        return parsedWordVal + currentNum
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
            val fmt = NumberFormat.getNumberInstance(Locale("vi", "VN"))

            if (attached != null) {
                unknownStreakCount = 0
                try {
                    val res = LocalAiEngine.scanReceiptFromBitmap(attached, displayMsg, state.transactions, state.jars)
                    delay(400L)
                    isThinking = false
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
                return@launch
            }

            val lower = displayMsg.lowercase()

            // 1. Ưu tiên xử lý các phép tính cộng trừ nhân chia qua LocalAiEngine
            val isMathQuery = lower.contains("+") || lower.contains("-") || lower.contains("*") ||
                    lower.contains("/") || lower.contains("=") || lower.contains("cộng") ||
                    lower.contains("trừ") || lower.contains("nhân") || lower.contains("chia") ||
                    lower.contains("tính ") || lower.contains("bao nhiêu")

            if (isMathQuery && !lower.contains("còn bao nhiêu")) {
                unknownStreakCount = 0
                val action = LocalAiEngine.processChatMessage(displayMsg, state.transactions, state.jars, lastScannedReceipt)
                delay(320L)
                isThinking = false
                streamReply(action.replyText, action.updatedReceipt)
                action.autoSavedTransaction?.let { tx -> repo.addTransaction(tx) }
                return@launch
            }

            // 2. Hỏi tình hình ví / hũ / cảnh báo
            if (lower.contains("còn bao nhiêu") || lower.contains("dư") || lower.contains("tình hình") || lower.contains("lố") || lower.contains("cảnh báo")) {
                unknownStreakCount = 0
                delay(350L)
                isThinking = false
                val alert = state.activeAlert
                val statusReply = if (alert != null) {
                    "${alert.title}\n${alert.message}\n• Số dư sinh hoạt: ${fmt.format(state.balance)} đ\n• Hũ Dư hiện có: ${fmt.format(state.unspentSurplus.toLong())} đ"
                } else {
                    "Số dư sinh hoạt của bạn đang còn ${fmt.format(state.balance)} đ nha."
                }
                streamReply(statusReply)
                return@launch
            }

            // 3. Xử lý câu ghi thu chi tự nhiên bằng cả số hoặc chữ tiếng Việt
            val detectedAmount = extractSmartVietnameseAmount(displayMsg)
            if (detectedAmount > 0) {
                unknownStreakCount = 0
                val isIncome = lower.contains("nhận") || lower.contains("thu ") || lower.contains("lương") || lower.contains("thưởng") || lower.contains("mẹ gửi")
                val matchedJar = state.jars.firstOrNull { j ->
                    j.groupType != "SURPLUS" && lower.contains(j.name.lowercase())
                }?.name ?: when {
                    lower.contains("ăn") || lower.contains("uống") || lower.contains("trà") || lower.contains("cà phê") || lower.contains("cơm") -> "Ăn uống"
                    lower.contains("mua") || lower.contains("sắm") || lower.contains("áo") || lower.contains("đồ") -> "Mua sắm"
                    lower.contains("pc") || lower.contains("lap") -> "Mua PC"
                    else -> state.jars.firstOrNull { it.groupType == "EXPENSE" }?.name ?: "Ăn uống"
                }

                val txType = if (isIncome) "INCOME" else "EXPENSE"
                repo.addTransaction(
                    TransactionItem(
                        title = displayMsg.replaceFirstChar { it.uppercase() },
                        amount = detectedAmount,
                        type = txType,
                        category = matchedJar
                    )
                )

                delay(320L)
                isThinking = false
                val sign = if (isIncome) "+" else "-"
                streamReply("Đã ghi sổ: $displayMsg ($sign${fmt.format(detectedAmount.toLong())} đ) vào hũ #$matchedJar nhé!")
                return@launch
            }

            // 4. Random câu trả lời khi không hiểu ý & nhắc khéo sau 3 lần
            unknownStreakCount++
            delay(300L)
            isThinking = false

            val reply = if (unknownStreakCount >= 3) {
                unknownStreakCount = 0
                "Chat gì thế tui hong hiểu đâu nha >< Bạn muốn ghi tiền ăn hay mua đồ thì nhắn kèm số tiền (VD: 'trà sữa ba lăm nghìn' hoặc 'ăn trưa 35k') giúp tui với!"
            } else {
                val randomConfusedReplies = listOf(
                    "Hả? Nói rõ hơn xíu đi bạn ơi, đang định ghi khoản chi nào thế?",
                    "Ủa là sao ta, nay có tiêu món gì cần mình ghi sổ không?",
                    "Nghe hơi lạ nha... Bạn thử nhắn kiểu 'ăn trưa 35k' hoặc 'mua sách năm chục' xem nào!",
                    "Chưa bắt được sóng câu này rồi, nhập tên món kèm số tiền giúp mình nhé?",
                    "Ơ kìa, nói gì mà bí ẩn thế? Kể khoản thu chi đi mình ghi cho!"
                )
                randomConfusedReplies.random()
            }
            streamReply(reply)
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
            if (share > 0) repo.addTransaction(TransactionItem(title = "$batchTitle (${j.subPercent}%)", amount = share, type = "INCOME", category = j.name, isMainIncome = true))
        }
        for (j in savJars) {
            val share = savPool * (j.subPercent.toDouble() / totalSavSub)
            if (share > 0) repo.addTransaction(TransactionItem(title = "$batchTitle (${j.subPercent}%)", amount = share, type = "INCOME", category = j.name, isMainIncome = true))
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
            repo.saveJar(JarItem(id = id, name = name.trim(), groupType = groupType, subPercent = initialPercent, targetAmount = targetAmount, deadlineMillis = deadlineMillis))
        }
    }

    fun deleteJar(jar: JarItem) {
        if (jar.name.equals("Hũ Dư", ignoreCase = true)) return
        viewModelScope.launch {
            repo.deleteJar(jar.id)
            val remainingJars = uiState.value.jars.filter { it.groupType == jar.groupType && it.id != jar.id }
            if (remainingJars.isNotEmpty()) {
                rebalanceJarPercent(remainingJars.first(), remainingJars.first().subPercent)
            }
        }
    }
}