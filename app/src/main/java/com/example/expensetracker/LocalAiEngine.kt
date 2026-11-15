package com.example.expensetracker

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.text.Normalizer
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class BillLineItem(
    val name: String,
    val price: Double
)

data class ScannedReceiptResult(
    val title: String,
    val amount: Double,
    val category: String,
    val lineItems: List<BillLineItem>,
    val budgetAnalysis: String,
    val rawText: String
)

data class ChatActionResult(
    val replyText: String,
    val updatedReceipt: ScannedReceiptResult? = null,
    val autoSavedTransaction: TransactionItem? = null
)

object LocalAiEngine {

    private fun removeAccents(input: String): String {
        val temp = Normalizer.normalize(input, Normalizer.Form.NFD)
        return Regex("\\p{InCombiningDiacriticalMarks}+").replace(temp, "")
            .replace('đ', 'd').replace('Đ', 'D')
            .lowercase()
            .trim()
    }

    suspend fun scanReceiptFromBitmap(
        bitmap: Bitmap,
        userCaption: String,
        transactions: List<TransactionItem>,
        jars: List<JarItem>
    ): ScannedReceiptResult = suspendCancellableCoroutine { continuation ->
        val image = InputImage.fromBitmap(bitmap, 0)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                val allLines = visionText.textBlocks.flatMap { it.lines }
                    .filter { it.boundingBox != null }
                    .sortedBy { it.boundingBox!!.centerY() }

                val mergedRows = mutableListOf<String>()
                val used = BooleanArray(allLines.size)

                for (i in allLines.indices) {
                    if (used[i]) continue
                    val baseLine = allLines[i]
                    val baseBox = baseLine.boundingBox!!
                    val rowTolerance = (baseBox.height() * 0.65).toInt().coerceAtLeast(15)

                    val sameRowLines = mutableListOf(baseLine)
                    used[i] = true

                    for (j in i + 1 until allLines.size) {
                        if (used[j]) continue
                        val compareBox = allLines[j].boundingBox!!
                        if (kotlin.math.abs(compareBox.centerY() - baseBox.centerY()) <= rowTolerance) {
                            sameRowLines.add(allLines[j])
                            used[j] = true
                        }
                    }

                    val rowText = sameRowLines
                        .sortedBy { it.boundingBox!!.left }
                        .joinToString(" ") { it.text.trim() }

                    if (rowText.isNotBlank()) mergedRows.add(rowText)
                }

                val parsed = parseReceiptFromRows(mergedRows, visionText.text, userCaption, transactions, jars)
                if (continuation.isActive) continuation.resume(parsed)
            }
            .addOnFailureListener { e ->
                if (continuation.isActive) continuation.resumeWithException(e)
            }
    }

    private fun parseReceiptFromRows(
        rows: List<String>,
        rawText: String,
        userCaption: String,
        transactions: List<TransactionItem>,
        jars: List<JarItem>
    ): ScannedReceiptResult {
        val normCaption = removeAccents(userCaption)
        val normalizedFull = removeAccents("$rawText $userCaption")

        val ignoreStarts = listOf("hoa don", "phieu", "ban", "stt", "ngay", "gio", "sdt", "dt", "so ", "dc", "dia chi", "ten hang")
        val title = rows.firstOrNull { line ->
            val norm = removeAccents(line)
            line.length in 3..40 &&
                    !line.all { it.isDigit() || it == '.' || it == ',' || it == ':' || it == '/' || it == '-' || it == ' ' } &&
                    ignoreStarts.none { norm == it || norm.startsWith("$it ") || norm.startsWith("$it:") }
        } ?: "Hóa đơn"

        val moneyRegex = Regex("""(\d{1,3}([.,\s]\d{3})+|\d{4,9})""")
        val excludeKeywords = listOf("khach dua", "dua", "thoi lai", "tien thua", "tra lai", "sdt", "dt", "mst")
        val totalKeywords = listOf("t.cong", "t cong", "tong", "total", "thanh tien", "tien mat", "thanh toan", "cong tien")

        var totalKeywordAmount = 0.0
        var maxValidAmount = 0.0
        val lineItems = mutableListOf<BillLineItem>()

        for (row in rows) {
            val normRow = removeAccents(row)
            if (excludeKeywords.any { normRow.contains(it) }) continue

            val digitsOnly = normRow.replace("o", "0").replace(Regex("[^0-9]"), "")
            if (digitsOnly.startsWith("0") && digitsOnly.length in 9..11) continue

            val matches = moneyRegex.findAll(row).toList()
            if (matches.isNotEmpty()) {
                val lastMatch = matches.last()
                val valNum = lastMatch.groupValues[1].replace(Regex("""[.,\s]"""), "").toDoubleOrNull() ?: 0.0

                if (valNum in 1000.0..500_000_000.0) {
                    if (valNum > maxValidAmount) maxValidAmount = valNum
                    val isTotalLine = totalKeywords.any { normRow.contains(it) }
                    if (isTotalLine) {
                        if (valNum > totalKeywordAmount) totalKeywordAmount = valNum
                    } else {
                        val itemName = row.substring(0, lastMatch.range.first)
                            .replace(Regex("""^\d+\s*"""), "")
                            .trim()
                        if (itemName.length >= 2 && !ignoreStarts.any { removeAccents(itemName).startsWith(it) }) {
                            lineItems.add(BillLineItem(itemName, valNum))
                        }
                    }
                }
            }
        }

        val captionMoney = if (normCaption.isNotBlank()) extractMoneyWithStrictUnit(normCaption) else null
        val detectedAmount = captionMoney ?: if (totalKeywordAmount > 0) totalKeywordAmount else maxValidAmount
        val category = matchCategoryWithJars(normalizedFull, jars)
        val analysis = buildBudgetComparisonText(category, detectedAmount, transactions, jars)

        return ScannedReceiptResult(
            title = if (userCaption.isNotBlank() && captionMoney == null && userCaption.length <= 30) userCaption.trim() else title,
            amount = detectedAmount,
            category = category,
            lineItems = lineItems.take(8),
            budgetAnalysis = analysis,
            rawText = rawText
        )
    }

    private fun matchCategoryWithJars(normText: String, jars: List<JarItem>): String {
        for (j in jars) {
            val normCat = removeAccents(j.name)
            if (normCat.length >= 2 && normText.contains(normCat)) return j.name
        }
        return when {
            listOf("coffee", "cafe", "ca phe", "com", "pho", "bun", "quan", "nhau", "an", "uong", "ca loc", "thit")
                .any { normText.contains(it) } -> jars.firstOrNull { removeAccents(it.name).contains("an") }?.name ?: "Ăn uống"
            listOf("tro", "dien", "nuoc", "internet", "wifi", "nha")
                .any { normText.contains(it) } -> jars.firstOrNull { removeAccents(it.name).contains("tro") }?.name ?: "Tiền trọ"
            listOf("sieu thi", "shopee", "lazada", "ao", "quan", "shop", "mua")
                .any { normText.contains(it) } -> jars.firstOrNull { removeAccents(it.name).contains("mua") }?.name ?: "Mua sắm"
            else -> jars.firstOrNull { it.groupType == "EXPENSE" }?.name ?: "Ăn uống"
        }
    }

    private fun buildBudgetComparisonText(
        category: String,
        newAmount: Double,
        transactions: List<TransactionItem>,
        jars: List<JarItem>
    ): String {
        val formatter = NumberFormat.getNumberInstance(Locale("vi", "VN"))
        val allocatedInCat = transactions.filter { it.type == "INCOME" && it.category == category }.sumOf { it.amount }
        val spentInCat = transactions.filter { it.type == "EXPENSE" && it.category == category }.sumOf { it.amount } + newAmount
        val targetJar = jars.find { it.name.equals(category, ignoreCase = true) }
        val limit = if (allocatedInCat > 0) allocatedInCat else (targetJar?.targetAmount ?: 0.0)

        return if (limit > 0) {
            val diff = limit - spentInCat
            if (diff >= 0) {
                "Hũ '$category' còn thừa ${formatter.format(diff)} đ."
            } else {
                "Hũ '$category' đang thâm ${formatter.format(-diff)} đ!"
            }
        } else {
            "Đã chi ${formatter.format(spentInCat)} đ cho hũ '$category'."
        }
    }

    fun generateFinancialAdvice(
        transactions: List<TransactionItem>,
        jars: List<JarItem>
    ): List<String> {
        val insights = mutableListOf<String>()
        val formatter = NumberFormat.getNumberInstance(Locale("vi", "VN"))
        val expenses = transactions.filter { it.type == "EXPENSE" }
        val incomes = transactions.filter { it.type == "INCOME" }
        val totalExpense = expenses.sumOf { it.amount }
        val totalIncome = incomes.sumOf { it.amount }

        if (transactions.isEmpty()) {
            return listOf("Chưa có dữ liệu giao dịch. Hãy thêm thu/chi để bắt đầu theo dõi.")
        }

        if (totalIncome > 0) {
            val remain = totalIncome - totalExpense
            if (remain < 0) {
                insights.add("⚠️ Đang thâm hụt ${formatter.format(-remain)} đ (Chi ${formatter.format(totalExpense)} đ > Thu ${formatter.format(totalIncome)} đ).")
            } else {
                insights.add("✅ Tổng thu ${formatter.format(totalIncome)} đ • Còn dư ${formatter.format(remain)} đ.")
            }
        }

        for (jar in jars) {
            val allocated = incomes.filter { it.category == jar.name }.sumOf { it.amount }
            val spent = expenses.filter { it.category == jar.name }.sumOf { it.amount }
            if (jar.groupType == "SAVING") {
                insights.add("🏦 Hũ tiết kiệm '${jar.name}': Đã tích lũy ${formatter.format(allocated)} đ / Mục tiêu ${formatter.format(jar.targetAmount)} đ.")
            } else {
                val limit = if (allocated > 0) allocated else jar.targetAmount
                if (limit > 0) {
                    val diff = limit - spent
                    if (diff < 0) insights.add("🚨 Hũ '${jar.name}' bị thâm ${formatter.format(-diff)} đ.")
                    else insights.add("📌 Hũ '${jar.name}' còn thừa ${formatter.format(diff)} đ.")
                }
            }
        }

        return insights
    }

    fun analyzeAfterSave(
        newTx: TransactionItem,
        allTransactions: List<TransactionItem>,
        jars: List<JarItem>
    ): String? {
        if (newTx.type != "EXPENSE") return null
        val formatter = NumberFormat.getNumberInstance(Locale("vi", "VN"))

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }
        val todaySpent = allTransactions
            .filter { it.type == "EXPENSE" && it.date >= cal.timeInMillis }
            .sumOf { it.amount } + newTx.amount

        return if (todaySpent >= 300_000) {
            "💡 Hôm nay bạn đã chi ${formatter.format(todaySpent)} đ rồi, để ý hãm lại chút nha."
        } else null
    }

    fun processChatMessage(
        userMessage: String,
        transactions: List<TransactionItem>,
        jars: List<JarItem>,
        lastReceipt: ScannedReceiptResult?
    ): ChatActionResult {
        val norm = removeAccents(userMessage)
        val formatter = NumberFormat.getNumberInstance(Locale("vi", "VN"))

        val jokePhrases = listOf("love u", "love you", "yeu em", "yeu anh", "10 diem", "99%", "100%", "haha", "hihi", "lol", "hell nah")
        if (jokePhrases.any { norm.contains(it) }) {
            val reply = when {
                norm.contains("3000") -> "I love you 3000 luôn ❤️! Yên tâm số này không trừ tiền đâu."
                norm.contains("hell nah") -> "Sao nghe căng vậy bạn ơi 😄, ví tiền vẫn ổn chứ?"
                else -> "Nghe giải trí phết 😄!"
            }
            return ChatActionResult(replyText = reply)
        }

        if (lastReceipt != null && listOf("khong dung", "sai", "nham", "sua lai", "sua thanh").any { norm.contains(it) }) {
            val correctedMoney = extractMoneyWithStrictUnit(norm)
            if (correctedMoney != null && correctedMoney > 0) {
                val fixed = lastReceipt.copy(
                    amount = correctedMoney,
                    budgetAnalysis = buildBudgetComparisonText(lastReceipt.category, correctedMoney, transactions, jars)
                )
                return ChatActionResult(
                    replyText = "Đã sửa thành ${formatter.format(correctedMoney)} đ.\n${fixed.budgetAnalysis}",
                    updatedReceipt = fixed
                )
            }
        }

        val mathResult = evaluateNaturalMath(norm)
        if (mathResult != null) return ChatActionResult(replyText = mathResult)

        val quickTx = parseQuickTransaction(userMessage, norm, jars)
        if (quickTx != null) {
            val sign = if (quickTx.type == "EXPENSE") "-" else "+"
            val status = buildBudgetComparisonText(quickTx.category, quickTx.amount, transactions, jars)
            return ChatActionResult(
                replyText = "Đã ghi vào '${quickTx.category}': ${quickTx.title} ($sign${formatter.format(quickTx.amount)} đ).\n$status",
                autoSavedTransaction = quickTx
            )
        }

        val totalExpense = transactions.filter { it.type == "EXPENSE" }.sumOf { it.amount }
        val totalIncome = transactions.filter { it.type == "INCOME" }.sumOf { it.amount }
        val balance = totalIncome - totalExpense

        val reply = when {
            listOf("hello", "hi", "chao", "alo", "hey").any { norm == it || norm.startsWith("$it ") } ->
                "Chào bạn! Hôm nay có khoản gì mới không?"
            listOf("so du", "con bao nhieu", "con tien", "tong thu", "tong chi").any { norm.contains(it) } ->
                "Thu: ${formatter.format(totalIncome)} đ\nChi: ${formatter.format(totalExpense)} đ\nCòn dư: ${formatter.format(balance)} đ."
            listOf("phan tich", "bao cao", "tinh hinh").any { norm.contains(it) } ->
                generateFinancialAdvice(transactions, jars).joinToString("\n")
            else ->
                listOf("Nghe cuốn phết nhỉ!", "Hợp lý đó bạn ơi!", "Ghi nhận luôn 😄!").random()
        }

        return ChatActionResult(replyText = reply)
    }

    private fun evaluateNaturalMath(norm: String): String? {
        val cleaned = norm
            .replace("nhan voi", "*").replace("nhan", "*")
            .replace("chia cho", "/").replace("chia", "/")
            .replace("cong voi", "+").replace("cong", "+")
            .replace("tru di", "-").replace("tru", "-")
            .replace("x", "*").replace(":", "/")
            .replace("=", "").replace("?", "").trim()

        val regex = Regex("""^(\d+(?:\.\d+)?)\s*(k|nghin|ngan|tr|trieu)?\s*([+\-*/])\s*(\d+(?:\.\d+)?)\s*(k|nghin|ngan|tr|trieu)?$""")
        val match = regex.find(cleaned) ?: return null

        fun scale(num: Double, unit: String): Double = when (unit) {
            "k", "nghin", "ngan" -> num * 1_000
            "tr", "trieu" -> num * 1_000_000
            else -> num
        }

        val a = scale(match.groupValues[1].toDoubleOrNull() ?: return null, match.groupValues[2])
        val op = match.groupValues[3]
        val b = scale(match.groupValues[4].toDoubleOrNull() ?: return null, match.groupValues[5])

        val res = when (op) {
            "+" -> a + b
            "-" -> a - b
            "*" -> a * b
            "/" -> if (b != 0.0) a / b else return "Không chia cho 0 được bạn ơi!"
            else -> return null
        }

        val formatter = NumberFormat.getNumberInstance(Locale("vi", "VN"))
        val formattedRes = if (res % 1.0 == 0.0) formatter.format(res.toLong()) else String.format("%.2f", res)
        return "Bằng $formattedRes nha."
    }

    private fun extractMoneyWithStrictUnit(norm: String): Double? {
        val unitRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(k|nghin|ngan|tr|trieu|d|vnd)\b""")
        val unitMatch = unitRegex.find(norm)
        if (unitMatch != null) {
            val rawNum = unitMatch.groupValues[1].replace(",", ".").toDoubleOrNull() ?: return null
            return when (unitMatch.groupValues[2]) {
                "k", "nghin", "ngan" -> rawNum * 1_000
                "tr", "trieu" -> rawNum * 1_000_000
                else -> rawNum
            }
        }
        val plainRegex = Regex("""\b(\d{4,9})\b""")
        return plainRegex.find(norm)?.groupValues?.get(1)?.toDoubleOrNull()
    }

    private fun parseQuickTransaction(original: String, norm: String, jars: List<JarItem>): TransactionItem? {
        val expenseTriggers = listOf("an ", "uong ", "mua ", "do xang", "di ", "tra ", "chi ", "nap ", "dong tien", "tro ")
        val incomeTriggers = listOf("nhan luong", "luong ", "thu ", "duoc cho", "thuong ", "bo vao", "tiet kiem")

        val matchedJar = jars.firstOrNull { norm.contains(removeAccents(it.name)) }
        val isIncome = incomeTriggers.any { norm.contains(it) } || (matchedJar?.groupType == "SAVING")
        val isExpense = !isIncome && (expenseTriggers.any { norm.contains(it) } || matchedJar != null)

        if (!isIncome && !isExpense) return null
        val amount = extractMoneyWithStrictUnit(norm) ?: return null
        if (amount < 1000) return null

        val title = original.replace(Regex("""\d+(?:[.,]\d+)?\s*(k|nghìn|ngàn|tr|triệu|đ|vnd)?""", RegexOption.IGNORE_CASE), "")
            .trim()
            .replaceFirstChar { it.uppercase() }
            .ifBlank { if (isIncome) "Khoản thu" else "Chi tiêu" }

        val category = matchedJar?.name ?: if (isIncome) {
            jars.firstOrNull { it.groupType == "SAVING" }?.name ?: "Tiết kiệm"
        } else {
            matchCategoryWithJars(norm, jars)
        }

        return TransactionItem(
            title = title,
            amount = amount,
            type = if (isIncome) "INCOME" else "EXPENSE",
            category = category
        )
    }
}