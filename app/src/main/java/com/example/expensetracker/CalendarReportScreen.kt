package com.example.expensetracker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun CalendarReportScreen(uiState: ExpenseUiState) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale("vi", "VN")) }
    val todayCal = remember { Calendar.getInstance() }
    var selectedDayOfMonth by remember { mutableIntStateOf(todayCal.get(Calendar.DAY_OF_MONTH)) }
    val currentMonth = todayCal.get(Calendar.MONTH)
    val currentYear = todayCal.get(Calendar.YEAR)
    val maxDaysInMonth = todayCal.getActualMaximum(Calendar.DAY_OF_MONTH)

    val monthTxs = uiState.transactions.filter { tx ->
        val c = Calendar.getInstance().apply { timeInMillis = tx.date }
        c.get(Calendar.MONTH) == currentMonth && c.get(Calendar.YEAR) == currentYear
    }

    val selectedDayTxs = monthTxs.filter { tx ->
        val c = Calendar.getInstance().apply { timeInMillis = tx.date }
        c.get(Calendar.DAY_OF_MONTH) == selectedDayOfMonth
    }

    val daysWithExpense = monthTxs.filter { it.type == "EXPENSE" }.map { tx ->
        Calendar.getInstance().apply { timeInMillis = tx.date }.get(Calendar.DAY_OF_MONTH)
    }.toSet()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = NotionCard,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, NotionBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Lịch chi tiêu Tháng ${currentMonth + 1}/$currentYear", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = NotionTextPrimary)
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items((1..maxDaysInMonth).toList()) { day ->
                            val isSelected = day == selectedDayOfMonth
                            val hasSpend = daysWithExpense.contains(day)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) NotionAccent else NotionBg)
                                    .border(1.dp, if (isSelected) NotionAccent else NotionBorder, RoundedCornerShape(8.dp))
                                    .clickable { selectedDayOfMonth = day }
                                    .padding(vertical = 8.dp)
                            ) {
                                Text("$day", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (isSelected) Color.White else NotionTextPrimary)
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isSelected && hasSpend -> Color.White
                                                hasSpend -> NotionRedText
                                                else -> Color.Transparent
                                            }
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Đồ thị thống kê rõ ăn bao nhiêu, mua đồ bao nhiêu trong ngày được chọn
        item {
            val dayExpenses = selectedDayTxs.filter { it.type == "EXPENSE" }
            val totalDayExpense = dayExpenses.sumOf { it.amount }
            val grouped = dayExpenses.groupBy { it.category }.mapValues { it.value.sumOf { tx -> tx.amount } }
            val colors = listOf(NotionGreenText, NotionOrangeText, NotionBlueText, NotionRedText, NotionAccent)

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = NotionCard,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, NotionBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Thống kê ngày $selectedDayOfMonth/${currentMonth + 1}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = NotionTextPrimary)
                        Text("${formatter.format(totalDayExpense)} đ", fontWeight = FontWeight.Bold, color = NotionRedText, fontSize = 15.sp)
                    }
                    Spacer(Modifier.height(12.dp))

                    if (grouped.isEmpty()) {
                        Text("Không có khoản chi nào trong ngày.", fontSize = 13.sp, color = NotionTextSecondary)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Canvas(modifier = Modifier.size(90.dp)) {
                                var startAngle = -90f
                                grouped.entries.forEachIndexed { idx, entry ->
                                    val sweep = (entry.value.toFloat() / totalDayExpense.toFloat()) * 360f
                                    drawArc(colors[idx % colors.size], startAngle, sweep, useCenter = true)
                                    startAngle += sweep
                                }
                            }
                            Spacer(Modifier.width(16.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                grouped.entries.forEachIndexed { idx, entry ->
                                    val pct = ((entry.value / totalDayExpense) * 100).toInt()
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(colors[idx % colors.size]))
                                        Spacer(Modifier.width(6.dp))
                                        Text("${entry.key}: $pct% (${formatter.format(entry.value)} đ)", fontSize = 12.sp, color = NotionTextPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        items(uiState.insights) { advice ->
            Surface(modifier = Modifier.fillMaxWidth(), color = NotionCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, NotionBorder)) {
                Text(text = advice, modifier = Modifier.padding(14.dp), fontSize = 13.sp, color = NotionTextPrimary)
            }
        }
    }
}