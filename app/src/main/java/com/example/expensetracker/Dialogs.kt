package com.example.expensetracker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionDialog(
    jars: List<JarItem>,
    defaultMasterExpPct: Int,
    onDismiss: () -> Unit,
    onSave: (String, Double, String, String, Boolean, Int, Int, Int) -> Unit
) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale("vi", "VN")) }
    var title by remember { mutableStateOf("") }
    var amountDigits by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("EXPENSE") }
    var isMainIncome by remember { mutableStateOf(true) }
    var selectedCategory by remember { mutableStateOf(jars.firstOrNull()?.name ?: "Ăn uống") }
    var expanded by remember { mutableStateOf(false) }

    var customExpenseRatio by remember { mutableIntStateOf(defaultMasterExpPct) }
    var isMultiInstallment by remember { mutableStateOf(false) }
    var intervalDays by remember { mutableIntStateOf(10) }
    var installmentsCountText by remember { mutableStateOf("3") }

    val quickAmounts = listOf("50.000" to "50000", "100.000" to "100000", "500.000" to "500000", "3.000.000" to "3000000")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NotionCard,
        title = { Text("Ghi chép giao dịch", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = NotionTextPrimary) },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = type == "EXPENSE",
                            onClick = { type = "EXPENSE" },
                            label = { Text("Khoản Chi", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = type == "INCOME",
                            onClick = { type = "INCOME" },
                            label = { Text("Khoản Thu", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    OutlinedTextField(
                        value = amountDigits,
                        onValueChange = { raw -> amountDigits = raw.filter { it.isDigit() } },
                        label = { Text("Số tiền") },
                        trailingIcon = { Text("VNĐ", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NotionTextSecondary, modifier = Modifier.padding(end = 12.dp)) },
                        visualTransformation = ThousandSeparatorTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(quickAmounts) { (label, rawVal) ->
                            AssistChip(onClick = { amountDigits = rawVal }, label = { Text(label, fontSize = 11.sp) })
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Nội dung") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (type == "INCOME") {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = isMainIncome,
                                onClick = { isMainIncome = true },
                                label = { Text("Thu chính", fontSize = 12.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = !isMainIncome,
                                onClick = { isMainIncome = false },
                                label = { Text("Thu phụ", fontSize = 12.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (isMainIncome) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NotionBg)
                                    .border(1.dp, NotionBorder, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Chi tiêu: $customExpenseRatio%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NotionGreenText)
                                    Text("Tiết kiệm: ${100 - customExpenseRatio}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NotionBlueText)
                                }
                                Slider(
                                    value = customExpenseRatio.toFloat(),
                                    onValueChange = { customExpenseRatio = it.toInt() },
                                    valueRange = 0f..100f,
                                    colors = SliderDefaults.colors(thumbColor = NotionAccent, activeTrackColor = NotionGreenText, inactiveTrackColor = NotionBlueBg)
                                )

                                HorizontalDivider(color = NotionBorder)

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = !isMultiInstallment,
                                        onClick = { isMultiInstallment = false },
                                        label = { Text("Nhận 1 lần", fontSize = 11.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilterChip(
                                        selected = isMultiInstallment,
                                        onClick = { isMultiInstallment = true },
                                        label = { Text("Nhận nhiều lần", fontSize = 11.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                if (isMultiInstallment) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(selected = intervalDays == 10, onClick = { intervalDays = 10 }, label = { Text("10 ngày / lần", fontSize = 11.sp) })
                                        FilterChip(selected = intervalDays == 7, onClick = { intervalDays = 7 }, label = { Text("1 tuần / lần", fontSize = 11.sp) })
                                    }

                                    OutlinedTextField(
                                        value = installmentsCountText,
                                        onValueChange = { raw -> installmentsCountText = raw.filter { it.isDigit() }.take(2) },
                                        label = { Text("Số đợt nhận") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    val totalVal = amountDigits.toDoubleOrNull() ?: 0.0
                                    val countVal = (installmentsCountText.toIntOrNull() ?: 1).coerceAtLeast(1)
                                    if (totalVal > 0 && countVal > 1) {
                                        Text(
                                            "Mỗi đợt: ${formatter.format((totalVal / countVal).toLong())} VNĐ (Nhận đợt 1 ngay)",
                                            fontSize = 11.sp,
                                            color = NotionBlueText,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (type == "EXPENSE" || !isMainIncome) {
                    item {
                        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                            OutlinedTextField(
                                value = selectedCategory,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Chọn hũ") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                jars.forEach { jar ->
                                    DropdownMenuItem(text = { Text(jar.name) }, onClick = { selectedCategory = jar.name; expanded = false })
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountDigits.toDoubleOrNull() ?: 0.0
                    if (title.isNotBlank() && amount > 0) {
                        val useMain = type == "INCOME" && isMainIncome
                        val count = if (useMain && isMultiInstallment) (installmentsCountText.toIntOrNull() ?: 1).coerceAtLeast(1) else 1
                        onSave(title, amount, type, selectedCategory, useMain, customExpenseRatio, count, intervalDays)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NotionAccent)
            ) { Text("Lưu") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy", color = NotionTextSecondary) } }
    )
}