package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.data.repository.FinanceRepository
import com.example.platform.LocalPlatformServices
import com.example.platform.PlatformServices
import com.example.sync.AuthUser
import com.example.ui.components.rememberKeyboardDismisser
import com.example.ui.screens.AddEditTransactionSheet
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BudgetScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.FinanceViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

@Composable
fun SoChiTieuApp(
    repository: FinanceRepository,
    platformServices: PlatformServices,
    snackbarMessages: Flow<String> = emptyFlow()
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessages) {
        snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    CompositionLocalProvider(LocalPlatformServices provides platformServices) {
        MyApplicationTheme {
            AppNavigation(
                repository = repository,
                platformServices = platformServices,
                snackbarHostState = snackbarHostState
            )
        }
    }
}

@Composable
fun AppNavigation(
    repository: FinanceRepository,
    platformServices: PlatformServices,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    val currentUser by platformServices.authGateway.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = platformServices.authGateway.currentUser)
    var fallbackAuthUser by remember { mutableStateOf<AuthUser?>(null) }
    val dismissKeyboard = rememberKeyboardDismisser()

    LaunchedEffect(currentUser) {
        if (currentUser != null) {
            fallbackAuthUser = null
        }
    }

    val user = currentUser ?: fallbackAuthUser
    LaunchedEffect(user) {
        if (user == null) {
            dismissKeyboard()
        }
    }

    if (user == null) {
        Box(modifier = Modifier.fillMaxSize()) {
            AuthScreen(
                onAuthSuccess = {
                    fallbackAuthUser = platformServices.authGateway.currentUser
                }
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.BottomCenter)
                    .navigationBarsPadding()
            )
        }
    } else {
        key(user.uid) {
            val viewModel: FinanceViewModel = viewModel(
                key = user.uid,
                factory = FinanceViewModel.Factory(
                    repository = repository,
                    platformServices = platformServices,
                    currentUserId = user.uid
                )
            )
            MainAppContainer(
                viewModel = viewModel,
                snackbarHostState = snackbarHostState,
                onAfterSignOut = { fallbackAuthUser = null }
            )
        }
    }
}

@Composable
fun MainAppContainer(
    viewModel: FinanceViewModel,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onAfterSignOut: () -> Unit = {}
) {
    val platformServices = LocalPlatformServices.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dismissKeyboard = rememberKeyboardDismisser()

    LaunchedEffect(uiState.isAppLocked) {
        if (uiState.isAppLocked) {
            dismissKeyboard()
        }
    }

    var showAddSheet by remember { mutableStateOf(false) }
    var transactionToEdit by remember { mutableStateOf<TransactionEntity?>(null) }
    var presetType by remember { mutableStateOf(TransactionType.EXPENSE) }

    val handleSignOut: () -> Unit = {
        scope.launch {
            viewModel.detachCloudListeners()
            platformServices.authGateway.signOut()
            onAfterSignOut()
        }
    }

    if (uiState.isAppLocked) {
        LockScreen(
            isBiometricEnabled = uiState.isBiometricEnabled,
            onVerifyPin = { pin -> viewModel.verifyPin(pin) },
            onUnlocked = { viewModel.unlockApp() }
        )
    } else {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                Column {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        thickness = 0.8.dp
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp,
                        modifier = Modifier.testTag("main_bottom_nav")
                    ) {
                        val tabs = listOf(
                            Triple(0, "Trang chủ", Pair(Icons.Default.Home, Icons.Outlined.Home)),
                            Triple(1, "Thống kê", Pair(Icons.Default.PieChart, Icons.Outlined.PieChart)),
                            Triple(2, "Ngân sách", Pair(Icons.Default.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet)),
                            Triple(3, "Cài đặt", Pair(Icons.Default.Settings, Icons.Outlined.Settings))
                        )

                        tabs.forEach { (index, title, icons) ->
                            val isSelected = uiState.activeTab == index
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = {
                                    dismissKeyboard()
                                    viewModel.setActiveTab(index)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) icons.first else icons.second,
                                        contentDescription = title
                                    )
                                },
                                label = {
                                    Text(
                                        text = title,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EmeraldPrimary,
                                    selectedTextColor = EmeraldPrimary,
                                    indicatorColor = EmeraldPrimary.copy(alpha = 0.14f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                ),
                                modifier = Modifier.testTag("nav_tab_$index")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        dismissKeyboard()
                        transactionToEdit = null
                        presetType = TransactionType.EXPENSE
                        showAddSheet = true
                    },
                    containerColor = EmeraldPrimary,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(18.dp),
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 6.dp,
                        pressedElevation = 10.dp
                    ),
                    modifier = Modifier.testTag("main_add_fab")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Thêm giao dịch",
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (uiState.activeTab) {
                    0 -> HomeScreen(
                        uiState = uiState,
                        onAddTransactionClick = { type ->
                            transactionToEdit = null
                            presetType = type
                            showAddSheet = true
                        },
                        onTransactionClick = { tx ->
                            transactionToEdit = tx
                            showAddSheet = true
                        },
                        onNavigateToAnalytics = { viewModel.setActiveTab(1) },
                        onNavigateToBudgets = { viewModel.setActiveTab(2) },
                        onSyncClick = { viewModel.triggerCloudSync() },
                        onSignOutClick = handleSignOut,
                        viewModel = viewModel
                    )

                    1 -> AnalyticsScreen(
                        uiState = uiState,
                        viewModel = viewModel,
                        onTransactionClick = { tx ->
                            transactionToEdit = tx
                            showAddSheet = true
                        }
                    )

                    2 -> BudgetScreen(
                        uiState = uiState,
                        viewModel = viewModel
                    )

                    3 -> SettingsScreen(
                        uiState = uiState,
                        viewModel = viewModel,
                        onSignOut = handleSignOut
                    )
                }
            }
        }

        if (showAddSheet) {
            AddEditTransactionSheet(
                initialTransaction = transactionToEdit,
                defaultType = presetType,
                activeLedgerName = uiState.activeLedger.name,
                categories = uiState.categories,
                onDismiss = {
                    showAddSheet = false
                    transactionToEdit = null
                },
                onSave = { id, type, amount, categoryId, categoryName, categoryIcon, categoryColor, date, note, wallet, invoiceUri ->
                    viewModel.addOrUpdateTransaction(
                        id = id,
                        type = type,
                        amount = amount,
                        categoryId = categoryId,
                        categoryName = categoryName,
                        categoryIcon = categoryIcon,
                        categoryColor = categoryColor,
                        date = date,
                        note = note,
                        wallet = wallet,
                        invoiceUri = invoiceUri
                    )
                    showAddSheet = false
                    transactionToEdit = null
                },
                onDelete = { id ->
                    viewModel.deleteTransaction(id)
                    showAddSheet = false
                    transactionToEdit = null
                }
            )
        }
    }
}
