package com.example.expensetracker

import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    uiState: ExpenseUiState,
    onOpenAddDialog: () -> Unit,
    onNavigateToJars: () -> Unit,
    onNavigateToAssistant: () -> Unit = {},
    onDeleteTransaction: (TransactionItem) -> Unit,
    onUpdateJarTarget: (JarItem, Double) -> Unit = { _, _ -> },
    onTransferSurplusToSaving: (Double, String) -> Unit = { _, _ -> },
    onRolloverSurplus: (Double) -> Unit = {},
    onUpdateUserProfile: (String, String, String, String, String, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onChangePassword: (String) -> Unit = {},
    onToggleLoginState: (Boolean, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val formatter = remember { NumberFormat.getNumberInstance(Locale("vi", "VN")) }
    val timeFormatter = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    val isTet = uiState.config.tetThemeActive
    val primaryColor = if (isTet) TetRedPrimary else MbPrimaryBlue
    val accentColor = if (isTet) TetGoldAccent else MbAmberAccent
    val cardSurfaceColor = if (isTet) TetCardTint.copy(alpha = 0.96f) else CardWhite.copy(alpha = 0.96f)
    val cardBorderColor = if (isTet) Color(0xFFFFCDD2) else BorderSoft

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isTet) {
        while (isTet) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    var hideBalance by remember { mutableStateOf(true) }
    var expandAllRecent by remember { mutableStateOf(false) }
    var selectedJarFilter by remember { mutableStateOf<String?>(null) }

    var showProfileMenuDialog by remember { mutableStateOf(false) }
    var showAccountAuthDialog by remember { mutableStateOf(false) }
    var showAssistantPopup by remember { mutableStateOf(false) }
    var showSurplusActionDialog by remember { mutableStateOf(false) }
    var editingSavingJar by remember { mutableStateOf<JarItem?>(null) }

    val cal = remember { Calendar.getInstance() }
    val curMonth = cal.get(Calendar.MONTH) + 1
    val curYear = cal.get(Calendar.YEAR)
    val remainingDays = (cal.getActualMaximum(Calendar.DAY_OF_MONTH) - cal.get(Calendar.DAY_OF_MONTH)).coerceAtLeast(1)

    val expenseJars = uiState.jars
        .filter { it.groupType == "EXPENSE" || it.groupType == "FIXED" }
        .distinctBy { it.name.trim().lowercase() }
        .sortedBy { if (it.groupType == "FIXED" || it.name.contains("trọ", true)) 1 else 0 }

    val savingJars = uiState.jars
        .filter { it.groupType == "SAVING" }
        .distinctBy { it.name.trim().lowercase() }

    val pagerState = rememberPagerState(pageCount = { expenseJars.size.coerceAtLeast(1) })

    val allMonthTxs = uiState.transactions.filter { tx ->
        val c = Calendar.getInstance().apply { timeInMillis = tx.date }
        (c.get(Calendar.MONTH) + 1) == curMonth && c.get(Calendar.YEAR) == curYear
    }

    val filteredTxs = allMonthTxs.filter { tx ->
        selectedJarFilter == null || tx.category.equals(selectedJarFilter, ignoreCase = true)
    }

    val fixedRentPaid = uiState.fixedPaidAmount
    val monthIncome = allMonthTxs.filter { it.type == "INCOME" }.sumOf { it.amount }
    val monthVariableExpense = allMonthTxs.filter { it.type == "EXPENSE" }.sumOf { it.amount }
    val monthLivingBalance = monthIncome - monthVariableExpense - fixedRentPaid

    val todayStartMillis = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
        }.timeInMillis
    }

    if (!uiState.config.loggedIn) {
        var emailInput by remember { mutableStateOf(uiState.config.accountEmail) }
        var passInput by remember { mutableStateOf("") }
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                color = CardWhite,
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 6.dp
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Đăng nhập", fontWeight = FontWeight.Bold, fontSize = 24.sp, color = primaryColor)
                    OutlinedTextField(value = emailInput, onValueChange = { emailInput = it }, label = { Text("Gmail tài khoản") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = passInput, onValueChange = { passInput = it }, label = { Text("Mật khẩu") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (passInput == uiState.config.accountPassword || passInput == "123456") {
                                onToggleLoginState(true, emailInput)
                            } else {
                                Toast.makeText(context, "Sai mật khẩu (mặc định: 123456)", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Đăng nhập", fontWeight = FontWeight.Bold) }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. HEADER: BỎ CHỮ GÓC TRÊN TRÁI + TÊN NGƯỜI DÙNG NẰM DƯỚI AVATAR + THẺ TỔNG SỐ DƯ
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = Color.White.copy(alpha = 0.9f),
                            shape = CircleShape,
                            shadowElevation = 2.dp,
                            modifier = Modifier.size(36.dp).clickable { onNavigateToAssistant() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = "Trợ lý AI", tint = primaryColor, modifier = Modifier.size(19.dp))
                            }
                        }

                        val alert = uiState.activeAlert
                        Surface(
                            color = Color.White.copy(alpha = 0.9f),
                            shape = CircleShape,
                            shadowElevation = 2.dp,
                            modifier = Modifier.size(36.dp).clickable { showAssistantPopup = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                BadgedBox(
                                    badge = {
                                        if (alert != null) {
                                            Badge(containerColor = if (alert.isWarning) MoneyRed else MoneyGreen)
                                        }
                                    }
                                ) {
                                    Icon(Icons.Rounded.NotificationsNone, contentDescription = "Thông báo", tint = TextMain, modifier = Modifier.size(20.dp))
                                }
                            }
                        }

                        Surface(
                            color = Color.White.copy(alpha = 0.9f),
                            shape = CircleShape,
                            shadowElevation = 2.dp,
                            modifier = Modifier.size(36.dp).clickable { showProfileMenuDialog = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Menu, contentDescription = "Menu", tint = TextMain, modifier = Modifier.size(20.dp))
                            }
                        }

                        Surface(
                            color = Color.White.copy(alpha = 0.9f),
                            shape = CircleShape,
                            shadowElevation = 2.dp,
                            modifier = Modifier.size(36.dp).clickable { showAccountAuthDialog = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Logout, contentDescription = "Tài khoản & Đăng xuất", tint = MoneyRed, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Cột Avatar + Tên người dùng nằm ngay dưới Avatar (thay cho Chiến thần giữ ví)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { showProfileMenuDialog = true }
                    ) {
                        val uploadedBmp = remember(uiState.config.avatarBase64) { base64ToBitmap(uiState.config.avatarBase64) }
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                .background(CardWhite)
                                .border(2.5.dp, accentColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (uploadedBmp != null) {
                                Image(
                                    bitmap = uploadedBmp.asImageBitmap(),
                                    contentDescription = "Avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(uiState.config.avatarEmoji, fontSize = 30.sp)
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Surface(
                            color = primaryColor,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = uiState.config.userName,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp).widthIn(max = 76.dp)
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1f),
                        color = cardSurfaceColor,
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 3.dp,
                        border = BorderStroke(1.dp, cardBorderColor)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Tổng số dư VND  ›", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                                IconButton(onClick = { hideBalance = !hideBalance }, modifier = Modifier.size(26.dp)) {
                                    Icon(
                                        if (hideBalance) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Ẩn/Hiện",
                                        tint = primaryColor,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(4.dp))

                            Text(
                                if (hideBalance) "*** *** VND" else "${formatter.format(monthLivingBalance)} VND",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TextMain
                            )

                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = cardBorderColor)
                            Spacer(Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val bannerCaption = if (isTet) {
                                    "⏳ ${formatTet2027Countdown(nowMillis)}"
                                } else {
                                    "✦ ${uiState.config.userMotto}"
                                }
                                Text(
                                    bannerCaption,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isTet) TetRedPrimary else accentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = if (isTet) TetBadgeBg else MbLimeBadge,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        "ĐÃ TRỪ ${formatter.format((fixedRentPaid / 1000).toLong())}K TRỌ",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isTet) TetBadgeText else MbLimeText,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. KHUNG CHỨA MUA SẮM, ĂN UỐNG, TIỀN TRỌ NHỎ GỌN + DẤU TÍCH XANH NHỎ CHO TIỀN TRỌ
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = cardSurfaceColor,
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, cardBorderColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(expenseJars, key = { _, jar -> jar.name }) { index, jar ->
                            val isFixedDone = jar.groupType == "FIXED" || jar.name.contains("trọ", true)
                            val isSelected = selectedJarFilter.equals(jar.name, ignoreCase = true)
                            val (emojiCode, _) = getCategoryEmojiAndColor(jar.name, isTet)

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(58.dp)
                                    .alpha(if (isFixedDone && !isSelected) 0.50f else 1f)
                                    .clickable {
                                        selectedJarFilter = if (isSelected) null else jar.name
                                        scope.launch { pagerState.animateScrollToPage(index) }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    Surface(
                                        color = if (isSelected) accentColor.copy(alpha = 0.2f) else PageBg,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) accentColor else cardBorderColor),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (emojiCode == "BANH_CHUNG") {
                                                BanhChungIcon(modifier = Modifier.size(26.dp))
                                            } else {
                                                Text(emojiCode, fontSize = 18.sp)
                                            }
                                        }
                                    }
                                    // Dấu tích xanh nhỏ tinh tế thay chữ XONG thô cứng
                                    if (isFixedDone) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(MoneyGreen)
                                                .border(1.dp, Color.White, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Check, contentDescription = "Đã thanh toán", tint = Color.White, modifier = Modifier.size(10.dp))
                                        }
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    jar.name,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isSelected) primaryColor else TextMain,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(6.dp))

                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(primaryColor)
                            .clickable { onOpenAddDialog() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Ghi chép", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // 3. THẺ PHÂN TRANG TỪNG HŨ CHI TIÊU TRONG NGÀY
        if (expenseJars.isNotEmpty()) {
            item {
                HorizontalPager(
                    state = pagerState,
                    pageSpacing = 12.dp
                ) { pageIndex ->
                    val jar = expenseJars[pageIndex]
                    val isFixedDone = jar.groupType == "FIXED" || jar.name.contains("trọ", true)

                    val allocated = allMonthTxs.filter { it.type == "INCOME" && it.category.equals(jar.name, true) }.sumOf { it.amount }
                    val jarLimit = if (allocated > 0) allocated else jar.targetAmount.coerceAtLeast(1.0)
                    val jarMonthSpent = if (isFixedDone) jarLimit else allMonthTxs.filter { it.type == "EXPENSE" && it.category.equals(jar.name, true) }.sumOf { it.amount }
                    val jarTodaySpent = allMonthTxs.filter { it.type == "EXPENSE" && it.category.equals(jar.name, true) && it.date >= todayStartMillis }.sumOf { it.amount }

                    val remainingMoney = (jarLimit - jarMonthSpent).coerceAtLeast(0.0)
                    val dailySafe = (remainingMoney / remainingDays).toLong()
                    val spentRatio = (jarMonthSpent / jarLimit).toFloat().coerceIn(0f, 1f)

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (isFixedDone) 0.6f else 1f),
                        color = cardSurfaceColor,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, cardBorderColor)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    StickerIconBadge(category = jar.name, isTetTheme = isTet, size = 38.dp, fontSizeSp = 19)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            jar.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = TextMain,
                                            textDecoration = if (isFixedDone) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                        Text(
                                            if (isFixedDone) "✓ Đã thanh toán đầu tháng" else "Còn $remainingDays ngày",
                                            fontSize = 11.sp,
                                            color = if (isFixedDone) MoneyGreen else accentColor,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(if (isFixedDone) "Đã trừ" else "Còn dư", fontSize = 10.sp, color = TextSub)
                                    Text(
                                        "${formatter.format(if (isFixedDone) jarLimit.toLong() else remainingMoney.toLong())} đ",
                                        fontSize = 14.sp,
                                        color = if (isFixedDone) TextSub else MoneyGreen,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { spentRatio },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                color = if (isFixedDone) Color.LightGray else accentColor,
                                trackColor = PageBg
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    if (isFixedDone) "Khoản cố định" else "Hôm nay tiêu: ${formatter.format(jarTodaySpent.toLong())} đ",
                                    fontSize = 11.sp,
                                    color = TextMain
                                )
                                if (!isFixedDone) {
                                    Text("Định mức: ~${formatter.format(dailySafe)} đ/ngày", fontSize = 11.sp, color = primaryColor, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. HŨ DƯ & CÁC HŨ TIẾT KIỆM
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item(key = "surplus_default_jar") {
                    HoverScaleGoldCard(
                        borderColor = accentColor,
                        surfaceColor = cardSurfaceColor,
                        onClick = { showSurplusActionDialog = true },
                        modifier = Modifier.width(148.dp).height(126.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                StickerIconBadge(category = "Hũ Dư", isTetTheme = isTet, size = 34.dp, fontSizeSp = 17)
                                Surface(color = if (isTet) TetBadgeBg else MbGoldBottom, shape = RoundedCornerShape(8.dp)) {
                                    Text("Tự động", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accentColor, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                            Column {
                                Text("Hũ Dư", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextMain)
                                Text("${formatter.format(uiState.unspentSurplus.toLong())} đ", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = MoneyGreen)
                            }
                            Text("Chạm để rút / cộng dồn", fontSize = 10.sp, color = TextSub, maxLines = 1)
                        }
                    }
                }

                items(savingJars, key = { it.name }) { jar ->
                    val saved = uiState.transactions.filter { it.type == "INCOME" && it.category.equals(jar.name, true) }.sumOf { it.amount }
                    val ratio = if (jar.targetAmount > 0) (saved / jar.targetAmount).toFloat().coerceIn(0f, 1f) else 0f

                    HoverScaleGoldCard(
                        borderColor = accentColor,
                        surfaceColor = cardSurfaceColor,
                        onClick = { editingSavingJar = jar },
                        modifier = Modifier.width(148.dp).height(126.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                StickerIconBadge(category = jar.name, isTetTheme = isTet, size = 34.dp, fontSizeSp = 17)
                                Text("${(ratio * 100).toInt()}%", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = primaryColor)
                            }
                            Column {
                                Text(jar.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextMain, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${formatter.format((saved / 1000).toLong())}k / ${formatter.format((jar.targetAmount / 1000).toLong())}k", fontSize = 11.sp, color = TextSub)
                            }
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = primaryColor,
                                trackColor = PageBg
                            )
                        }
                    }
                }
            }
        }

        // 5. GIAO DỊCH GẦN ĐÂY
        item {
            val visibleTxs = if (expandAllRecent) filteredTxs else filteredTxs.take(4)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = cardSurfaceColor,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, cardBorderColor)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (selectedJarFilter != null) "Giao dịch: $selectedJarFilter" else "Giao dịch gần đây",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextMain
                        )
                        if (filteredTxs.size > 4) {
                            Text(
                                text = if (expandAllRecent) "Thu gọn" else "Xem tất cả (${filteredTxs.size})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryColor,
                                modifier = Modifier.clickable { expandAllRecent = !expandAllRecent }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))

                    if (visibleTxs.isEmpty()) {
                        Text("Chưa có giao dịch nào.", fontSize = 12.sp, color = TextSub)
                    } else {
                        visibleTxs.forEachIndexed { idx, tx ->
                            val isExpense = tx.type == "EXPENSE"
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StickerIconBadge(category = tx.category, isTetTheme = isTet, size = 34.dp, fontSizeSp = 16)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextMain, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${tx.category} • ${timeFormatter.format(Date(tx.date))}", fontSize = 10.sp, color = TextSub)
                                }
                                Text(
                                    "${if (isExpense) "-" else "+"}${formatter.format(tx.amount)} đ",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (isExpense) MoneyRed else MoneyGreen
                                )
                                IconButton(onClick = { onDeleteTransaction(tx) }, modifier = Modifier.size(26.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xóa", tint = Color.LightGray, modifier = Modifier.size(16.dp))
                                }
                            }
                            if (idx < visibleTxs.lastIndex) HorizontalDivider(color = cardBorderColor)
                        }
                    }
                }
            }
        }
    }

    // POP-UP MENU 3 GẠCH: TÙY CHỈNH HỒ SƠ & THEME TẾT
    if (showProfileMenuDialog) {
        var nameInput by remember { mutableStateOf(uiState.config.userName) }
        var mottoInput by remember { mutableStateOf(uiState.config.userMotto) }
        var selectedAvatar by remember { mutableStateOf(uiState.config.avatarEmoji) }
        var uploadedBase64 by remember { mutableStateOf(uiState.config.avatarBase64) }
        var tetThemeSwitch by remember { mutableStateOf(uiState.config.tetThemeActive) }

        val avatarChoices = listOf("🦊", "🐱", "🐰", "🐼", "🐻", "🦁", "🧧", "🐉")
        val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                uploadedBase64 = bitmapToBase64(bmp)
            }
        }

        AlertDialog(
            onDismissRequest = { showProfileMenuDialog = false },
            containerColor = CardWhite,
            title = { Text("Tùy chỉnh Giao diện & Hồ sơ", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Surface(color = if (tetThemeSwitch) TetBadgeBg else MbGoldBottom, shape = RoundedCornerShape(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("🧧 Theme Tết Đinh Mùi 2027", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextMain)
                                    Text("Pháo hoa, nền Tết & đồng hồ đếm ngược", fontSize = 11.sp, color = TextSub)
                                }
                                Switch(
                                    checked = tetThemeSwitch,
                                    onCheckedChange = { checked ->
                                        tetThemeSwitch = checked
                                        onUpdateUserProfile(nameInput, uiState.config.userTierBadge, mottoInput, selectedAvatar, uploadedBase64, checked)
                                    }
                                )
                            }
                        }
                    }

                    item {
                        OutlinedButton(
                            onClick = { avatarPicker.launch("image/*") },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tải ảnh Avatar từ thư viện", fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(avatarChoices) { emoji ->
                                val isIconActive = selectedAvatar == emoji && uploadedBase64.isBlank()
                                Surface(
                                    color = if (isIconActive) MbGoldTop else PageBg,
                                    shape = CircleShape,
                                    border = BorderStroke(1.5.dp, if (isIconActive) MbAmberAccent else BorderSoft),
                                    modifier = Modifier.size(38.dp).clickable {
                                        selectedAvatar = emoji
                                        uploadedBase64 = ""
                                    }
                                ) {
                                    Box(contentAlignment = Alignment.Center) { Text(emoji, fontSize = 19.sp) }
                                }
                            }
                        }
                    }

                    item {
                        OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, label = { Text("Tên của bạn (hiện dưới Avatar)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = mottoInput,
                            onValueChange = { mottoInput = it },
                            enabled = !tetThemeSwitch,
                            label = { Text(if (tetThemeSwitch) "Đang chạy đồng hồ Tết 2027" else "Dòng chữ tùy chỉnh") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateUserProfile(nameInput, uiState.config.userTierBadge, mottoInput, selectedAvatar, uploadedBase64, tetThemeSwitch)
                        showProfileMenuDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor)
                ) { Text("Lưu thay đổi") }
            },
            dismissButton = { TextButton(onClick = { showProfileMenuDialog = false }) { Text("Đóng", color = TextSub) } }
        )
    }

    if (showAccountAuthDialog) {
        var emailInput by remember { mutableStateOf(uiState.config.accountEmail) }
        var newPassInput by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAccountAuthDialog = false },
            containerColor = CardWhite,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ManageAccounts, contentDescription = null, tint = primaryColor)
                    Spacer(Modifier.width(8.dp))
                    Text("Quản lý Tài khoản", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = emailInput, onValueChange = { emailInput = it }, label = { Text("Gmail đăng nhập") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newPassInput, onValueChange = { newPassInput = it }, label = { Text("Mật khẩu mới (bỏ trống nếu giữ cũ)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (emailInput.isNotBlank()) onToggleLoginState(true, emailInput.trim())
                            if (newPassInput.length >= 4) onChangePassword(newPassInput)
                            Toast.makeText(context, "Đã cập nhật thông tin tài khoản!", Toast.LENGTH_SHORT).show()
                            showAccountAuthDialog = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = primaryColor)
                    ) { Text("Lưu Gmail & Mật khẩu") }

                    HorizontalDivider(color = BorderSoft)

                    OutlinedButton(
                        onClick = {
                            showAccountAuthDialog = false
                            onToggleLoginState(false, emailInput.trim())
                        },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, MoneyRed)
                    ) {
                        Icon(Icons.Rounded.Logout, contentDescription = null, tint = MoneyRed, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Đăng xuất khỏi tài khoản", color = MoneyRed, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showAccountAuthDialog = false }) { Text("Đóng", color = TextSub) } }
        )
    }

    if (showAssistantPopup && uiState.activeAlert != null) {
        val alert = uiState.activeAlert
        AlertDialog(
            onDismissRequest = { showAssistantPopup = false },
            containerColor = CardWhite,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (alert.isWarning) "⚠️" else "🎉", fontSize = 20.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(alert.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if (alert.isWarning) MoneyRed else MoneyGreen)
                }
            },
            text = { Text(alert.message, fontSize = 14.sp, color = TextMain) },
            confirmButton = {
                Button(onClick = { showAssistantPopup = false; onNavigateToAssistant() }, colors = ButtonDefaults.buttonColors(containerColor = primaryColor)) {
                    Text("Hỏi Trợ lý")
                }
            },
            dismissButton = { TextButton(onClick = { showAssistantPopup = false }) { Text("Đã hiểu", color = TextSub) } }
        )
    }

    if (showSurplusActionDialog) {
        var actionMode by remember { mutableIntStateOf(0) }
        var selectedTargetJar by remember { mutableStateOf(savingJars.firstOrNull()?.name ?: "Mua PC") }
        var amountDigits by remember { mutableStateOf(uiState.unspentSurplus.toLong().toString()) }

        AlertDialog(
            onDismissRequest = { showSurplusActionDialog = false },
            containerColor = CardWhite,
            title = { Text("💰 Quản lý Hũ Dư (${formatter.format(uiState.unspentSurplus.toLong())} đ)", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = actionMode == 0, onClick = { actionMode = 0 }, label = { Text("Rút vào Tiết kiệm", fontSize = 12.sp) }, modifier = Modifier.weight(1f))
                        FilterChip(selected = actionMode == 1, onClick = { actionMode = 1 }, label = { Text("Cộng dồn tháng sau", fontSize = 12.sp) }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(
                        value = amountDigits,
                        onValueChange = { raw -> amountDigits = raw.filter { it.isDigit() } },
                        label = { Text("Số tiền xử lý") },
                        trailingIcon = { Text("VNĐ", fontSize = 11.sp, color = primaryColor, modifier = Modifier.padding(end = 10.dp)) },
                        visualTransformation = ThousandSeparatorTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (actionMode == 0 && savingJars.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(savingJars) { jar ->
                                FilterChip(selected = selectedTargetJar == jar.name, onClick = { selectedTargetJar = jar.name }, label = { Text("${getCategoryEmojiAndColor(jar.name, isTet).first} ${jar.name}", fontSize = 12.sp) })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountDigits.toDoubleOrNull() ?: 0.0
                        if (amt > 0) {
                            if (actionMode == 0) onTransferSurplusToSaving(amt, selectedTargetJar)
                            else onRolloverSurplus(amt)
                            Toast.makeText(context, "Đã cập nhật Hũ Dư!", Toast.LENGTH_SHORT).show()
                            showSurplusActionDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor)
                ) { Text("Xác nhận") }
            },
            dismissButton = { TextButton(onClick = { showSurplusActionDialog = false }) { Text("Hủy", color = TextSub) } }
        )
    }

    if (editingSavingJar != null) {
        val jar = editingSavingJar!!
        var targetDigits by remember { mutableStateOf(jar.targetAmount.toLong().toString()) }
        AlertDialog(
            onDismissRequest = { editingSavingJar = null },
            containerColor = CardWhite,
            title = { Text("Mục tiêu: ${jar.name}", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = targetDigits,
                    onValueChange = { raw -> targetDigits = raw.filter { it.isDigit() } },
                    label = { Text("Số tiền mục tiêu mong muốn") },
                    trailingIcon = { Text("VNĐ", fontSize = 12.sp, color = primaryColor, modifier = Modifier.padding(end = 12.dp)) },
                    visualTransformation = ThousandSeparatorTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newTarget = targetDigits.toDoubleOrNull() ?: jar.targetAmount
                        if (newTarget > 0) { onUpdateJarTarget(jar, newTarget); editingSavingJar = null }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor)
                ) { Text("Lưu mục tiêu") }
            },
            dismissButton = { TextButton(onClick = { editingSavingJar = null }) { Text("Hủy", color = TextSub) } }
        )
    }
}

@Composable
private fun HoverScaleGoldCard(
    borderColor: Color,
    surfaceColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.6f),
        label = "card_pop"
    )

    Surface(
        modifier = modifier
            .scale(scale)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        color = surfaceColor,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = if (isPressed) 6.dp else 1.dp,
        border = BorderStroke(if (isPressed) 2.dp else 1.2.dp, borderColor)
    ) {
        content()
    }
}