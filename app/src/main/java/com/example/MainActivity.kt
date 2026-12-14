package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ai.GeminiAiAdvisorRepository
import com.example.data.local.ExpenseEntity
import com.example.data.model.EntryType
import com.example.data.repository.BudgetRepository
import com.example.ui.BudgetViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.components.AddEditExpenseSheet
import com.example.ui.components.BudgetSettingsSheet
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.theme.LedgerWiseTheme
import com.example.util.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

const val ROUTE_OVERVIEW = "overview"
const val ROUTE_CHARTS = "charts"
const val ROUTE_LEDGER = "ledger"
const val ROUTE_REPORTS = "reports"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_TABS = listOf(
    NavTab(ROUTE_OVERVIEW, R.string.nav_overview, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    NavTab(ROUTE_CHARTS, R.string.nav_charts, Icons.Rounded.AutoGraph, Icons.Outlined.AutoGraph),
    NavTab(ROUTE_LEDGER, R.string.nav_ledger, Icons.AutoMirrored.Rounded.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
    NavTab(ROUTE_REPORTS, R.string.nav_reports, Icons.Rounded.PictureAsPdf, Icons.Outlined.PictureAsPdf)
)

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}.distinctUntilChanged { old, new -> old?.uid == new?.uid }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            LedgerWiseTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val auth = remember { Firebase.auth }
    val currentUser by remember(auth) { auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            val budgetViewModel: BudgetViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = FirebaseFirestore.getInstance(
                            app.getString(R.string.firestore_database_id)
                        )
                        BudgetViewModel(
                            repository = BudgetRepository(db),
                            aiAdvisor = GeminiAiAdvisorRepository(),
                            currentUserId = user.uid
                        )
                    }
                }
            )
            LedgerWiseApp(viewModel = budgetViewModel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerWiseApp(
    viewModel: BudgetViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_OVERVIEW
    val snackbarHostState = remember { SnackbarHostState() }

    var showExpenseSheet by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var initialSheetEntryType by remember { mutableStateOf(EntryType.EXPENSE) }
    var showBudgetSheet by remember { mutableStateOf(false) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let { viewModel.exportPdfToUri(context, it) }
    }

    val saveDocxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        )
    ) { uri ->
        uri?.let { viewModel.exportDocxToUri(context, it) }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { signOut(credentialManager, scope) },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = stringResource(R.string.cd_sign_out),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.primary
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        NAV_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val label = stringResource(tab.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentRoute != ROUTE_REPORTS) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            editingExpense = null
                            initialSheetEntryType = EntryType.EXPENSE
                            showExpenseSheet = true
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_add_expense)
                            )
                        },
                        text = { Text("Add Entry") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("add_expense_fab")
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        NAV_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_OVERVIEW
                    ) {
                        composable(ROUTE_OVERVIEW) {
                            OverviewScreen(
                                uiState = uiState,
                                onPreviousMonth = viewModel::previousMonth,
                                onNextMonth = viewModel::nextMonth,
                                onEditBudget = { showBudgetSheet = true },
                                onAddIncome = {
                                    editingExpense = null
                                    initialSheetEntryType = EntryType.INCOME
                                    showExpenseSheet = true
                                },
                                onAddExpense = {
                                    editingExpense = null
                                    initialSheetEntryType = EntryType.EXPENSE
                                    showExpenseSheet = true
                                },
                                onEditExpense = { exp ->
                                    editingExpense = exp
                                    initialSheetEntryType = exp.resolvedEntryType
                                    showExpenseSheet = true
                                },
                                onDeleteExpense = viewModel::deleteExpense,
                                onLoadSampleMonth = viewModel::loadSampleMonthData,
                                onRefreshInsights = viewModel::generateGeminiCoaching,
                                onNavigateToCharts = { navigateTo(ROUTE_CHARTS) },
                                onNavigateToLedger = { navigateTo(ROUTE_LEDGER) },
                                onNavigateToReports = { navigateTo(ROUTE_REPORTS) }
                            )
                        }
                        composable(ROUTE_CHARTS) {
                            AnalyticsScreen(
                                uiState = uiState,
                                onPreviousMonth = viewModel::previousMonth,
                                onNextMonth = viewModel::nextMonth,
                                onEditBudget = { showBudgetSheet = true }
                            )
                        }
                        composable(ROUTE_LEDGER) {
                            LedgerScreen(
                                uiState = uiState,
                                onPreviousMonth = viewModel::previousMonth,
                                onNextMonth = viewModel::nextMonth,
                                onEditBudget = { showBudgetSheet = true },
                                onEditExpense = { exp ->
                                    editingExpense = exp
                                    initialSheetEntryType = exp.resolvedEntryType
                                    showExpenseSheet = true
                                },
                                onDeleteExpense = viewModel::deleteExpense
                            )
                        }
                        composable(ROUTE_REPORTS) {
                            ReportsScreen(
                                uiState = uiState,
                                onPreviousMonth = viewModel::previousMonth,
                                onNextMonth = viewModel::nextMonth,
                                onEditBudget = { showBudgetSheet = true },
                                onUpdateOptions = viewModel::updateReportOptions,
                                onPrintPdf = { viewModel.printPdf(context) },
                                onSavePdf = {
                                    savePdfLauncher.launch("LedgerWise_${uiState.selectedMonth.storageKey}.pdf")
                                },
                                onSharePdf = { viewModel.sharePdf(context) },
                                onPrintDocx = { viewModel.printDocx(context) },
                                onSaveDocx = {
                                    saveDocxLauncher.launch("LedgerWise_${uiState.selectedMonth.storageKey}.docx")
                                },
                                onShareDocx = { viewModel.shareDocx(context) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showExpenseSheet) {
        AddEditExpenseSheet(
            selectedMonth = uiState.selectedMonth,
            editingExpense = editingExpense,
            initialEntryType = initialSheetEntryType,
            onDismiss = {
                showExpenseSheet = false
                editingExpense = null
            },
            onSave = { id, title, amount, entryType, categoryName, dateMillis, notes, isRecurring ->
                viewModel.saveExpense(
                    id = id,
                    title = title,
                    amount = amount,
                    entryType = entryType,
                    categoryName = categoryName,
                    dateMillis = dateMillis,
                    notes = notes,
                    recurring = isRecurring
                )
                showExpenseSheet = false
                editingExpense = null
            }
        )
    }

    if (showBudgetSheet) {
        BudgetSettingsSheet(
            monthKey = uiState.selectedMonth,
            currentBaseBudget = uiState.metrics.baseBudget,
            totalIncome = uiState.metrics.totalIncome,
            breakdowns = uiState.metrics.categoryBreakdowns,
            onDismiss = { showBudgetSheet = false },
            onSave = { totalBudget, limits ->
                viewModel.saveBudgetAndLimits(totalBudget, limits)
                showBudgetSheet = false
            }
        )
    }
}
