package com.example.expensetracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
            ExpenseTrackerRoot()
        }
    }
}

@Composable
fun ExpenseTrackerRoot(viewModel: ExpenseViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }

    val isTet = uiState.config.tetThemeActive
    val activePrimary = if (isTet) TetRedPrimary else MbPrimaryBlue
    val activeIndicator = if (isTet) TetBadgeBg else MbGoldBottom

    MaterialTheme(colorScheme = getActiveThemeScheme(isTet)) {
        LunarFadeBackgroundWrapper(isTetTheme = isTet) {
            Scaffold(
                containerColor = Color.Transparent,
                bottomBar = {
                    Column(modifier = Modifier.background(CardWhite)) {
                        HorizontalDivider(color = BorderSoft, thickness = 1.dp)
                        NavigationBar(containerColor = CardWhite, tonalElevation = 4.dp) {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = { Icon(Icons.Rounded.SpaceDashboard, contentDescription = "Trang chủ") },
                                label = { Text("Trang chủ", fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = activePrimary,
                                    selectedTextColor = activePrimary,
                                    unselectedIconColor = TextSub,
                                    unselectedTextColor = TextSub,
                                    indicatorColor = activeIndicator
                                )
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = { Icon(Icons.Rounded.Savings, contentDescription = "Hũ tiền") },
                                label = { Text("Hũ tiền", fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = activePrimary,
                                    selectedTextColor = activePrimary,
                                    unselectedIconColor = TextSub,
                                    unselectedTextColor = TextSub,
                                    indicatorColor = activeIndicator
                                )
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                icon = { Icon(Icons.Rounded.BarChart, contentDescription = "Phân tích") },
                                label = { Text("Phân tích", fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = activePrimary,
                                    selectedTextColor = activePrimary,
                                    unselectedIconColor = TextSub,
                                    unselectedTextColor = TextSub,
                                    indicatorColor = activeIndicator
                                )
                            )
                            NavigationBarItem(
                                selected = selectedTab == 3,
                                onClick = { selectedTab = 3 },
                                icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = "Trợ lý") },
                                label = { Text("Trợ lý", fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = activePrimary,
                                    selectedTextColor = activePrimary,
                                    unselectedIconColor = TextSub,
                                    unselectedTextColor = TextSub,
                                    indicatorColor = activeIndicator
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
                            onOpenAddDialog = { showAddDialog = true },
                            onNavigateToJars = { selectedTab = 1 },
                            onNavigateToAssistant = {
                                uiState.activeAlert?.let { viewModel.pushAlertToAssistantChat(it) }
                                selectedTab = 3
                            },
                            onDeleteTransaction = { viewModel.deleteTransaction(it.id) },
                            onUpdateJarTarget = { jar, newTarget ->
                                viewModel.addOrEditJar(jar.id, jar.name, jar.groupType, newTarget, jar.deadlineMillis)
                            },
                            onTransferSurplusToSaving = { amount, targetJar ->
                                viewModel.transferSurplusToSavingJar(amount, targetJar)
                            },
                            onRolloverSurplus = { amount ->
                                viewModel.rolloverSurplusToNextMonth(amount)
                            },
                            onUpdateUserProfile = { name, badge, motto, avatar, base64, tet ->
                                viewModel.updateUserProfile(name, badge, motto, avatar, base64, tet)
                            },
                            onChangePassword = { newPass ->
                                viewModel.changeAccountPassword(newPass)
                            },
                            onToggleLoginState = { loggedIn, email ->
                                viewModel.setLoggedInState(loggedIn, email)
                            }
                        )
                        1 -> JarAllocationScreen(
                            uiState = uiState,
                            onRebalanceJar = { jar, pct -> viewModel.rebalanceJarPercent(jar, pct) },
                            onSaveJar = { id, name, group, target, deadline ->
                                viewModel.addOrEditJar(id, name, group, target, deadline)
                            },
                            onDeleteJar = { viewModel.deleteJar(it) }
                        )
                        2 -> CalendarReportScreen(uiState = uiState)
                        3 -> AssistantChatScreen(
                            viewModel = viewModel,
                            onSavedSuccess = { selectedTab = 0 }
                        )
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
            }
        }
    }
}