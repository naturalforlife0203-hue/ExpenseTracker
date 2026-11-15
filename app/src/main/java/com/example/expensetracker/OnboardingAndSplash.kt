package com.example.expensetracker

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

data class CategoryTagOption(
    val name: String,
    val emoji: String,
    val bgColor: Color,
    val accentColor: Color
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingWizardScreen(
    onCompleteSetup: (
        fixedEstimates: Map<String, Double>,
        expenseEstimates: Map<String, Double>,
        savingGoals: Map<String, Double>,
        monthlyLivingIncome: Double,
        expenseMasterPct: Int,
        dailyLimit: Double
    ) -> Unit
) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale("vi", "VN")) }
    var step by remember { mutableIntStateOf(0) }

    // Danh sách tag màu pastel giống video: mỗi mục chi tiêu là một ô badge độc lập
    val expenseTags = remember {
        mutableStateListOf(
            CategoryTagOption("Ăn uống", "🍜", Color(0xFFFFF3E0), Color(0xFFE65100)),
            CategoryTagOption("Tiền trọ", "🏠", Color(0xFFE3F2FD), Color(0xFF1565C0)),
            CategoryTagOption("Mua sắm", "🛍️", Color(0xFFF3E5F5), Color(0xFF7B1FA2)),
            CategoryTagOption("Di chuyển", "🛵", Color(0xFFE0F2F1), Color(0xFF00695C)),
            CategoryTagOption("Hóa đơn", "⚡", Color(0xFFFFEBEE), Color(0xFFC62828)),
            CategoryTagOption("Giải trí", "🎮", Color(0xFFE8EAF6), Color(0xFF283593)),
            CategoryTagOption("Sức khỏe", "💊", Color(0xFFE8F5E9), Color(0xFF2E7D32)),
            CategoryTagOption("Học tập", "📚", Color(0xFFFFF8E1), Color(0xFFF9A825))
        )
    }
    val selectedExpenseNames = remember { mutableStateListOf("Ăn uống", "Tiền trọ", "Mua sắm") }

    val savingTags = remember {
        mutableStateListOf(
            CategoryTagOption("Mua PC", "💻", Color(0xFFE1F5FE), Color(0xFF0277BD)),
            CategoryTagOption("Dự phòng", "🛡️", Color(0xFFE8F5E9), Color(0xFF2E7D32)),
            CategoryTagOption("Du lịch", "✈️", Color(0xFFFFF3E0), Color(0xFFEF6C00)),
            CategoryTagOption("Hũ Tết", "🧧", Color(0xFFFFEBEE), Color(0xFFC62828))
        )
    }
    val selectedSavingNames = remember { mutableStateListOf("Mua PC", "Dự phòng") }

    // Popup thêm mới mục (giữ giao diện sạch sẽ như video)
    var addDialogGroup by remember { mutableStateOf<String?>(null) } // "EXPENSE" hoặc "SAVING"
    var newTagName by remember { mutableStateOf("") }

    // Bước 2: Tiền sinh hoạt tháng & Hạn mức ngày
    var monthlyLivingDigits by remember { mutableStateOf("3000000") }
    var expenseMasterPct by remember { mutableIntStateOf(67) }
    var dailyLimitDigits by remember { mutableStateOf("67000") }

    // Bước 3: Ước tính từng mục
    val expenseEstimatesMap = remember { mutableStateMapOf("Tiền trọ" to "3000000") }
    val savingTargetsMap = remember { mutableStateMapOf<String, String>() }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                (slideInHorizontally { it / 3 } + fadeIn(tween(320)))
                    .togetherWith(slideOutHorizontally { -it / 3 } + fadeOut(tween(220)))
            },
            label = "onboarding_flow"
        ) { currentStep ->
            when (currentStep) {
                // MÀN CHÀO MỪNG ANIMATION MỞ ĐẦU
                0 -> WelcomeIntroAnimatedView(onStartClick = { step = 1 })

                // BƯỚC 1: THIẾT LẬP DANH MỤC (CHUẨN PHONG CÁCH VIDEO)
                1 -> {
                    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
                        Text("Thiết lập danh mục", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = NotionTextPrimary)
                        Text("Chọn các mục chi tiêu và tiết kiệm của bạn", fontSize = 13.sp, color = NotionTextSecondary)
                        Spacer(Modifier.height(18.dp))

                        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                            // Nhóm 1: Đề xuất chi phí
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Đề xuất chi phí", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = NotionTextPrimary)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        expenseTags.forEach { tag ->
                                            val isSelected = selectedExpenseNames.contains(tag.name)
                                            PastelCategoryPill(
                                                tag = tag,
                                                isSelected = isSelected,
                                                onClick = {
                                                    if (isSelected) selectedExpenseNames.remove(tag.name)
                                                    else selectedExpenseNames.add(tag.name)
                                                }
                                            )
                                        }
                                    }
                                    // Nút "+ Thêm mới" tối giản giống video
                                    Surface(
                                        color = NotionAccent,
                                        shape = RoundedCornerShape(20.dp),
                                        modifier = Modifier.clickable {
                                            newTagName = ""
                                            addDialogGroup = "EXPENSE"
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Thêm mới", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }

                            // Nhóm 2: Đề xuất tiết kiệm
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Mục tiêu tiết kiệm", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = NotionTextPrimary)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        savingTags.forEach { tag ->
                                            val isSelected = selectedSavingNames.contains(tag.name)
                                            PastelCategoryPill(
                                                tag = tag,
                                                isSelected = isSelected,
                                                onClick = {
                                                    if (isSelected) selectedSavingNames.remove(tag.name)
                                                    else selectedSavingNames.add(tag.name)
                                                }
                                            )
                                        }
                                    }
                                    Surface(
                                        color = NotionAccent,
                                        shape = RoundedCornerShape(20.dp),
                                        modifier = Modifier.clickable {
                                            newTagName = ""
                                            addDialogGroup = "SAVING"
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Thêm mới", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { if (selectedExpenseNames.isNotEmpty()) step = 2 },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NotionGreenText),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Hoàn tất danh mục", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // BƯỚC 2: NHẬP TIỀN SINH HOẠT THÁNG & ĐỊNH MỨC NGÀY
                2 -> {
                    val livingVal = monthlyLivingDigits.toDoubleOrNull() ?: 0.0
                    val expensePool = livingVal * (expenseMasterPct / 100.0)
                    val savingPool = livingVal - expensePool
                    val recommendedDaily = (expensePool / 30.0).toLong()
                    val enteredDaily = dailyLimitDigits.toDoubleOrNull() ?: 0.0
                    val isDailyOverBudget = expensePool > 0 && (enteredDaily * 30) > expensePool

                    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { step = 1 }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                            }
                            Text("Ngân sách sinh hoạt & Ngày", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = NotionTextPrimary)
                        }
                        Spacer(Modifier.height(12.dp))

                        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            item {
                                Surface(color = NotionBg, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text("Tiền sinh hoạt hàng tháng (tách riêng tiền trọ)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = NotionTextPrimary)
                                        OutlinedTextField(
                                            value = monthlyLivingDigits,
                                            onValueChange = { raw ->
                                                monthlyLivingDigits = raw.filter { it.isDigit() }
                                                val newPool = (monthlyLivingDigits.toDoubleOrNull() ?: 0.0) * (expenseMasterPct / 100.0)
                                                dailyLimitDigits = (newPool / 30.0).toLong().toString()
                                            },
                                            label = { Text("Tiền sinh hoạt / tháng") },
                                            trailingIcon = { Text("VNĐ", fontSize = 12.sp, color = NotionTextSecondary, modifier = Modifier.padding(end = 12.dp)) },
                                            visualTransformation = ThousandSeparatorTransformation(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Tiêu: $expenseMasterPct% (${formatter.format(expensePool.toLong())} đ)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NotionGreenText)
                                            Text("Tích: ${100 - expenseMasterPct}% (${formatter.format(savingPool.toLong())} đ)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NotionBlueText)
                                        }
                                        Slider(
                                            value = expenseMasterPct.toFloat(),
                                            onValueChange = {
                                                expenseMasterPct = it.toInt()
                                                val newPool = livingVal * (expenseMasterPct / 100.0)
                                                dailyLimitDigits = (newPool / 30.0).toLong().toString()
                                            },
                                            valueRange = 10f..90f,
                                            colors = SliderDefaults.colors(thumbColor = NotionGreenText, activeTrackColor = NotionGreenText, inactiveTrackColor = NotionBlueBg)
                                        )
                                    }
                                }
                            }

                            item {
                                Surface(color = NotionBg, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Hạn mức chi tiêu 1 ngày", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = NotionTextPrimary)
                                        Text("Gợi ý hợp lý: ~${formatter.format(recommendedDaily)} VNĐ/ngày", fontSize = 12.sp, color = NotionGreenText)

                                        OutlinedTextField(
                                            value = dailyLimitDigits,
                                            onValueChange = { raw -> dailyLimitDigits = raw.filter { it.isDigit() } },
                                            label = { Text("Số tiền tối đa mỗi ngày") },
                                            trailingIcon = { Text("VNĐ", fontSize = 12.sp, color = NotionTextSecondary, modifier = Modifier.padding(end = 12.dp)) },
                                            visualTransformation = ThousandSeparatorTransformation(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        if (isDailyOverBudget) {
                                            Text("⚠️ Mức này vượt quá quỹ sinh hoạt tháng (${formatter.format(expensePool.toLong())} đ)!", fontSize = 12.sp, color = NotionRedText)
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (livingVal > 0 && enteredDaily > 0 && !isDailyOverBudget) {
                                    val variableItems = selectedExpenseNames.filter { !it.contains("trọ", ignoreCase = true) }
                                    val defaultEach = if (variableItems.isNotEmpty()) (expensePool / variableItems.size).toLong().toString() else "500000"
                                    selectedExpenseNames.forEach {
                                        if (!expenseEstimatesMap.containsKey(it)) {
                                            expenseEstimatesMap[it] = if (it.contains("trọ", ignoreCase = true)) "3000000" else defaultEach
                                        }
                                    }
                                    selectedSavingNames.forEach {
                                        if (!savingTargetsMap.containsKey(it)) savingTargetsMap[it] = "5000000"
                                    }
                                    step = 3
                                }
                            },
                            enabled = livingVal > 0 && enteredDaily > 0 && !isDailyOverBudget,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NotionGreenText),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("Tiếp tục", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                    }
                }

                // BƯỚC 3: ƯỚC TÍNH TỪNG MỤC -> BẮT ĐẦU THÔI
                3 -> {
                    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { step = 2 }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                            }
                            Text("Ước tính cho từng mục", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = NotionTextPrimary)
                        }
                        Spacer(Modifier.height(10.dp))

                        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(selectedExpenseNames) { cat ->
                                Surface(color = NotionBg, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(cat, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = NotionTextPrimary)
                                        Spacer(Modifier.height(6.dp))
                                        OutlinedTextField(
                                            value = expenseEstimatesMap[cat] ?: "",
                                            onValueChange = { raw -> expenseEstimatesMap[cat] = raw.filter { it.isDigit() } },
                                            label = { Text(if (cat.contains("trọ", ignoreCase = true)) "Tiền trọ cố định/tháng" else "Ước tính chi/tháng") },
                                            trailingIcon = { Text("VNĐ", fontSize = 11.sp, color = NotionTextSecondary, modifier = Modifier.padding(end = 10.dp)) },
                                            visualTransformation = ThousandSeparatorTransformation(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }

                            items(selectedSavingNames) { sav ->
                                Surface(color = NotionBg, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("Mục tiêu: $sav", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = NotionBlueText)
                                        Spacer(Modifier.height(6.dp))
                                        OutlinedTextField(
                                            value = savingTargetsMap[sav] ?: "",
                                            onValueChange = { raw -> savingTargetsMap[sav] = raw.filter { it.isDigit() } },
                                            label = { Text("Số tiền muốn tích") },
                                            trailingIcon = { Text("VNĐ", fontSize = 11.sp, color = NotionTextSecondary, modifier = Modifier.padding(end = 10.dp)) },
                                            visualTransformation = ThousandSeparatorTransformation(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                val fixedMap = mutableMapOf<String, Double>()
                                val variableExpMap = mutableMapOf<String, Double>()
                                selectedExpenseNames.forEach { name ->
                                    val v = (expenseEstimatesMap[name]?.toDoubleOrNull() ?: 500_000.0).coerceAtLeast(0.0)
                                    if (name.contains("trọ", ignoreCase = true)) fixedMap[name] = v
                                    else variableExpMap[name] = v
                                }
                                val savMap = selectedSavingNames.associateWith { (savingTargetsMap[it]?.toDoubleOrNull() ?: 2_000_000.0).coerceAtLeast(50_000.0) }
                                val mIncome = monthlyLivingDigits.toDoubleOrNull() ?: 3_000_000.0
                                val dLimit = dailyLimitDigits.toDoubleOrNull() ?: 67_000.0
                                onCompleteSetup(fixedMap, variableExpMap, savMap, mIncome, expenseMasterPct, dLimit)
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NotionGreenText),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("🚀 Bắt đầu thôi!", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }

    // Popup thêm danh mục mới khi bấm "+ Thêm mới"
    if (addDialogGroup != null) {
        AlertDialog(
            onDismissRequest = { addDialogGroup = null },
            containerColor = Color.White,
            title = { Text(if (addDialogGroup == "EXPENSE") "Thêm mục chi tiêu" else "Thêm mục tiêu tiết kiệm", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newTagName,
                    onValueChange = { newTagName = it },
                    label = { Text("Tên mục (VD: Nuôi thú cưng, Mua xe)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = newTagName.trim()
                        if (clean.isNotEmpty()) {
                            if (addDialogGroup == "EXPENSE") {
                                if (expenseTags.none { it.name.equals(clean, true) }) {
                                    expenseTags.add(CategoryTagOption(clean, "✨", Color(0xFFF3E5F5), Color(0xFF6A1B9A)))
                                    selectedExpenseNames.add(clean)
                                }
                            } else {
                                if (savingTags.none { it.name.equals(clean, true) }) {
                                    savingTags.add(CategoryTagOption(clean, "🎯", Color(0xFFE0F7FA), Color(0xFF00838F)))
                                    selectedSavingNames.add(clean)
                                }
                            }
                            addDialogGroup = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NotionGreenText)
                ) { Text("Thêm") }
            },
            dismissButton = {
                TextButton(onClick = { addDialogGroup = null }) { Text("Hủy", color = NotionTextSecondary) }
            }
        )
    }
}

// Ô badge danh mục pastel bo tròn tối giản (giống hệt video tham khảo)
@Composable
private fun PastelCategoryPill(
    tag: CategoryTagOption,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (isSelected) tag.bgColor else Color(0xFFF5F5F4),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) tag.accentColor else Color(0xFFE7E5E4)
        ),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(tag.emoji, fontSize = 15.sp)
            Spacer(Modifier.width(6.dp))
            Text(
                text = tag.name,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) tag.accentColor else NotionTextPrimary
            )
            if (isSelected) {
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Default.Check, contentDescription = null, tint = tag.accentColor, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
private fun WelcomeIntroAnimatedView(onStartClick: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(120L)
        visible = true
    }

    val infiniteTransition = rememberInfiniteTransition(label = "welcome_float")
    val floatY by infiniteTransition.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(animation = tween(1400, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
        label = "floatY"
    )

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .offset(y = floatY.dp)
                .size(104.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(NotionGreenBg),
            contentAlignment = Alignment.Center
        ) {
            Text("📒", fontSize = 48.sp)
        }

        Spacer(Modifier.height(26.dp))

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(550)) + slideInVertically(tween(550)) { 25 }
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Chào mừng bạn đến với Sổ Thu Chi",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = NotionTextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Trước khi vào app, hãy để mình giúp bạn lên mục tiêu và chia ngân sách thông minh bằng cách cung cấp một vài thông tin sau nhé ✨",
                    fontSize = 14.sp,
                    color = NotionTextSecondary,
                    lineHeight = 21.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.height(32.dp))

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(700, delayMillis = 200)) + scaleIn(tween(450, delayMillis = 200))
        ) {
            Button(
                onClick = onStartClick,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NotionGreenText),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Bắt đầu lên mục tiêu", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun AiDesigningSplashScreen(onFinished: () -> Unit) {
    val statusSteps = listOf(
        "Chờ tí nhé, mình đang thiết kế bảng chi tiêu riêng cho bạn...",
        "Đang tách khoản cố định & quỹ sinh hoạt hằng ngày...",
        "Đang tính hạn mức an toàn mỗi ngày...",
        "Xong rồi! Vào quản lý ví tiền thôi ✨"
    )
    var statusIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        for (i in 1 until statusSteps.size) {
            delay(950L)
            statusIndex = i
        }
        delay(800L)
        onFinished()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "anime_worker")
    val bounceY by infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(animation = tween(600, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
        label = "bounce"
    )
    val handOffset by infiniteTransition.animateFloat(
        initialValue = -8f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(animation = tween(260, easing = LinearEasing), repeatMode = RepeatMode.Reverse),
        label = "typing"
    )
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(animation = tween(3200, easing = LinearEasing), repeatMode = RepeatMode.Restart),
        label = "orbit"
    )

    Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Canvas(modifier = Modifier.size(210.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f + bounceY

                drawCircle(color = NotionGreenBg, radius = 84.dp.toPx(), center = Offset(cx, size.height / 2f))
                for (k in 0 until 4) {
                    val rad = Math.toRadians((orbitAngle + k * 90.0))
                    val px = cx + cos(rad).toFloat() * 88.dp.toPx()
                    val py = (size.height / 2f) + sin(rad).toFloat() * 88.dp.toPx()
                    drawCircle(color = if (k % 2 == 0) NotionGreenText else NotionBlueText, radius = 5.dp.toPx(), center = Offset(px, py))
                }

                drawCircle(color = Color(0xFF2B2D42), radius = 42.dp.toPx(), center = Offset(cx, cy - 18.dp.toPx()))
                drawCircle(color = Color(0xFFFFE5D9), radius = 32.dp.toPx(), center = Offset(cx, cy - 12.dp.toPx()))

                val bangs = Path().apply {
                    moveTo(cx - 32.dp.toPx(), cy - 18.dp.toPx())
                    quadraticTo(cx - 14.dp.toPx(), cy - 46.dp.toPx(), cx, cy - 22.dp.toPx())
                    quadraticTo(cx + 14.dp.toPx(), cy - 46.dp.toPx(), cx + 32.dp.toPx(), cy - 18.dp.toPx())
                    close()
                }
                drawPath(bangs, color = Color(0xFF2B2D42))

                drawCircle(color = Color(0xFF1D3557), radius = 4.2.dp.toPx(), center = Offset(cx - 11.dp.toPx(), cy - 10.dp.toPx()))
                drawCircle(color = Color(0xFF1D3557), radius = 4.2.dp.toPx(), center = Offset(cx + 11.dp.toPx(), cy - 10.dp.toPx()))
                drawCircle(color = Color.White, radius = 1.6.dp.toPx(), center = Offset(cx - 12.dp.toPx(), cy - 11.5.dp.toPx()))
                drawCircle(color = Color.White, radius = 1.6.dp.toPx(), center = Offset(cx + 10.dp.toPx(), cy - 11.5.dp.toPx()))

                drawCircle(color = Color(0xFFFF99AC), radius = 3.8.dp.toPx(), center = Offset(cx - 19.dp.toPx(), cy - 3.dp.toPx()))
                drawCircle(color = Color(0xFFFF99AC), radius = 3.8.dp.toPx(), center = Offset(cx + 19.dp.toPx(), cy - 3.dp.toPx()))
                drawArc(
                    color = Color(0xFF37352F),
                    startAngle = 20f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(cx - 6.dp.toPx(), cy - 5.dp.toPx()),
                    size = Size(12.dp.toPx(), 8.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx())
                )

                drawRoundRect(
                    color = Color(0xFF37352F),
                    topLeft = Offset(cx - 40.dp.toPx(), cy + 16.dp.toPx()),
                    size = Size(80.dp.toPx(), 44.dp.toPx()),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )
                drawCircle(color = NotionGreenBg, radius = 8.dp.toPx(), center = Offset(cx, cy + 38.dp.toPx()))

                drawCircle(color = Color(0xFFFFE5D9), radius = 6.5.dp.toPx(), center = Offset(cx - 22.dp.toPx(), cy + 22.dp.toPx() + handOffset))
                drawCircle(color = Color(0xFFFFE5D9), radius = 6.5.dp.toPx(), center = Offset(cx + 22.dp.toPx(), cy + 22.dp.toPx() - handOffset))
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = statusSteps[statusIndex],
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = NotionTextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { (statusIndex + 1) / statusSteps.size.toFloat() },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = NotionGreenText,
                trackColor = NotionBg
            )
        }
    }
}