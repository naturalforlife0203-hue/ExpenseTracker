package com.example.expensetracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = NotionColorScheme) {
                ExpenseTrackerRoot()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseTrackerRoot(viewModel: ExpenseViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    // 1. Màn hình Splash Animation nhân vật Anime đang thiết kế bảng cá nhân hóa
    if (viewModel.showSetupSplash) {
        AiDesigningSplashScreen(onFinished = { viewModel.finishSetupSplash() })
        return
    }

    // 2. Nếu chưa thiết lập ban đầu -> Hiển thị luồng Chào mừng & Thiết lập mục tiêu 3 bước
    if (!uiState.config.isOnboarded && !viewModel.localOnboardedOverride) {
        OnboardingWizardScreen(
            onCompleteSetup = { fixMap, expMap, savMap, monthlyIncome, expPct, dailyLimit ->
                viewModel.completeOnboarding(fixMap, expMap, savMap, monthlyIncome, expPct, dailyLimit)
            }
        )
        return
    }

    // 3. Giao diện chính sau khi đã thiết lập xong
    Scaffold(
        containerColor = NotionBg,
        topBar = {
            Column(modifier = Modifier.background(NotionCard)) {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("📒", fontSize = 18.sp)
                            Spacer(Modifier.width(8.dp))
                            Text("Sổ Thu Chi", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = NotionTextPrimary)
                        }
                    },
                    actions = {
                        IconButton(onClick = { showResetConfirm = true }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Thiết lập lại", tint = NotionTextSecondary)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = NotionCard)
                )
                HorizontalDivider(color = NotionBorder, thickness = 1.dp)
            }
        },
        bottomBar = {
            Column(modifier = Modifier.background(NotionCard)) {
                HorizontalDivider(color = NotionBorder, thickness = 1.dp)
                NavigationBar(containerColor = NotionCard, tonalElevation = 0.dp) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Tổng quan") },
                        label = { Text("Tổng quan", fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = NotionTextPrimary,
                            selectedTextColor = NotionTextPrimary,
                            indicatorColor = NotionBg
                        )
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.Send, contentDescription = "Trợ lý") },
                        label = { Text("Trợ lý", fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = NotionTextPrimary,
                            selectedTextColor = NotionTextPrimary,
                            indicatorColor = NotionBg
                        )
                    )
                    Box(modifier = Modifier.padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                        FloatingActionButton(
                            onClick = { showAddDialog = true },
                            containerColor = NotionAccent,
                            contentColor = Color.White,
                            shape = RoundedCornerShape(14.dp),
                            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Thêm")
                        }
                    }
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.AccountBox, contentDescription = "Chia hũ") },
                        label = { Text("Chia hũ", fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = NotionTextPrimary,
                            selectedTextColor = NotionTextPrimary,
                            indicatorColor = NotionBg
                        )
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        icon = { Icon(Icons.Default.DateRange, contentDescription = "Báo cáo") },
                        label = { Text("Báo cáo", fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = NotionTextPrimary,
                            selectedTextColor = NotionTextPrimary,
                            indicatorColor = NotionBg
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            when (selectedTab) {
                0 -> DashboardScreen(
                    uiState = uiState,
                    onDeleteTransaction = { viewModel.deleteTransaction(it.id) },
                    onSweepSurplus = { viewModel.sweepSurplusToReserveJar(it) },
                    onReceiveInstallment = { viewModel.receiveNextInstallment(it) }
                )
                1 -> AssistantChatScreen(
                    viewModel = viewModel,
                    onSavedSuccess = { selectedTab = 1 }
                )
                2 -> JarAllocationScreen(
                    uiState = uiState,
                    onRebalanceJar = { jar, pct -> viewModel.rebalanceJarPercent(jar, pct) },
                    onSaveJar = { id, name, group, target, deadline ->
                        viewModel.addOrEditJar(id, name, group, target, deadline)
                    },
                    onDeleteJar = { viewModel.deleteJar(it) }
                )
                3 -> CalendarReportScreen(uiState = uiState)
            }
        }

        if (showAddDialog) {
            AddTransactionDialog(
                jars = uiState.jars,
                defaultMasterExpPct = uiState.config.expenseMasterPercent,
                onDismiss = { showAddDialog = false },
                onSave = { title, amount, type, category, isMainIncome, customRatio, installments, intervalDays ->
                    viewModel.addTransaction(
                        title = title,
                        amount = amount,
                        type = type,
                        category = category,
                        isMainIncome = isMainIncome,
                        customExpenseRatio = customRatio,
                        installmentsCount = installments,
                        intervalDays = intervalDays
                    )
                    showAddDialog = false
                }
            )
        }

        if (showResetConfirm) {
            AlertDialog(
                onDismissRequest = { showResetConfirm = false },
                containerColor = NotionCard,
                title = { Text("Xóa dữ liệu & Thiết lập lại?", fontWeight = FontWeight.Bold) },
                text = { Text("Toàn bộ giao dịch và hũ hiện tại trên Firebase sẽ được xóa để bắt đầu lại từ màn chào mừng.") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.resetAllToOnboarding()
                            showResetConfirm = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NotionRedText)
                    ) { Text("Xóa & Làm lại") }
                },
                dismissButton = {
                    TextButton(onClick = { showResetConfirm = false }) {
                        Text("Hủy", color = NotionTextSecondary)
                    }
                }
            )
        }
    }
}