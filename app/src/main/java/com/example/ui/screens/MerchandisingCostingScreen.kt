package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.domain.CostingCalculation
import com.example.domain.CostingInput
import com.example.domain.CurrencyCode
import com.example.domain.ErpCalculators
import com.example.domain.FabricConsumptionInput
import com.example.domain.FabricConsumptionResult
import com.example.domain.ReportExporter
import com.example.ui.theme.Crimson100
import com.example.ui.theme.Crimson600
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MerchandisingCostingScreen(
    orders: List<OrderEntity>,
    tnaMilestones: List<TnaMilestoneEntity>,
    costings: List<CostingEntity>,
    fabricConsumptions: List<FabricConsumptionEntity>,
    buyers: List<BuyerEntity>,
    suppliers: List<SupplierEntity>,
    settings: PlatformSettingsEntity,
    selectedSubTab: Int = 0,
    onSelectSubTab: (Int) -> Unit = {},
    onCreateOrder: (String, String, String, FactoryType, Int, Double, Int, String) -> Unit,
    onUpdateOrderStatus: (OrderEntity, OrderStatus) -> Unit,
    onToggleOrderApproval: (OrderEntity, String) -> Unit,
    onDeleteOrder: (Long) -> Unit,
    onToggleTna: (TnaMilestoneEntity) -> Unit,
    onSaveCosting: (String, String, CostingInput, CostingCalculation) -> Unit,
    onSaveFabricConsumption: (String, String, FactoryType, String, FabricConsumptionInput, FabricConsumptionResult) -> Unit,
    onDeleteFabricConsumption: (Long) -> Unit,
    onSaveBuyer: (String, String, String, String) -> Unit,
    onDeleteBuyer: (Long) -> Unit,
    onSaveSupplier: (String, String, String, Int) -> Unit
) {
    val subTab = selectedSubTab.coerceIn(0, 3)
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = subTab, edgePadding = 12.dp) {
            Tab(selected = subTab == 0, onClick = { onSelectSubTab(0) }, text = { Text("Orders & T&A") })
            Tab(selected = subTab == 1, onClick = { onSelectSubTab(1) }, text = { Text("Consumption") }, modifier = Modifier.testTag("tab_fabric_consumption"))
            Tab(selected = subTab == 2, onClick = { onSelectSubTab(2) }, text = { Text("Costing") }, modifier = Modifier.testTag("tab_costing"))
            Tab(selected = subTab == 3, onClick = { onSelectSubTab(3) }, text = { Text("Partners") })
        }

        when (subTab) {
            0 -> OrdersTnaTab(
                orders = orders,
                tnaMilestones = tnaMilestones,
                buyers = buyers,
                onCreateOrder = onCreateOrder,
                onUpdateOrderStatus = onUpdateOrderStatus,
                onToggleOrderApproval = onToggleOrderApproval,
                onDeleteOrder = onDeleteOrder,
                onToggleTna = onToggleTna,
                onExportCsv = {
                    ReportExporter.shareCsvReport(
                        context = context,
                        fileName = "merchai_orders.csv",
                        headers = listOf("PO Number", "Style", "Buyer", "Type", "Qty", "Unit Price USD", "Status"),
                        rows = orders.map { listOf(it.poNumber, it.styleName, it.buyerName, it.garmentType, "${it.quantity}", "${it.unitPriceUsd}", it.status) }
                    )
                }
            )
            1 -> FabricConsumptionTab(
                consumptions = fabricConsumptions,
                onSaveConsumption = onSaveFabricConsumption,
                onDeleteConsumption = onDeleteFabricConsumption,
                onExportCsv = {
                    ReportExporter.shareCsvReport(
                        context = context,
                        fileName = "merchai_fabric_consumption.csv",
                        headers = listOf("PO", "Style", "Type", "Fabric", "Qty", "Gross/Pc", "Per Dozen", "Unit", "Total Req", "Total Cost USD"),
                        rows = fabricConsumptions.map {
                            listOf(
                                it.poNumber, it.styleName, it.garmentType, it.fabricType,
                                "${it.orderQty}", "${it.grossPerPiece}", "${it.consumptionPerDozen}",
                                it.unitLabel, "${it.totalFabricRequired}", "${it.totalFabricCostUsd}"
                            )
                        }
                    )
                }
            )
            2 -> CostingCalculatorTab(
                costings = costings,
                settings = settings,
                onSaveCosting = onSaveCosting,
                onExportCsv = {
                    ReportExporter.shareCsvReport(
                        context = context,
                        fileName = "merchai_costings.csv",
                        headers = listOf("PO", "Style", "Currency", "Qty", "Cost/Pc", "Profit/Pc", "FOB/Pc", "Total Cost"),
                        rows = costings.map { listOf(it.poNumber, it.styleName, it.currency, "${it.quantity}", "${it.costPerPiece}", "${it.profitPerPiece}", "${it.fobPerPiece}", "${it.totalCost}") }
                    )
                }
            )
            3 -> PartnersTab(
                buyers = buyers,
                suppliers = suppliers,
                onSaveBuyer = onSaveBuyer,
                onDeleteBuyer = onDeleteBuyer,
                onSaveSupplier = onSaveSupplier
            )
        }
    }
}

