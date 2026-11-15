package com.example.expensetracker

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun JarAllocationScreen(
    uiState: ExpenseUiState,
    onRebalanceJar: (JarItem, Int) -> Unit,
    onSaveJar: (String, String, String, Double, Long) -> Unit,
    onDeleteJar: (JarItem) -> Unit
) {
    val context = LocalContext.current
    val formatter = remember { NumberFormat.getNumberInstance(Locale("vi", "VN")) }
    val expMaster = uiState.config.expenseMasterPercent
    val savMaster = 100 - expMaster

    val cal = remember { Calendar.getInstance() }
    val monthLabel = "Chi tiêu tháng ${cal.get(Calendar.MONTH) + 1}/${cal.get(Calendar.YEAR)}"

    val expenseJars = uiState.jars.filter { it.groupType == "EXPENSE" }
    val savingJars = uiState.jars.filter { it.groupType == "SAVING" }

    var editingJar by remember { mutableStateOf<JarItem?>(null) }
    var showAddJarGroup by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Thẻ tỷ lệ tổng của tháng: CỐ ĐỊNH KHÔNG CHỈNH ĐƯỢC TRONG THÁNG (chỉ chỉnh các mục nhỏ bên dưới)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = NotionCard,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, NotionBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(monthLabel, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NotionTextPrimary)
                        Surface(color = NotionBg, shape = RoundedCornerShape(6.dp), border = BorderStroke(1.dp, NotionBorder)) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = NotionTextSecondary, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Cố định tháng", fontSize = 11.sp, color = NotionTextSecondary)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Chi tiêu: $expMaster%", fontWeight = FontWeight.Bold, color = NotionGreenText, fontSize = 13.sp)
                        Text("Tiết kiệm: $savMaster%", fontWeight = FontWeight.Bold, color = NotionBlueText, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    // Thanh tỷ lệ tĩnh cố định của tháng
                    Row(modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))) {
                        Box(modifier = Modifier.weight(expMaster.coerceAtLeast(1).toFloat()).fillMaxHeight().background(NotionGreenText))
                        Box(modifier = Modifier.weight(savMaster.coerceAtLeast(1).toFloat()).fillMaxHeight().background(NotionBlueText))
                    }
                }
            }
        }

        // Chỉ cho phép kéo chỉnh các mục nhỏ bên trong từng nhóm
        item {
            JarGroupSection(
                title = "Mục nhỏ Chi Tiêu ($expMaster%)",
                accentColor = NotionGreenText,
                jars = expenseJars,
                formatter = formatter,
                onAddClick = { showAddJarGroup = "EXPENSE" },
                onEditClick = { editingJar = it },
                onDeleteClick = { onDeleteJar(it) },
                onSliderChange = { jar, newPct -> onRebalanceJar(jar, newPct) }
            )
        }

        item {
            JarGroupSection(
                title = "Mục nhỏ Tiết Kiệm ($savMaster%)",
                accentColor = NotionBlueText,
                jars = savingJars,
                formatter = formatter,
                onAddClick = { showAddJarGroup = "SAVING" },
                onEditClick = { editingJar = it },
                onDeleteClick = { onDeleteJar(it) },
                onSliderChange = { jar, newPct -> onRebalanceJar(jar, newPct) }
            )
        }
    }

    if (showAddJarGroup != null || editingJar != null) {
        val isEdit = editingJar != null
        val groupType = editingJar?.groupType ?: showAddJarGroup!!
        var nameInput by remember { mutableStateOf(editingJar?.name ?: "") }
        var targetDigits by remember { mutableStateOf(if ((editingJar?.targetAmount ?: 0.0) > 0) editingJar!!.targetAmount.toLong().toString() else "") }
        var deadlineMillis by remember { mutableLongStateOf(editingJar?.deadlineMillis ?: (System.currentTimeMillis() + 90L * 24 * 60 * 60 * 1000)) }

        val dateFormatter = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

        AlertDialog(
            onDismissRequest = { showAddJarGroup = null; editingJar = null },
            containerColor = NotionCard,
            title = { Text(if (isEdit) "Sửa mục '${editingJar!!.name}'" else "Thêm mục mới", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, label = { Text("Tên mục") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = targetDigits,
                        onValueChange = { raw -> targetDigits = raw.filter { it.isDigit() } },
                        label = { Text(if (groupType == "SAVING") "Mục tiêu (VNĐ)" else "Ước tính tháng (VNĐ)") },
                        trailingIcon = { Text("VNĐ", fontSize = 11.sp, color = NotionTextSecondary, modifier = Modifier.padding(end = 10.dp)) },
                        visualTransformation = ThousandSeparatorTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (groupType == "SAVING") {
                        OutlinedButton(
                            onClick = {
                                val c = Calendar.getInstance().apply { timeInMillis = deadlineMillis }
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        val picked = Calendar.getInstance().apply { set(y, m, d) }
                                        deadlineMillis = picked.timeInMillis
                                    },
                                    c.get(Calendar.YEAR),
                                    c.get(Calendar.MONTH),
                                    c.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, NotionBorder),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp), tint = NotionTextPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("Đến ngày: ${dateFormatter.format(Date(deadlineMillis))}", color = NotionTextPrimary)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = targetDigits.toDoubleOrNull() ?: 0.0
                        if (nameInput.isNotBlank()) {
                            onSaveJar(editingJar?.id ?: "", nameInput, groupType, target, if (groupType == "SAVING") deadlineMillis else 0L)
                            showAddJarGroup = null
                            editingJar = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NotionAccent)
                ) { Text("Lưu") }
            },
            dismissButton = {
                TextButton(onClick = { showAddJarGroup = null; editingJar = null }) { Text("Hủy", color = NotionTextSecondary) }
            }
        )
    }
}

@Composable
fun JarGroupSection(
    title: String,
    accentColor: androidx.compose.ui.graphics.Color,
    jars: List<JarItem>,
    formatter: NumberFormat,
    onAddClick: () -> Unit,
    onEditClick: (JarItem) -> Unit,
    onDeleteClick: (JarItem) -> Unit,
    onSliderChange: (JarItem, Int) -> Unit
) {
    val subTotal = jars.sumOf { it.subPercent }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = NotionCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, NotionBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = accentColor)
                    Text("Tổng tỷ lệ nội bộ: $subTotal% / 100%", fontSize = 11.sp, color = NotionTextSecondary)
                }
                OutlinedButton(
                    onClick = onAddClick,
                    border = BorderStroke(1.dp, NotionBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = NotionTextPrimary)
                    Spacer(Modifier.width(4.dp))
                    Text("Thêm mục", fontSize = 12.sp, color = NotionTextPrimary)
                }
            }

            jars.forEach { jar ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(NotionBg)
                        .border(1.dp, NotionBorder, RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${jar.name} (${jar.subPercent}%)", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = NotionTextPrimary)
                            if (jar.targetAmount > 0) {
                                Text("Ước tính: ${formatter.format(jar.targetAmount)} VNĐ", fontSize = 11.sp, color = NotionTextSecondary)
                            }
                        }
                        IconButton(onClick = { onEditClick(jar) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Sửa", tint = NotionTextSecondary, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onDeleteClick(jar) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Xóa", tint = NotionRedText, modifier = Modifier.size(16.dp))
                        }
                    }
                    Slider(
                        value = jar.subPercent.toFloat(),
                        onValueChange = { onSliderChange(jar, it.toInt()) },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(thumbColor = NotionAccent, activeTrackColor = accentColor)
                    )
                }
            }
        }
    }
}