package com.example.expensetracker

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DashboardScreen(
    uiState: ExpenseUiState,
    onDeleteTransaction: (TransactionItem) -> Unit,
    onSweepSurplus: (Double) -> Unit,
    onReceiveInstallment: (IncomeSchedule) -> Unit
) {
    val context = LocalContext.current
    val formatter = remember { NumberFormat.getNumberInstance(Locale("vi", "VN")) }
    val dateFormatter = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
    val shortDateFormatter = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    var selectedJarForHistory by remember { mutableStateOf<JarItem?>(null) }

    val expenseJars = uiState.jars.filter { it.groupType == "EXPENSE" }
    val savingJars = uiState.jars.filter { it.groupType == "SAVING" }

    // Tổng chi trong ngày hôm nay (không ép cứng ăn bao nhiêu hay mua đồ bao nhiêu, chỉ cần tổng ngày nằm trong hạn mức)
    val calStart = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
    }
    val todaySpent = uiState.transactions.filter { it.type == "EXPENSE" && it.date >= calStart.timeInMillis }.sumOf { it.amount }
    val dailyAllowance = if (uiState.config.dailyLimitAmount > 0) {
        uiState.config.dailyLimitAmount
    } else {
        expenseJars.sumOf { it.targetAmount } / 30.0
    }
    val todaySurplus = dailyAllowance - todaySpent

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        // STICKY HEADER: Khi scroll xuống, các mục bên dưới sẽ trượt đè lên thẻ Số dư này
        stickyHeader {
            StickyBalanceHeaderCard(
                balance = uiState.balance,
                totalIncome = uiState.totalIncome,
                totalExpense = uiState.totalExpense,
                formatter = formatter
            )
        }

        // Thẻ theo dõi Các đợt nhận Thu chính nhiều lần
        if (uiState.schedules.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Đợt nhận thu chính theo kỳ", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NotionTextSecondary)
                    uiState.schedules.forEach { sch ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = NotionCard,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, NotionBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sch.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = NotionTextPrimary)
                                    Text("Đã nhận ${sch.receivedInstallments}/${sch.totalInstallments} đợt (${formatter.format(sch.perInstallmentAmount)} đ/đợt)", fontSize = 12.sp, color = NotionTextSecondary)
                                    Text("Kỳ kế: ${shortDateFormatter.format(Date(sch.nextReceiveMillis))}", fontSize = 11.sp, color = NotionBlueText)
                                }
                                OutlinedButton(
                                    onClick = {
                                        onReceiveInstallment(sch)
                                        Toast.makeText(context, "Đã nhận đợt ${sch.receivedInstallments + 1}!", Toast.LENGTH_SHORT).show()
                                    },
                                    border = BorderStroke(1.dp, NotionBorder),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) { Text("Nhận đợt ${sch.receivedInstallments + 1}", fontSize = 12.sp, color = NotionTextPrimary) }
                            }
                        }
                    }
                }
            }
        }

        // Hạn mức tổng chi 1 ngày (linh hoạt mọi danh mục miễn đủ trong định mức ngày)
        if (dailyAllowance > 0) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = NotionCard,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, NotionBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hạn mức chi hôm nay: ${formatter.format(dailyAllowance.toLong())} VNĐ", fontSize = 11.sp, color = NotionTextSecondary)
                            Spacer(Modifier.height(2.dp))
                            if (todaySurplus >= 0) {
                                Text("Đã tiêu ${formatter.format(todaySpent)} đ • Còn dư ${formatter.format(todaySurplus.toLong())} đ", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = NotionGreenText)
                            } else {
                                Text("Đã tiêu ${formatter.format(todaySpent)} đ • Vượt ${formatter.format((-todaySurplus).toLong())} đ", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = NotionRedText)
                            }
                        }
                        if (todaySurplus > 1000) {
                            Surface(
                                color = NotionGreenBg,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clickable {
                                    onSweepSurplus(todaySurplus.toLong().toDouble())
                                    Toast.makeText(context, "Đã cất ${formatter.format(todaySurplus.toLong())} đ vào Hũ Dư", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Text("Cất Hũ Dư", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NotionGreenText, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                }
            }
        }

        // Các Hũ Chi Tiêu
        if (expenseJars.isNotEmpty()) {
            item {
                Column {
                    Text("Hũ Chi Tiêu (${uiState.config.expenseMasterPercent}% cố định tháng)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NotionTextSecondary)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(expenseJars) { jar ->
                            val allocated = uiState.transactions.filter { it.type == "INCOME" && it.category == jar.name }.sumOf { it.amount }
                            val spent = uiState.transactions.filter { it.type == "EXPENSE" && it.category == jar.name }.sumOf { it.amount }
                            val limit = if (allocated > 0) allocated else jar.targetAmount
                            val ratio = if (limit > 0) (spent / limit).toFloat().coerceIn(0f, 1f) else 0f
                            val isOver = limit > 0 && spent > limit

                            NotionJarCard(
                                jar = jar,
                                currentAmount = spent,
                                targetAmount = limit,
                                ratio = ratio,
                                tagBg = if (isOver) NotionRedBg else NotionGreenBg,
                                tagText = if (isOver) NotionRedText else NotionGreenText,
                                formatter = formatter,
                                onClick = { selectedJarForHistory = jar }
                            )
                        }
                    }
                }
            }
        }

        // Các Hũ Tiết Kiệm
        if (savingJars.isNotEmpty()) {
            item {
                Column {
                    Text("Hũ Tiết Kiệm (${100 - uiState.config.expenseMasterPercent}% cố định tháng)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NotionTextSecondary)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(savingJars) { jar ->
                            val saved = uiState.transactions.filter { it.type == "INCOME" && it.category == jar.name }.sumOf { it.amount }
                            val ratio = if (jar.targetAmount > 0) (saved / jar.targetAmount).toFloat().coerceIn(0f, 1f) else 0f

                            NotionJarCard(
                                jar = jar,
                                currentAmount = saved,
                                targetAmount = jar.targetAmount,
                                ratio = ratio,
                                tagBg = NotionBlueBg,
                                tagText = NotionBlueText,
                                formatter = formatter,
                                onClick = { selectedJarForHistory = jar }
                            )
                        }
                    }
                }
            }
        }

        // Phần Log ghi rõ từng danh mục (ăn bao nhiêu, mua đồ bao nhiêu...) để thống kê
        item {
            Text("Nhật ký chi tiết từng mục", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NotionTextSecondary)
        }

        if (uiState.transactions.isEmpty()) {
            item {
                Surface(modifier = Modifier.fillMaxWidth(), color = NotionCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, NotionBorder)) {
                    Text("Chưa có dữ liệu.", modifier = Modifier.padding(14.dp), color = NotionTextSecondary, fontSize = 13.sp)
                }
            }
        } else {
            items(uiState.transactions) { item ->
                val isExpense = item.type == "EXPENSE"
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = NotionCard,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, NotionBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = NotionTextPrimary)
                            Spacer(Modifier.height(3.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(color = NotionBg, shape = RoundedCornerShape(4.dp)) {
                                    Text(item.category, fontSize = 11.sp, color = NotionTextSecondary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(dateFormatter.format(Date(item.date)), fontSize = 11.sp, color = NotionTextSecondary)
                            }
                        }
                        Text(
                            "${if (isExpense) "-" else "+"}${formatter.format(item.amount)} đ",
                            color = if (isExpense) NotionRedText else NotionGreenText,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        IconButton(onClick = { onDeleteTransaction(item) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Xóa", tint = NotionBorder, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (selectedJarForHistory != null) {
        val jar = selectedJarForHistory!!
        val jarTxs = uiState.transactions.filter { it.category == jar.name }
        val totalIn = jarTxs.filter { it.type == "INCOME" }.sumOf { it.amount }
        val totalOut = jarTxs.filter { it.type == "EXPENSE" }.sumOf { it.amount }

        AlertDialog(
            onDismissRequest = { selectedJarForHistory = null },
            containerColor = NotionCard,
            title = {
                Column {
                    Text(jar.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NotionTextPrimary)
                    Text("Nạp: +${formatter.format(totalIn)} đ • Chi: -${formatter.format(totalOut)} đ", fontSize = 12.sp, color = NotionTextSecondary)
                }
            },
            text = {
                if (jarTxs.isEmpty()) {
                    Text("Chưa có giao dịch trong hũ này.", color = NotionTextSecondary, fontSize = 13.sp)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(jarTxs) { tx ->
                            val isExp = tx.type == "EXPENSE"
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(NotionBg).padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.title, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = NotionTextPrimary)
                                    Text(dateFormatter.format(Date(tx.date)), fontSize = 11.sp, color = NotionTextSecondary)
                                }
                                Text(
                                    "${if (isExp) "-" else "+"}${formatter.format(tx.amount)} đ",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = if (isExp) NotionRedText else NotionGreenText
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedJarForHistory = null }) { Text("Đóng", color = NotionTextPrimary) } }
        )
    }
}

@Composable
fun NotionJarCard(
    jar: JarItem,
    currentAmount: Double,
    targetAmount: Double,
    ratio: Float,
    tagBg: Color,
    tagText: Color,
    formatter: NumberFormat,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.width(126.dp).clickable { onClick() },
        color = NotionCard,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, NotionBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(jar.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = NotionTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Surface(color = tagBg, shape = RoundedCornerShape(4.dp)) {
                    Text("${(ratio * 100).toInt()}%", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = tagText, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            val curK = formatter.format((currentAmount / 1000).toLong())
            val tarK = if (targetAmount > 0) formatter.format((targetAmount / 1000).toLong()) else "∞"
            Text("${curK}k / ${tarK}k", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NotionTextPrimary)
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                color = tagText,
                trackColor = NotionBg
            )
            Spacer(Modifier.height(4.dp))
            Text("${jar.subPercent}% nhóm", fontSize = 10.sp, color = NotionTextSecondary)
        }
    }
}