@Composable
private fun OrdersTnaTab(
    orders: List<OrderEntity>,
    tnaMilestones: List<TnaMilestoneEntity>,
    buyers: List<BuyerEntity>,
    onCreateOrder: (String, String, String, FactoryType, Int, Double, Int, String) -> Unit,
    onUpdateOrderStatus: (OrderEntity, OrderStatus) -> Unit,
    onToggleOrderApproval: (OrderEntity, String) -> Unit,
    onDeleteOrder: (Long) -> Unit,
    onToggleTna: (TnaMilestoneEntity) -> Unit,
    onExportCsv: () -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var statusFilter by remember { mutableStateOf("ALL") }
    var expandedOrderId by remember { mutableStateOf<Long?>(null) }

    val filtered = remember(orders, statusFilter) {
        if (statusFilter == "ALL") orders else orders.filter { it.status == statusFilter }
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Orders & T&A Calendar",
                subtitle = "${orders.size} active buyer POs",
                action = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = onExportCsv) {
                            Icon(Icons.Default.Download, contentDescription = "Export Orders CSV")
                        }
                        FilledTonalButton(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.testTag("add_order_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New PO")
                        }
                    }
                }
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL", OrderStatus.INQUIRY.name, OrderStatus.IN_PRODUCTION.name, OrderStatus.DELAYED.name).forEach { f ->
                    FilterChip(
                        selected = statusFilter == f,
                        onClick = { statusFilter = f },
                        label = { Text(if (f == "ALL") "All" else f.replace("_", " ")) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.ShoppingCart,
                    title = "No Orders Found",
                    message = "Tap 'New PO' to register a buyer order and generate T&A milestones."
                )
            }
        } else {
            items(filtered, key = { it.id }) { order ->
                val isDelayed = order.status == OrderStatus.DELAYED.name
                val orderTna = tnaMilestones.filter { it.orderId == order.id }
                ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${order.poNumber} — ${order.styleName}", fontWeight = FontWeight.Bold)
                                Text(
                                    "${order.buyerName} • ${order.quantity} pcs @ $${order.unitPriceUsd} • Ex: ${dateFmt.format(Date(order.exFactoryDateEpochMs))}",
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

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = order.sampleApproved,
                                onClick = { onToggleOrderApproval(order, "sample") },
                                label = { Text("Sample") }
                            )
                            FilterChip(
                                selected = order.fabricApproved,
                                onClick = { onToggleOrderApproval(order, "fabric") },
                                label = { Text("Fabric") }
                            )
                            FilterChip(
                                selected = order.trimsApproved,
                                onClick = { onToggleOrderApproval(order, "trims") },
                                label = { Text("Trims") }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = {
                                    val entries = OrderStatus.entries
                                    val idx = entries.indexOfFirst { it.name == order.status }
                                    val next = entries[(idx + 1) % entries.size]
                                    onUpdateOrderStatus(order, next)
                                }) {
                                    Text("Next Stage")
                                }
                                TextButton(onClick = {
                                    expandedOrderId = if (expandedOrderId == order.id) null else order.id
                                }) {
                                    Text("T&A (${orderTna.count { it.isCompleted }}/${orderTna.size})")
                                }
                            }
                            IconButton(onClick = { onDeleteOrder(order.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Order")
                            }
                        }

                        if (expandedOrderId == order.id) {
                            HorizontalDivider()
                            orderTna.forEach { m ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = m.isCompleted, onCheckedChange = { onToggleTna(m) })
                                        Text(m.milestoneName, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Text(
                                        dateFmt.format(Date(m.dueDateEpochMs)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var po by remember { mutableStateOf("PO-${1000 + orders.size + 1}") }
        var style by remember { mutableStateOf("") }
        var buyer by remember { mutableStateOf(buyers.firstOrNull()?.name ?: "") }
        var type by remember { mutableStateOf(FactoryType.KNIT) }
        var qty by remember { mutableStateOf("5000") }
        var price by remember { mutableStateOf("6.50") }
        var days by remember { mutableStateOf("35") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Buyer Order") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(po, { po = it }, label = { Text("PO Number") }, singleLine = true)
                    OutlinedTextField(style, { style = it }, label = { Text("Style Name") }, singleLine = true)
                    OutlinedTextField(buyer, { buyer = it }, label = { Text("Buyer Name") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(FactoryType.KNIT, FactoryType.WOVEN, FactoryType.SWEATER).forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(qty, { qty = it }, label = { Text("Qty (pcs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(price, { price = it }, label = { Text("FOB ($)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(days, { days = it }, label = { Text("Days to Ex-Factory") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notes") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreateOrder(
                        po,
                        style,
                        buyer,
                        type,
                        qty.toIntOrNull() ?: 0,
                        price.toDoubleOrNull() ?: 0.0,
                        days.toIntOrNull() ?: 30,
                        notes
                    )
                    showCreateDialog = false
                }) { Text("Save Order") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CostingCalculatorTab(
    costings: List<CostingEntity>,
    settings: PlatformSettingsEntity,
    onSaveCosting: (String, String, CostingInput, CostingCalculation) -> Unit,
    onExportCsv: () -> Unit
) {
    var poNumber by remember { mutableStateOf("PO-1001") }
    var styleName by remember { mutableStateOf("Combed Polo 180GSM") }
    var currency by remember { mutableStateOf(CurrencyCode.USD) }
    var quantityText by remember { mutableStateOf("10000") }
    var fabricText by remember { mutableStateOf("2.45") }
    var yarnText by remember { mutableStateOf("0.40") }
    var trimsText by remember { mutableStateOf("0.55") }
    var accessoriesText by remember { mutableStateOf("0.25") }
    var cmText by remember { mutableStateOf("1.15") }
    var washingText by remember { mutableStateOf("0.18") }
    var printingText by remember { mutableStateOf("0.12") }
    var embroideryText by remember { mutableStateOf("0.20") }
    var packingText by remember { mutableStateOf("0.22") }
    var commercialText by remember { mutableStateOf("0.15") }
    var otherText by remember { mutableStateOf("0.08") }
    var marginText by remember { mutableStateOf("12.0") }

    val input = CostingInput(
        fabricCost = fabricText.toDoubleOrNull() ?: 0.0,
        yarnCost = yarnText.toDoubleOrNull() ?: 0.0,
        trimsCost = trimsText.toDoubleOrNull() ?: 0.0,
        accessoriesCost = accessoriesText.toDoubleOrNull() ?: 0.0,
        cmCost = cmText.toDoubleOrNull() ?: 0.0,
        washingCost = washingText.toDoubleOrNull() ?: 0.0,
        printingCost = printingText.toDoubleOrNull() ?: 0.0,
        embroideryCost = embroideryText.toDoubleOrNull() ?: 0.0,
        packingCost = packingText.toDoubleOrNull() ?: 0.0,
        commercialCost = commercialText.toDoubleOrNull() ?: 0.0,
        otherExpenses = otherText.toDoubleOrNull() ?: 0.0,
        profitMarginPct = marginText.toDoubleOrNull() ?: 0.0,
        quantity = quantityText.toIntOrNull() ?: 0,
        currency = currency,
        bdtPerUsd = settings.bdtPerUsd,
        eurPerUsd = settings.eurPerUsd
    )
    val calc = ErpCalculators.calculateCosting(input)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Advanced Garments Costing",
                subtitle = "1 USD = ৳${settings.bdtPerUsd} | €${settings.eurPerUsd}",
                action = {
                    IconButton(onClick = onExportCsv) {
                        Icon(Icons.Default.Download, contentDescription = "Export Costing CSV")
                    }
                }
            )
        }

        item {
            ElevatedCard(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!calc.isValid) {
                        Text(calc.errorMessage ?: "Invalid input", color = MaterialTheme.colorScheme.error)
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("FOB Price / Pc", style = MaterialTheme.typography.labelSmall)
                                Text("${currency.symbol}${calc.fobPerPiece}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Total Batch FOB", style = MaterialTheme.typography.labelSmall)
                                Text("${currency.symbol}${calc.totalFobValue}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Cost/Pc: ${currency.symbol}${calc.costPerPiece}", style = MaterialTheme.typography.bodyMedium)
                            Text("Profit/Pc: ${currency.symbol}${calc.profitPerPiece}", style = MaterialTheme.typography.bodyMedium, color = Emerald600)
                            Text("Total Cost: ${currency.symbol}${calc.totalBatchCost}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CurrencyCode.entries.forEach { c ->
                    FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c.label) })
                }
            }
        }

        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(poNumber, { poNumber = it }, label = { Text("PO #") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(styleName, { styleName = it }, label = { Text("Style") }, modifier = Modifier.weight(1.4f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CostField("Qty (pcs)", quantityText, { quantityText = it }, Modifier.weight(1f))
                        CostField("Margin %", marginText, { marginText = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CostField("Fabric", fabricText, { fabricText = it }, Modifier.weight(1f))
                        CostField("Yarn", yarnText, { yarnText = it }, Modifier.weight(1f))
                        CostField("Trims", trimsText, { trimsText = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CostField("Accessories", accessoriesText, { accessoriesText = it }, Modifier.weight(1f))
                        CostField("CM Cost", cmText, { cmText = it }, Modifier.weight(1f))
                        CostField("Washing", washingText, { washingText = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CostField("Printing", printingText, { printingText = it }, Modifier.weight(1f))
                        CostField("Embroidery", embroideryText, { embroideryText = it }, Modifier.weight(1f))
                        CostField("Packing", packingText, { packingText = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CostField("Commercial", commercialText, { commercialText = it }, Modifier.weight(1f))
                        CostField("Other Exp", otherText, { otherText = it }, Modifier.weight(1f))
                    }
                    Button(
                        onClick = { onSaveCosting(poNumber, styleName, input, calc) },
                        enabled = calc.isValid,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_costing_button")
                    ) {
                        Text("Save Costing Sheet to Database")
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Saved Costing History", subtitle = "${costings.size} costing records")
        }

        items(costings, key = { it.id }) { item ->
            OutlinedCard(shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("${item.poNumber} • ${item.styleName}", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Qty ${item.quantity} • Cost ${item.currency} ${item.costPerPiece}/pc • Margin ${item.profitMarginPct}%",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill("FOB ${item.currency} ${item.fobPerPiece}", Emerald100, Emerald600)
                }
            }
        }
    }
}

@Composable
private fun CostField(label: String, value: String, onValueChange: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier
    )
}

@Composable
private fun FabricConsumptionTab(
    consumptions: List<FabricConsumptionEntity>,
    onSaveConsumption: (String, String, FactoryType, String, FabricConsumptionInput, FabricConsumptionResult) -> Unit,
    onDeleteConsumption: (Long) -> Unit,
    onExportCsv: () -> Unit
) {
    var garmentType by remember { mutableStateOf(FactoryType.KNIT) }
    var poNumber by remember { mutableStateOf("PO-1001") }
    var styleName by remember { mutableStateOf("Combed Polo 180GSM") }
    var fabricType by remember { mutableStateOf("Single Jersey 100% Cotton") }
    var bodyLengthText by remember { mutableStateOf("72") }
    var chestWidthText by remember { mutableStateOf("54") }
    var sleeveLengthText by remember { mutableStateOf("23") }
    var sleeveWidthText by remember { mutableStateOf("20") }
    var allowanceText by remember { mutableStateOf("4") }
    var gsmText by remember { mutableStateOf("180") }
    var fabricWidthText by remember { mutableStateOf("148") }
    var wastageText by remember { mutableStateOf("8") }
    var orderQtyText by remember { mutableStateOf("10000") }
    var fabricPriceText by remember { mutableStateOf("6.80") }

    val isWoven = garmentType == FactoryType.WOVEN
    val input = FabricConsumptionInput(
        isWoven = isWoven,
        bodyLengthCm = bodyLengthText.toDoubleOrNull() ?: 0.0,
        chestWidthCm = chestWidthText.toDoubleOrNull() ?: 0.0,
        sleeveLengthCm = sleeveLengthText.toDoubleOrNull() ?: 0.0,
        sleeveWidthCm = sleeveWidthText.toDoubleOrNull() ?: 0.0,
        allowanceCm = allowanceText.toDoubleOrNull() ?: 0.0,
        gsm = gsmText.toDoubleOrNull() ?: 0.0,
        fabricWidthCm = fabricWidthText.toDoubleOrNull() ?: 0.0,
        wastagePct = wastageText.toDoubleOrNull() ?: 0.0,
        orderQty = orderQtyText.toIntOrNull() ?: 0,
        fabricPricePerUnitUsd = fabricPriceText.toDoubleOrNull() ?: 0.0
    )
    val result = ErpCalculators.calculateFabricConsumption(input)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Fabric Consumption Calculator",
                subtitle = "Knit/Sweater (GSM -> kg) & Woven (Width -> yd)",
                action = {
                    IconButton(onClick = onExportCsv) {
                        Icon(Icons.Default.Download, contentDescription = "Export Consumption CSV")
                    }
                }
            )
        }

        item {
            ElevatedCard(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!result.isValid) {
                        Text(result.errorMessage ?: "Invalid measurements", color = MaterialTheme.colorScheme.error)
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Consumption / Dozen", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    "${result.consumptionPerDozen} ${result.unitLabel}/doz",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Total Fabric Required", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    "${result.totalFabricRequired} ${result.unitLabel}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Net/Pc: ${result.netPerPiece} ${result.unitLabel}", style = MaterialTheme.typography.bodyMedium)
                            Text("Gross/Pc: ${result.grossPerPiece} ${result.unitLabel}", style = MaterialTheme.typography.bodyMedium)
                            Text("Area: ${result.panelAreaM2} m²", style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "Fabric Cost/Pc: $${result.fabricCostPerPieceUsd}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Total Fabric Cost: $${result.totalFabricCostUsd}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Emerald600,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(FactoryType.KNIT, FactoryType.WOVEN, FactoryType.SWEATER).forEach { type ->
                    FilterChip(
                        selected = garmentType == type,
                        onClick = {
                            garmentType = type
                            if (type == FactoryType.WOVEN && fabricType.contains("Jersey", ignoreCase = true)) {
                                fabricType = "100% Cotton Twill"
                                fabricPriceText = "3.40"
                            } else if (type != FactoryType.WOVEN && fabricType.contains("Twill", ignoreCase = true)) {
                                fabricType = "Single Jersey 100% Cotton"
                                fabricPriceText = "6.80"
                            }
                        },
                        label = { Text(type.label) }
                    )
                }
            }
        }

        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = poNumber,
                            onValueChange = { poNumber = it },
                            label = { Text("PO #") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = styleName,
                            onValueChange = { styleName = it },
                            label = { Text("Style") },
                            modifier = Modifier.weight(1.4f),
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = fabricType,
                        onValueChange = { fabricType = it },
                        label = { Text("Fabric Construction") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CostField("Body Len (cm)", bodyLengthText, { bodyLengthText = it }, Modifier.weight(1f))
                        CostField("Chest 1/2 (cm)", chestWidthText, { chestWidthText = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CostField("Sleeve Len (cm)", sleeveLengthText, { sleeveLengthText = it }, Modifier.weight(1f))
                        CostField("Sleeve W (cm)", sleeveWidthText, { sleeveWidthText = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CostField("Allowance (cm)", allowanceText, { allowanceText = it }, Modifier.weight(1f))
                        if (isWoven) {
                            CostField("Width (cm)", fabricWidthText, { fabricWidthText = it }, Modifier.weight(1f))
                        } else {
                            CostField("GSM (g/m²)", gsmText, { gsmText = it }, Modifier.weight(1f))
                        }
                        CostField("Wastage %", wastageText, { wastageText = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CostField("Order Qty", orderQtyText, { orderQtyText = it }, Modifier.weight(1f))
                        CostField(
                            if (isWoven) "Price ($/yd)" else "Price ($/kg)",
                            fabricPriceText,
                            { fabricPriceText = it },
                            Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = { onSaveConsumption(poNumber, styleName, garmentType, fabricType, input, result) },
                        enabled = result.isValid,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_consumption_button")
                    ) {
                        Text("Save Fabric Consumption to Database")
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Saved Consumption Bookings",
                subtitle = "${consumptions.size} saved fabric calculations"
            )
        }

        if (consumptions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Straighten,
                    title = "No Consumption Records",
                    message = "Calculate garment fabric consumption above and save it to your workspace."
                )
            }
        } else {
            items(consumptions, key = { it.id }) { item ->
                OutlinedCard(shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${item.poNumber} • ${item.styleName}", fontWeight = FontWeight.SemiBold)
                            Text(
                                "${item.garmentType} • ${item.fabricType}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "${item.consumptionPerDozen} ${item.unitLabel}/doz • Total ${item.totalFabricRequired} ${item.unitLabel} ($${item.totalFabricCostUsd})",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusPill("${item.grossPerPiece} ${item.unitLabel}/pc", Emerald100, Emerald600)
                            IconButton(onClick = { onDeleteConsumption(item.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Consumption")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PartnersTab(
    buyers: List<BuyerEntity>,
    suppliers: List<SupplierEntity>,
    onSaveBuyer: (String, String, String, String) -> Unit,
    onDeleteBuyer: (Long) -> Unit,
    onSaveSupplier: (String, String, String, Int) -> Unit
) {
    var showBuyerDialog by remember { mutableStateOf(false) }
    var showSupplierDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Buyers",
                subtitle = "${buyers.size} registered apparel buyers",
                action = {
                    FilledTonalButton(onClick = { showBuyerDialog = true }) { Text("+ Buyer") }
                }
            )
        }
        items(buyers, key = { "b_${it.id}" }) { b ->
            OutlinedCard(shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(b.name, fontWeight = FontWeight.SemiBold)
                        Text("${b.country} • ${b.paymentTerms} • ${b.contactEmail}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onDeleteBuyer(b.id) }) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Buyer")
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Suppliers",
                subtitle = "${suppliers.size} fabric, yarn & trims vendors",
                action = {
                    FilledTonalButton(onClick = { showSupplierDialog = true }) { Text("+ Supplier") }
                }
            )
        }
        items(suppliers, key = { "s_${it.id}" }) { s ->
            OutlinedCard(shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(s.name, fontWeight = FontWeight.SemiBold)
                        Text("${s.category} • Lead ${s.leadTimeDays} days • ${s.contactEmail}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showBuyerDialog) {
        var name by remember { mutableStateOf("") }
        var country by remember { mutableStateOf("Germany") }
        var email by remember { mutableStateOf("") }
        var terms by remember { mutableStateOf("LC 60 Days") }
        AlertDialog(
            onDismissRequest = { showBuyerDialog = false },
            title = { Text("Add Buyer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Buyer Name") })
                    OutlinedTextField(country, { country = it }, label = { Text("Country") })
                    OutlinedTextField(email, { email = it }, label = { Text("Contact Email") })
                    OutlinedTextField(terms, { terms = it }, label = { Text("Payment Terms") })
                }
            },
            confirmButton = {
                Button(onClick = { onSaveBuyer(name, country, email, terms); showBuyerDialog = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showBuyerDialog = false }) { Text("Cancel") } }
        )
    }

    if (showSupplierDialog) {
        var name by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf("FABRIC") }
        var email by remember { mutableStateOf("") }
        var lead by remember { mutableStateOf("14") }
        AlertDialog(
            onDismissRequest = { showSupplierDialog = false },
            title = { Text("Add Supplier") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Supplier Name") })
                    OutlinedTextField(cat, { cat = it }, label = { Text("Category (FABRIC/YARN/TRIMS)") })
                    OutlinedTextField(email, { email = it }, label = { Text("Email") })
                    OutlinedTextField(lead, { lead = it }, label = { Text("Lead Time (days)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            },
            confirmButton = {
                Button(onClick = { onSaveSupplier(name, cat, email, lead.toIntOrNull() ?: 10); showSupplierDialog = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSupplierDialog = false }) { Text("Cancel") } }
        )
    }
}
