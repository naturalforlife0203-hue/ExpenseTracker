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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

    val isTet = uiState.config.tetThemeActive
    val primaryColor = if (isTet) TetRedPrimary else MbPrimaryBlue
    val cardSurfaceColor = if (isTet) TetCardTint.copy(alpha = 0.96f) else CardWhite.copy(alpha = 0.96f)
    val cardBorderColor = if (isTet) Color(0xFFFFCDD2) else BorderSoft

    val expenseJars = uiState.jars
        .filter { it.groupType == "EXPENSE" || it.groupType == "FIXED" }
        .distinctBy { it.name.trim().lowercase() }
    val savingJars = uiState.jars
        .filter { it.groupType == "SAVING" }
        .distinctBy { it.name.trim().lowercase() }

    var editingJar by remember { mutableStateOf<JarItem?>(null) }
    var showAddJarGroup by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(primaryColor)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text("Quản lý Hũ & Mục tiêu", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                JarGroupSection(
                    title = "Hũ Chi Tiêu ($expMaster%)",
                    accentColor = primaryColor,
                    isTetTheme = isTet,
                    surfaceColor = cardSurfaceColor,
                    borderColor = cardBorderColor,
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
                    title = "Mục Tiêu Tiết Kiệm ($savMaster%)",
                    accentColor = MoneyGreen,
                    isTetTheme = isTet,
                    surfaceColor = cardSurfaceColor,
                    borderColor = cardBorderColor,
                    jars = savingJars,
                    formatter = formatter,
                    onAddClick = { showAddJarGroup = "SAVING" },
                    onEditClick = { editingJar = it },
                    onDeleteClick = { onDeleteJar(it) },
                    onSliderChange = { jar, newPct -> onRebalanceJar(jar, newPct) }
                )
            }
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
            containerColor = CardWhite,
            title = { Text(if (isEdit) "Sửa '${editingJar!!.name}'" else "Thêm hũ mới", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, label = { Text("Tên hũ") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = targetDigits,
                        onValueChange = { raw -> targetDigits = raw.filter { it.isDigit() } },
                        label = { Text(if (groupType == "SAVING") "Mục tiêu (VNĐ)" else "Hạn mức tháng (VNĐ)") },
                        trailingIcon = { Text("VNĐ", fontSize = 11.sp, color = TextSub, modifier = Modifier.padding(end = 10.dp)) },
                        visualTransformation = ThousandSeparatorTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (groupType == "SAVING") {
                        OutlinedButton(
                            onClick = {
                                val c = Calendar.getInstance().apply { timeInMillis = deadlineMillis }
                                DatePickerDialog(context, { _, y, m, d ->
                                    deadlineMillis = Calendar.getInstance().apply { set(y, m, d) }.timeInMillis
                                }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, BorderSoft),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp), tint = primaryColor)
                            Spacer(Modifier.width(8.dp))
                            Text("Đến ngày: ${dateFormatter.format(Date(deadlineMillis))}", color = TextMain)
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
                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor)
                ) { Text("Lưu") }
            },
            dismissButton = {
                TextButton(onClick = { showAddJarGroup = null; editingJar = null }) { Text("Hủy", color = TextSub) }
            }
        )
    }
}

@Composable
fun JarGroupSection(
    title: String,
    accentColor: Color,
    isTetTheme: Boolean,
    surfaceColor: Color,
    borderColor: Color,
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
        color = surfaceColor,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = accentColor)
                    Text("Tổng tỷ lệ: $subTotal% / 100%", fontSize = 11.sp, color = TextSub)
                }
                OutlinedButton(
                    onClick = onAddClick,
                    border = BorderStroke(1.dp, borderColor),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = accentColor)
                    Spacer(Modifier.width(4.dp))
                    Text("Thêm hũ", fontSize = 12.sp, color = accentColor)
                }
            }

            jars.forEach { jar ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PageBg)
                        .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            StickerIconBadge(category = jar.name, isTetTheme = isTetTheme, size = 34.dp, fontSizeSp = 16)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("${jar.name} (${jar.subPercent}%)", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = TextMain)
                                if (jar.targetAmount > 0) {
                                    Text("Mục tiêu: ${formatter.format(jar.targetAmount)} VNĐ", fontSize = 11.sp, color = TextSub)
                                }
                            }
                        }
                        IconButton(onClick = { onEditClick(jar) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Sửa", tint = TextSub, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onDeleteClick(jar) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Xóa", tint = MoneyRed, modifier = Modifier.size(16.dp))
                        }
                    }
                    Slider(
                        value = jar.subPercent.toFloat(),
                        onValueChange = { onSliderChange(jar, it.toInt()) },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor)
                    )
                }
            }
        }
    }
}