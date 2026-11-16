package com.example.expensetracker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CalendarReportScreen(uiState: ExpenseUiState) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale("vi", "VN")) }
    val cal = remember { Calendar.getInstance() }
    var displayMonth by remember { mutableIntStateOf(cal.get(Calendar.MONTH) + 1) }
    var displayYear by remember { mutableIntStateOf(cal.get(Calendar.YEAR)) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Chi tiêu, 1 = Tích lũy, 2 = So sánh tháng

    val isTet = uiState.config.tetThemeActive
    val primaryColor = if (isTet) TetRedPrimary else MbPrimaryBlue
    val cardSurfaceColor = if (isTet) TetCardTint.copy(alpha = 0.96f) else CardWhite.copy(alpha = 0.96f)
    val cardBorderColor = if (isTet) Color(0xFFFFCDD2) else BorderSoft

    val monthTxs = uiState.transactions.filter { tx ->
        val c = Calendar.getInstance().apply { timeInMillis = tx.date }
        (c.get(Calendar.MONTH) + 1) == displayMonth && c.get(Calendar.YEAR) == displayYear
    }

    // Lấy đủ tất cả các hũ chi tiêu (kể cả hũ chi 0đ vẫn hiện cột đầy đủ)
    val expenseMap = linkedMapOf<String, Double>()
    uiState.jars.filter { it.groupType == "FIXED" || it.name.contains("trọ", true) }
        .distinctBy { it.name.trim().lowercase() }
        .forEach { fix -> expenseMap[fix.name] = fix.targetAmount }

    uiState.jars.filter { it.groupType == "EXPENSE" && !it.name.contains("trọ", true) }
        .distinctBy { it.name.trim().lowercase() }
        .forEach { j -> expenseMap[j.name] = 0.0 }

    monthTxs.filter { it.type == "EXPENSE" }.forEach { tx ->
        if (!tx.category.equals("Hũ Dư", true)) {
            expenseMap[tx.category] = (expenseMap[tx.category] ?: 0.0) + tx.amount
        }
    }
    val sortedExpenses = expenseMap.toList().sortedByDescending { it.second }
    val totalExpense = sortedExpenses.sumOf { it.second }

    // Dữ liệu Tích lũy
    val savingJars = uiState.jars.filter { it.groupType == "SAVING" }.distinctBy { it.name.trim().lowercase() }
    val savingRanking = savingJars.map { jar ->
        val saved = uiState.transactions.filter { it.type == "INCOME" && it.category.equals(jar.name, true) }.sumOf { it.amount }
        Triple(jar, saved, jar.targetAmount)
    }.sortedByDescending { it.second }
    val totalSavedAll = savingRanking.sumOf { it.second }

    Column(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
        // Banner tiêu đề đồng bộ với Quản lý Hũ & Mục tiêu
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(primaryColor)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Thống kê & Phân tích",
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { if (displayMonth > 1) displayMonth-- else { displayMonth = 12; displayYear-- } },
                        modifier = Modifier.size(28.dp)
                    ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = Color.White) }
                    Text("$displayMonth/$displayYear", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    IconButton(
                        onClick = { if (displayMonth < 12) displayMonth++ else { displayMonth = 1; displayYear++ } },
                        modifier = Modifier.size(28.dp)
                    ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.White) }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val tabs = listOf("📊 Chi tiêu", "🏆 Tích lũy", "📈 So sánh tháng")
                tabs.forEachIndexed { idx, label ->
                    Surface(
                        color = if (activeTab == idx) Color.White else Color.White.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.clickable { activeTab = idx }
                    ) {
                        Text(
                            label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (activeTab == idx) primaryColor else Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        when (activeTab) {
            // TAB 0: BIỂU ĐỒ CỘT CHI TIÊU
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = cardSurfaceColor,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, cardBorderColor)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Biểu đồ cột các khoản chi", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextMain)
                                    Text("${formatter.format(totalExpense.toLong())} đ", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = MoneyRed)
                                }
                                Spacer(Modifier.height(16.dp))

                                val maxVal = sortedExpenses.maxOfOrNull { it.second }?.coerceAtLeast(1.0) ?: 1.0
                                Row(
                                    modifier = Modifier.fillMaxWidth().height(190.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    sortedExpenses.forEachIndexed { idx, (cat, amount) ->
                                        val barRatio = if (amount > 0) (amount / maxVal).toFloat().coerceIn(0.08f, 1f) else 0.03f
                                        val barColor = ChartBarPalette[idx % ChartBarPalette.size]

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                "${formatter.format((amount / 1000).toLong())}k",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = barColor
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Box(
                                                modifier = Modifier
                                                    .width(26.dp)
                                                    .height((125 * barRatio).dp)
                                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                                    .background(barColor)
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                cat,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TextMain,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    itemsIndexed(sortedExpenses) { idx, (cat, amount) ->
                        val pct = if (totalExpense > 0) ((amount / totalExpense) * 100).roundToInt() else 0
                        val barColor = ChartBarPalette[idx % ChartBarPalette.size]

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = cardSurfaceColor,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, cardBorderColor)
                        ) {
                            Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                StickerIconBadge(category = cat, isTetTheme = isTet, size = 38.dp, fontSizeSp = 18)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cat, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextMain)
                                    Text(if (idx == 0 && amount > 0) "Chi nhiều nhất tháng" else "Chiếm $pct% tổng chi", fontSize = 11.sp, color = if (idx == 0 && amount > 0) MoneyRed else TextSub)
                                }
                                Surface(color = barColor.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                                    Text("$pct%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = barColor, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Text("${formatter.format(amount.toLong())} đ", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextMain)
                            }
                        }
                    }
                }
            }

            // TAB 1: TÍCH LŨY
            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = cardSurfaceColor,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, MbGoldTop)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Tổng quỹ đang tích lũy", fontSize = 12.sp, color = TextSub)
                                Spacer(Modifier.height(4.dp))
                                Text("${formatter.format(totalSavedAll.toLong())} VNĐ", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = MoneyGreen)
                                if (savingRanking.isNotEmpty() && savingRanking.first().second > 0) {
                                    Spacer(Modifier.height(8.dp))
                                    Surface(color = MbGoldBottom, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            "🏆 Mục tích nhiều nhất: ${savingRanking.first().first.name} (${formatter.format(savingRanking.first().second.toLong())} đ)",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MbAmberAccent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    itemsIndexed(savingRanking) { idx, (jar, saved, target) ->
                        val ratio = if (target > 0) (saved / target).toFloat().coerceIn(0f, 1f) else 0f
                        val color = ChartBarPalette[idx % ChartBarPalette.size]

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = cardSurfaceColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, cardBorderColor)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    StickerIconBadge(category = jar.name, isTetTheme = isTet, size = 40.dp, fontSizeSp = 20)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(jar.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextMain)
                                            if (idx == 0 && saved > 0) {
                                                Spacer(Modifier.width(6.dp))
                                                Surface(color = MbLimeBadge, shape = RoundedCornerShape(6.dp)) {
                                                    Text("TOP 1", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = MbLimeText, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                                }
                                            }
                                        }
                                        Text("Đã tích: ${formatter.format(saved.toLong())} / ${formatter.format(target.toLong())} đ", fontSize = 12.sp, color = TextSub)
                                    }
                                    Text("${(ratio * 100).roundToInt()}%", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = color)
                                }
                                Spacer(Modifier.height(10.dp))
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                    color = color,
                                    trackColor = PageBg
                                )
                            }
                        }
                    }
                }
            }

            // TAB 2: SO SÁNH BIỂU ĐỒ CỘT GIỮA CÁC THÁNG
            else -> {
                val monthSlots = (4 downTo 0).map { offset ->
                    val c = Calendar.getInstance().apply {
                        set(Calendar.YEAR, displayYear)
                        set(Calendar.MONTH, displayMonth - 1)
                        add(Calendar.MONTH, -offset)
                    }
                    val m = c.get(Calendar.MONTH) + 1
                    val y = c.get(Calendar.YEAR)
                    val txs = uiState.transactions.filter { tx ->
                        val tc = Calendar.getInstance().apply { timeInMillis = tx.date }
                        (tc.get(Calendar.MONTH) + 1) == m && tc.get(Calendar.YEAR) == y
                    }
                    val inc = txs.filter { it.type == "INCOME" }.sumOf { it.amount }
                    val exp = txs.filter { it.type == "EXPENSE" }.sumOf { it.amount } + if (inc > 0) uiState.fixedPaidAmount else 0.0
                    Triple("T$m", inc, exp)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = cardSurfaceColor,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, cardBorderColor)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("So sánh Thu & Chi 5 tháng gần nhất", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextMain)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Text("■ Thu nhập", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MoneyGreen)
                                    Text("■ Chi tiêu", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MoneyRed)
                                }
                                Spacer(Modifier.height(16.dp))

                                val maxMonthVal = monthSlots.maxOf { maxOf(it.second, it.third) }.coerceAtLeast(1.0)
                                Row(
                                    modifier = Modifier.fillMaxWidth().height(190.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    monthSlots.forEach { (label, inc, exp) ->
                                        val incRatio = if (inc > 0) (inc / maxMonthVal).toFloat().coerceIn(0.06f, 1f) else 0.03f
                                        val expRatio = if (exp > 0) (exp / maxMonthVal).toFloat().coerceIn(0.06f, 1f) else 0.03f

                                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(14.dp)
                                                        .height((130 * incRatio).dp)
                                                        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                                        .background(MoneyGreen)
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .width(14.dp)
                                                        .height((130 * expRatio).dp)
                                                        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                                        .background(MoneyRed)
                                                )
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextMain)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    itemsIndexed(monthSlots.reversed()) { _, (label, inc, exp) ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = cardSurfaceColor,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, cardBorderColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Tháng ${label.removePrefix("T")}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextMain)
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Thu: +${formatter.format(inc.toLong())} đ", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MoneyGreen)
                                    Text("Chi: -${formatter.format(exp.toLong())} đ", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MoneyRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}