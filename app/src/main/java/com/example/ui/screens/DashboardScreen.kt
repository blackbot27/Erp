package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.domain.ErpCalculators
import com.example.ui.theme.*

@Composable
fun DashboardScreen(
    factory: FactoryEntity?,
    user: UserEntity,
    orders: List<OrderEntity>,
    productionLogs: List<ProductionLogEntity>,
    inventory: List<InventoryItemEntity>,
    financeTransactions: List<FinanceTransactionEntity>,
    notifications: List<NotificationEntity>,
    onNavigateTab: (Int, Int?) -> Unit,
    onMarkNotificationsRead: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showNotificationsSheet by remember { mutableStateOf(false) }

    val delayedCount = orders.count { it.status == OrderStatus.DELAYED.name }
    val avgEfficiency = if (productionLogs.isEmpty()) 0.0 else ErpCalculators.round2(productionLogs.map { it.efficiencyPct }.average())
    val lowStockItems = inventory.filter { it.currentStock <= it.reorderLevel }
    val income = financeTransactions.filter { it.txType == FinanceTxType.INCOME.name }.sumOf { it.amountUsd }
    val expense = financeTransactions.filter { it.txType == FinanceTxType.EXPENSE.name }.sumOf { it.amountUsd }
    val netCash = ErpCalculators.round2(income - expense)
    val unreadCount = notifications.count { !it.isRead }

    val filteredOrders = remember(orders, searchQuery) {
        if (searchQuery.isBlank()) orders.take(5)
        else orders.filter {
            it.poNumber.contains(searchQuery, ignoreCase = true) ||
                it.styleName.contains(searchQuery, ignoreCase = true) ||
                it.buyerName.contains(searchQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ElevatedCard(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = Navy900)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = factory?.name ?: "Factory Workspace",
                                style = MaterialTheme.typography.headlineSmall,
                                color = androidx.compose.ui.graphics.Color.White
                            )
                            Text(
                                text = "${factory?.factoryType ?: "GARMENTS"} • ${user.fullName} (${user.role})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Cyan400
                            )
                        }
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge { Text("$unreadCount") }
                                }
                            }
                        ) {
                            IconButton(
                                onClick = { showNotificationsSheet = true },
                                modifier = Modifier.testTag("dashboard_notifications_button")
                            ) {
                                Icon(
                                    Icons.Default.Notifications,
                                    contentDescription = "Notifications",
                                    tint = androidx.compose.ui.graphics.Color.White
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(
                            text = "Type: ${factory?.factoryType ?: "GARMENTS"}",
                            containerColor = Navy700,
                            contentColor = androidx.compose.ui.graphics.Color.White
                        )
                        val factoryStatus = factory?.status ?: FactoryStatus.ACTIVE.name
                        StatusPill(
                            text = factoryStatus.replace("_", " "),
                            containerColor = if (factoryStatus == FactoryStatus.ACTIVE.name) {
                                Emerald600.copy(alpha = 0.25f)
                            } else {
                                Crimson600.copy(alpha = 0.30f)
                            },
                            contentColor = if (factoryStatus == FactoryStatus.ACTIVE.name) Emerald100 else Crimson100
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search POs, styles, buyers...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("dashboard_search_input")
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiCard(
                    title = "ACTIVE ORDERS",
                    value = "${orders.size}",
                    subtitle = "$delayedCount delayed",
                    icon = Icons.Default.ShoppingBag,
                    accentColor = if (delayedCount > 0) Crimson600 else Cyan500,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    title = "AVG EFFICIENCY",
                    value = "$avgEfficiency%",
                    subtitle = "${productionLogs.size} floor logs",
                    icon = Icons.Default.Speed,
                    accentColor = Emerald600,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiCard(
                    title = "LOW STOCK ALERTS",
                    value = "${lowStockItems.size}",
                    subtitle = "${inventory.size} total SKUs",
                    icon = Icons.Default.Inventory2,
                    accentColor = if (lowStockItems.isNotEmpty()) Amber600 else Emerald600,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    title = "NET CASH FLOW",
                    value = "$$netCash",
                    subtitle = "In $$income",
                    icon = Icons.Default.AccountBalanceWallet,
                    accentColor = if (netCash >= 0) Emerald600 else Crimson600,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            ProductionChartCanvas(logs = productionLogs)
        }

        item {
            SectionHeader(
                title = "Quick Module Access",
                subtitle = "Jump directly to factory workflows"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = { onNavigateTab(1, 2) },
                    label = { Text("Costing & POs") },
                    leadingIcon = { Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                AssistChip(
                    onClick = { onNavigateTab(1, 1) },
                    label = { Text("Consumption") },
                    leadingIcon = { Icon(Icons.Default.Straighten, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                AssistChip(
                    onClick = { onNavigateTab(2, 2) },
                    label = { Text("Floor & IE") },
                    leadingIcon = { Icon(Icons.Default.PrecisionManufacturing, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                AssistChip(
                    onClick = { onNavigateTab(3, 1) },
                    label = { Text("HR & Admin") },
                    leadingIcon = { Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                AssistChip(
                    onClick = { onNavigateTab(4, null) },
                    label = { Text("MERCHAI AI") },
                    leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }
        }

        item {
            SectionHeader(
                title = "Order & Shipment Watch",
                subtitle = "Live status from Merchandising DB"
            )
        }

        if (filteredOrders.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.Assignment,
                    title = "No Orders Recorded",
                    message = "Open Merchandising to create your first Buyer Order and auto-generate its T&A calendar."
                )
            }
        } else {
            items(filteredOrders, key = { it.id }) { order ->
                val isDelayed = order.status == OrderStatus.DELAYED.name
                OutlinedCard(
                    onClick = { onNavigateTab(1, 0) },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${order.poNumber} • ${order.styleName}", fontWeight = FontWeight.SemiBold)
                            Text(
                                "${order.buyerName} • ${order.quantity} pcs (${order.garmentType})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            text = order.status.replace("_", " "),
                            containerColor = if (isDelayed) Crimson100 else MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = if (isDelayed) Crimson600 else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        AlertDialog(
            onDismissRequest = { showNotificationsSheet = false },
            title = { Text("Factory Notifications") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (notifications.isEmpty()) {
                        Text("No notifications yet.")
                    } else {
                        notifications.take(8).forEach { n ->
                            Card(shape = RoundedCornerShape(10.dp)) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(n.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                    Text(n.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onMarkNotificationsRead()
                    showNotificationsSheet = false
                }) { Text("Mark All Read") }
            },
            dismissButton = {
                TextButton(onClick = { showNotificationsSheet = false }) { Text("Close") }
            }
        )
    }
}
