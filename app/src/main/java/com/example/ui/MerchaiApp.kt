package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.*
import com.example.ui.theme.MerchaiTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MerchaiApp(viewModel: MerchaiViewModel) {
    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()
    val isAuthSubmitting by viewModel.isAuthSubmitting.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    MerchaiTheme(darkTheme = isDarkTheme) {
        AnimatedContent(
            targetState = session,
            contentKey = {
                when (it) {
                    SessionState.Loading -> "loading"
                    SessionState.SignedOut -> "signed_out"
                    is SessionState.SignedIn -> "signed_in_${it.user.id}"
                }
            },
            transitionSpec = {
                fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(120))
            },
            label = "session_transition",
            modifier = Modifier.fillMaxSize()
        ) { s ->
            when (s) {
                SessionState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                SessionState.SignedOut -> {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets(0, 0, 0, 0)
                    ) { inner ->
                        Box(modifier = Modifier.fillMaxSize().padding(inner)) {
                            AuthScreen(
                                authError = authError,
                                isSubmitting = isAuthSubmitting,
                                onClearError = viewModel::clearAuthError,
                                onSignIn = viewModel::signIn,
                                onDemoSignIn = viewModel::signInDemoWorkspace,
                                onResetPassword = viewModel::resetPassword,
                                onRegisterFactory = viewModel::registerFactory
                            )
                        }
                    }
                }

                is SessionState.SignedIn -> {
                    var selectedTab by rememberSaveable(s.user.id) { mutableIntStateOf(0) }
                    var merchSubTab by rememberSaveable(s.user.id) { mutableIntStateOf(0) }
                    var opsSubTab by rememberSaveable(s.user.id) { mutableIntStateOf(0) }
                    var adminSubTab by rememberSaveable(s.user.id) { mutableIntStateOf(0) }

                    if (selectedTab != 0) {
                        BackHandler { selectedTab = 0 }
                    }

                    val activeFactory by viewModel.activeFactory.collectAsStateWithLifecycle()
                    val orders by viewModel.orders.collectAsStateWithLifecycle()
                    val tna by viewModel.tnaMilestones.collectAsStateWithLifecycle()
                    val costings by viewModel.costings.collectAsStateWithLifecycle()
                    val fabricConsumptions by viewModel.fabricConsumptions.collectAsStateWithLifecycle()
                    val buyers by viewModel.buyers.collectAsStateWithLifecycle()
                    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
                    val prodLogs by viewModel.productionLogs.collectAsStateWithLifecycle()
                    val units by viewModel.units.collectAsStateWithLifecycle()
                    val departments by viewModel.departments.collectAsStateWithLifecycle()
                    val factoryUsers by viewModel.factoryUsers.collectAsStateWithLifecycle()
                    val inventory by viewModel.inventory.collectAsStateWithLifecycle()
                    val movements by viewModel.stockMovements.collectAsStateWithLifecycle()
                    val ieBulletins by viewModel.ieBulletins.collectAsStateWithLifecycle()
                    val quality by viewModel.qualityInspections.collectAsStateWithLifecycle()
                    val commercial by viewModel.commercialDocs.collectAsStateWithLifecycle()
                    val employees by viewModel.employees.collectAsStateWithLifecycle()
                    val finance by viewModel.financeTransactions.collectAsStateWithLifecycle()
                    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
                    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
                    val allFactories by viewModel.allFactories.collectAsStateWithLifecycle()
                    val totalUsers by viewModel.totalUserCount.collectAsStateWithLifecycle()
                    val allAuditLogs by viewModel.allAuditLogs.collectAsStateWithLifecycle()
                    val settings by viewModel.platformSettings.collectAsStateWithLifecycle()
                    val aiState by viewModel.aiState.collectAsStateWithLifecycle()

                    val navItems = listOf(
                        Triple("Dashboard", Icons.Default.Dashboard, "nav_dashboard"),
                        Triple("Merch", Icons.Default.ShoppingBag, "nav_merch"),
                        Triple("Floor", Icons.Default.PrecisionManufacturing, "nav_floor"),
                        Triple("Admin", Icons.Default.AccountBalance, "nav_admin"),
                        Triple("MERCHAI", Icons.Default.AutoAwesome, "nav_ai")
                    )

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 700.dp

                        Scaffold(
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            topBar = {
                                TopAppBar(
                                    title = {
                                        Column {
                                            Text("MERCHAI ERP", fontWeight = FontWeight.Bold)
                                            Text(
                                                activeFactory?.name ?: "Workspace",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    },
                                    actions = {
                                        IconButton(
                                            onClick = viewModel::toggleTheme,
                                            modifier = Modifier.testTag("theme_toggle_button")
                                        ) {
                                            Icon(
                                                if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                                contentDescription = "Toggle Light/Dark Theme"
                                            )
                                        }
                                        IconButton(
                                            onClick = viewModel::signOut,
                                            modifier = Modifier.testTag("signout_button")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out")
                                        }
                                    }
                                )
                            },
                            bottomBar = {
                                if (!useRail) {
                                    NavigationBar {
                                        navItems.forEachIndexed { idx, (label, icon, tag) ->
                                            NavigationBarItem(
                                                selected = selectedTab == idx,
                                                onClick = { selectedTab = idx },
                                                icon = { Icon(icon, contentDescription = label) },
                                                label = { Text(label, maxLines = 1) },
                                                modifier = Modifier.testTag(tag)
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                if (useRail) {
                                    NavigationRail {
                                        navItems.forEachIndexed { idx, (label, icon, tag) ->
                                            NavigationRailItem(
                                                selected = selectedTab == idx,
                                                onClick = { selectedTab = idx },
                                                icon = { Icon(icon, contentDescription = label) },
                                                label = { Text(label) },
                                                modifier = Modifier.testTag(tag)
                                            )
                                        }
                                    }
                                }

                                AnimatedContent(
                                    targetState = selectedTab,
                                    transitionSpec = {
                                        fadeIn(animationSpec = tween(160)) togetherWith fadeOut(animationSpec = tween(120))
                                    },
                                    label = "main_tab_transition",
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                ) { currentTab ->
                                    when (currentTab) {
                                        0 -> DashboardScreen(
                                            factory = activeFactory,
                                            user = s.user,
                                            orders = orders,
                                            productionLogs = prodLogs,
                                            inventory = inventory,
                                            financeTransactions = finance,
                                            notifications = notifications,
                                            onNavigateTab = { targetTab, targetSubTab ->
                                                if (targetSubTab != null) {
                                                    when (targetTab) {
                                                        1 -> merchSubTab = targetSubTab
                                                        2 -> opsSubTab = targetSubTab
                                                        3 -> adminSubTab = targetSubTab
                                                    }
                                                }
                                                selectedTab = targetTab
                                            },
                                            onMarkNotificationsRead = viewModel::markNotificationsRead
                                        )
                                        1 -> MerchandisingCostingScreen(
                                            orders = orders,
                                            tnaMilestones = tna,
                                            costings = costings,
                                            fabricConsumptions = fabricConsumptions,
                                            buyers = buyers,
                                            suppliers = suppliers,
                                            settings = settings,
                                            selectedSubTab = merchSubTab,
                                            onSelectSubTab = { merchSubTab = it },
                                            onCreateOrder = viewModel::createOrder,
                                            onUpdateOrderStatus = viewModel::updateOrderStatus,
                                            onToggleOrderApproval = viewModel::toggleOrderApproval,
                                            onDeleteOrder = viewModel::deleteOrder,
                                            onToggleTna = viewModel::toggleTnaMilestone,
                                            onSaveCosting = viewModel::saveCosting,
                                            onSaveFabricConsumption = viewModel::saveFabricConsumption,
                                            onDeleteFabricConsumption = viewModel::deleteFabricConsumption,
                                            onSaveBuyer = viewModel::saveBuyer,
                                            onDeleteBuyer = viewModel::deleteBuyer,
                                            onSaveSupplier = viewModel::saveSupplier
                                        )
                                        2 -> OperationsScreen(
                                            productionLogs = prodLogs,
                                            units = units,
                                            inventory = inventory,
                                            stockMovements = movements,
                                            ieBulletins = ieBulletins,
                                            qualityInspections = quality,
                                            selectedSubTab = opsSubTab,
                                            onSelectSubTab = { opsSubTab = it },
                                            onSaveProductionLog = viewModel::saveProductionLog,
                                            onSaveInventoryItem = viewModel::saveInventoryItem,
                                            onRecordStockMovement = viewModel::recordStockMovement,
                                            onSaveIeBulletin = viewModel::saveIeBulletin,
                                            onSaveQualityInspection = viewModel::saveQualityInspection
                                        )
                                        3 -> EnterpriseAdminScreen(
                                            currentUser = s.user,
                                            activeFactory = activeFactory,
                                            units = units,
                                            departments = departments,
                                            factoryUsers = factoryUsers,
                                            commercialDocs = commercial,
                                            employees = employees,
                                            financeTransactions = finance,
                                            auditLogs = auditLogs,
                                            allFactories = allFactories,
                                            totalUserCount = totalUsers,
                                            allAuditLogs = allAuditLogs,
                                            settings = settings,
                                            selectedSubTab = adminSubTab,
                                            onSelectSubTab = { adminSubTab = it },
                                            onSaveCommercialDoc = viewModel::saveCommercialDoc,
                                            onAdvancePayment = viewModel::advanceCommercialPayment,
                                            onSaveEmployee = viewModel::saveEmployee,
                                            onCycleAttendance = viewModel::cycleAttendance,
                                            onAddFactoryUser = viewModel::addFactoryUser,
                                            onResetStaffPassword = viewModel::resetStaffPassword,
                                            onSaveFinanceTx = viewModel::saveFinanceTransaction,
                                            onToggleTxSettlement = viewModel::toggleTransactionSettlement,
                                            onAddUnit = viewModel::addProductionUnit,
                                            onAddDepartment = viewModel::addDepartment,
                                            onApproveFactory = viewModel::approveFactory,
                                            onToggleSuspension = viewModel::toggleFactorySuspension,
                                            onSwitchWorkspace = viewModel::switchTenantWorkspace,
                                            onUpdateRates = viewModel::updateExchangeRates
                                        )
                                        4 -> MerchaiAiScreen(
                                            aiState = aiState,
                                            auditLogs = auditLogs,
                                            onAskAi = viewModel::askAiAssistant,
                                            onConfirmAction = viewModel::confirmAiAction
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
