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
import com.example.domain.ErpCalculators
import com.example.domain.IeCalculationInput
import com.example.domain.IeCalculationResult
import com.example.domain.ReportExporter
import com.example.ui.theme.*

@Composable
fun OperationsScreen(
    productionLogs: List<ProductionLogEntity>,
    units: List<ProductionUnitEntity>,
    inventory: List<InventoryItemEntity>,
    stockMovements: List<StockMovementEntity>,
    ieBulletins: List<IeBulletinEntity>,
    qualityInspections: List<QualityInspectionEntity>,
    selectedSubTab: Int = 0,
    onSelectSubTab: (Int) -> Unit = {},
    onSaveProductionLog: (String, FactoryType, String, String, String, Int, Int, Int, Double, Double, String) -> Unit,
    onSaveInventoryItem: (String, String, InventoryCategory, String, Double, Double, Double, String, String) -> Unit,
    onRecordStockMovement: (Long, StockMovementType, Double, String, String) -> Unit,
    onSaveIeBulletin: (String, FactoryType, Int, IeCalculationInput, IeCalculationResult) -> Unit,
    onSaveQualityInspection: (String, InspectionStage, String, Int, Int, Int, Int, String, Boolean) -> Unit
) {
    val subTab = selectedSubTab.coerceIn(0, 3)
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = subTab, edgePadding = 12.dp) {
            Tab(selected = subTab == 0, onClick = { onSelectSubTab(0) }, text = { Text("Production") })
            Tab(selected = subTab == 1, onClick = { onSelectSubTab(1) }, text = { Text("Inventory") })
            Tab(selected = subTab == 2, onClick = { onSelectSubTab(2) }, text = { Text("IE Tools") }, modifier = Modifier.testTag("tab_ie"))
            Tab(selected = subTab == 3, onClick = { onSelectSubTab(3) }, text = { Text("Quality AQL") })
        }

        when (subTab) {
            0 -> ProductionTab(
                logs = productionLogs,
                units = units,
                onSaveLog = onSaveProductionLog,
                onExportCsv = {
                    ReportExporter.shareCsvReport(
                        context,
                        "merchai_production.csv",
                        listOf("PO", "Type", "Stage", "Unit", "Line", "Target", "Actual", "Efficiency %"),
                        productionLogs.map { listOf(it.poNumber, it.garmentType, it.workflowStage, it.unitName, it.lineName, "${it.targetQty}", "${it.actualQty}", "${it.efficiencyPct}") }
                    )
                }
            )
            1 -> InventoryTab(
                items = inventory,
                movements = stockMovements,
                onSaveItem = onSaveInventoryItem,
                onRecordMovement = onRecordStockMovement
            )
            2 -> IeSuiteTab(
                bulletins = ieBulletins,
                onSaveBulletin = onSaveIeBulletin
            )
            3 -> QualityTab(
                inspections = qualityInspections,
                onSaveInspection = onSaveQualityInspection
            )
        }
    }
}

@Composable
private fun ProductionTab(
    logs: List<ProductionLogEntity>,
    units: List<ProductionUnitEntity>,
    onSaveLog: (String, FactoryType, String, String, String, Int, Int, Int, Double, Double, String) -> Unit,
    onExportCsv: () -> Unit
) {
    var selectedType by remember { mutableStateOf(FactoryType.KNIT) }
    val workflowStages = remember(selectedType) {
        when (selectedType) {
            FactoryType.KNIT -> listOf("Knitting", "Dyeing", "Cutting", "Sewing", "Finishing", "Packing")
            FactoryType.WOVEN -> listOf("Fabric Relax", "Cutting", "Sewing", "Washing", "Finishing", "Packing")
            FactoryType.SWEATER -> listOf("Knitting", "Linking", "Trimming & Mending", "Washing", "Ironing", "Packing")
            FactoryType.COMBINED -> listOf("Cutting", "Sewing", "Linking", "Finishing", "Packing")
        }
    }
    var stage by remember(workflowStages) { mutableStateOf(workflowStages.first()) }
    var po by remember { mutableStateOf("PO-1001") }
    var unitName by remember { mutableStateOf(units.firstOrNull()?.unitName ?: "Unit 1") }
    var lineName by remember { mutableStateOf("Line 01") }
    var targetText by remember { mutableStateOf("1200") }
    var actualText by remember { mutableStateOf("1050") }
    var opsText by remember { mutableStateOf("28") }
    var minsText by remember { mutableStateOf("480") }
    var smvText by remember { mutableStateOf("8.5") }
    var remarks by remember { mutableStateOf("") }

    val previewIe = ErpCalculators.calculateIeMetrics(
        IeCalculationInput(
            outputPieces = actualText.toIntOrNull() ?: 0,
            smv = smvText.toDoubleOrNull() ?: 0.0,
            operators = opsText.toIntOrNull() ?: 0,
            workingMinutes = minsText.toDoubleOrNull() ?: 0.0,
            targetEfficiencyPct = 70.0
        )
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Floor Production Workflows",
                subtitle = "Knit, Woven & Sweater (with Linking)",
                action = {
                    IconButton(onClick = onExportCsv) {
                        Icon(Icons.Default.Download, contentDescription = "Export Production CSV")
                    }
                }
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(FactoryType.KNIT, FactoryType.WOVEN, FactoryType.SWEATER).forEach { t ->
                    FilterChip(
                        selected = selectedType == t,
                        onClick = { selectedType = t },
                        label = { Text(t.label) }
                    )
                }
            }
        }

        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Stage (${selectedType.label} Workflow)", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        workflowStages.take(4).forEach { st ->
                            FilterChip(selected = stage == st, onClick = { stage = st }, label = { Text(st) })
                        }
                    }
                    if (workflowStages.size > 4) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            workflowStages.drop(4).forEach { st ->
                                FilterChip(selected = stage == st, onClick = { stage = st }, label = { Text(st) })
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(po, { po = it }, label = { Text("PO #") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(unitName, { unitName = it }, label = { Text("Unit") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(lineName, { lineName = it }, label = { Text("Line") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(targetText, { targetText = it }, label = { Text("Target Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(actualText, { actualText = it }, label = { Text("Actual Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(opsText, { opsText = it }, label = { Text("Operators") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(minsText, { minsText = it }, label = { Text("Work Mins") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(smvText, { smvText = it }, label = { Text("SMV") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(remarks, { remarks = it }, label = { Text("Shift Remarks") }, modifier = Modifier.fillMaxWidth())

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (previewIe.isValid) "Calculated Efficiency: ${previewIe.efficiencyPct}%" else previewIe.errorMessage.orEmpty(),
                            fontWeight = FontWeight.SemiBold,
                            color = if (previewIe.isValid) Emerald600 else Crimson600
                        )
                        Button(onClick = {
                            onSaveLog(
                                po,
                                selectedType,
                                stage,
                                unitName,
                                lineName,
                                targetText.toIntOrNull() ?: 0,
                                actualText.toIntOrNull() ?: 0,
                                opsText.toIntOrNull() ?: 0,
                                minsText.toDoubleOrNull() ?: 0.0,
                                smvText.toDoubleOrNull() ?: 0.0,
                                remarks
                            )
                        }) {
                            Text("Log Output")
                        }
                    }
                }
            }
        }

        items(logs, key = { it.id }) { log ->
            OutlinedCard(shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${log.poNumber} • ${log.garmentType} (${log.workflowStage})", fontWeight = FontWeight.SemiBold)
                        Text("${log.unitName} / ${log.lineName} • ${log.actualQty}/${log.targetQty} pcs", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(
                        "${log.efficiencyPct}%",
                        if (log.efficiencyPct >= 65.0) Emerald100 else Amber100,
                        if (log.efficiencyPct >= 65.0) Emerald600 else Amber600
                    )
                }
            }
        }
    }
}

@Composable
private fun InventoryTab(
    items: List<InventoryItemEntity>,
    movements: List<StockMovementEntity>,
    onSaveItem: (String, String, InventoryCategory, String, Double, Double, Double, String, String) -> Unit,
    onRecordMovement: (Long, StockMovementType, Double, String, String) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var activeMoveItem by remember { mutableStateOf<InventoryItemEntity?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Inventory & Store Management",
                subtitle = "${items.count { it.currentStock <= it.reorderLevel }} low-stock alerts",
                action = {
                    FilledTonalButton(onClick = { showAddDialog = true }) { Text("+ Add SKU") }
                }
            )
        }

        if (items.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Warehouse,
                    title = "Store Inventory Empty",
                    message = "Add Fabric, Yarn, Trims, or Accessories SKUs to track stock receiving, issuing, and alerts."
                )
            }
        } else {
            items(items, key = { it.id }) { item ->
                val isLow = item.currentStock <= item.reorderLevel
                ElevatedCard(shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${item.sku} • ${item.name}", fontWeight = FontWeight.SemiBold)
                                Text("${item.category} • ${item.warehouseLocation} • $${item.unitCostUsd}/${item.unitOfMeasure}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill(
                                "${item.currentStock} ${item.unitOfMeasure}",
                                if (isLow) Crimson100 else Emerald100,
                                if (isLow) Crimson600 else Emerald600
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (isLow) "LOW STOCK (Reorder <= ${item.reorderLevel})" else "Reorder at ${item.reorderLevel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isLow) Crimson600 else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(onClick = { activeMoveItem = item }) {
                                Text("Receive / Issue / Transfer")
                            }
                        }
                    }
                }
            }
        }

        if (movements.isNotEmpty()) {
            item { SectionHeader(title = "Recent Stock Movements") }
            items(movements.take(10), key = { "mv_${it.id}" }) { m ->
                Text(
                    "• [${m.movementType}] ${m.itemName}: ${m.quantityDelta} -> ${m.targetLocation} (${m.referenceNote})",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }

    if (showAddDialog) {
        var sku by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf(InventoryCategory.FABRIC) }
        var uom by remember { mutableStateOf("kg") }
        var stock by remember { mutableStateOf("500") }
        var reorder by remember { mutableStateOf("150") }
        var cost by remember { mutableStateOf("5.00") }
        var loc by remember { mutableStateOf("Store A") }
        var sup by remember { mutableStateOf("Local Mill") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("New Inventory SKU") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(sku, { sku = it }, label = { Text("SKU Code") })
                    OutlinedTextField(name, { name = it }, label = { Text("Item Name") })
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        InventoryCategory.entries.forEach { c ->
                            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c.label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(uom, { uom = it }, label = { Text("UOM") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(stock, { stock = it }, label = { Text("Stock") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(reorder, { reorder = it }, label = { Text("Reorder Lvl") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(cost, { cost = it }, label = { Text("Unit $") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(loc, { loc = it }, label = { Text("Warehouse Location") })
                    OutlinedTextField(sup, { sup = it }, label = { Text("Supplier") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveItem(
                        sku, name, cat, uom,
                        stock.toDoubleOrNull() ?: 0.0,
                        reorder.toDoubleOrNull() ?: 0.0,
                        cost.toDoubleOrNull() ?: 0.0,
                        loc, sup
                    )
                    showAddDialog = false
                }) { Text("Save SKU") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }

    activeMoveItem?.let { item ->
        var type by remember { mutableStateOf(StockMovementType.RECEIVE) }
        var qty by remember { mutableStateOf("100") }
        var targetLoc by remember { mutableStateOf(item.warehouseLocation) }
        var note by remember { mutableStateOf("Floor requisition") }
        AlertDialog(
            onDismissRequest = { activeMoveItem = null },
            title = { Text("Stock Movement: ${item.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        StockMovementType.entries.forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                        }
                    }
                    OutlinedTextField(qty, { qty = it }, label = { Text("Quantity (${item.unitOfMeasure})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(targetLoc, { targetLoc = it }, label = { Text("Store / Location") })
                    OutlinedTextField(note, { note = it }, label = { Text("Reference Note") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onRecordMovement(item.id, type, qty.toDoubleOrNull() ?: 0.0, targetLoc, note)
                    activeMoveItem = null
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { activeMoveItem = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun IeSuiteTab(
    bulletins: List<IeBulletinEntity>,
    onSaveBulletin: (String, FactoryType, Int, IeCalculationInput, IeCalculationResult) -> Unit
) {
    var styleName by remember { mutableStateOf("Crew Neck T-Shirt") }
    var garmentType by remember { mutableStateOf(FactoryType.KNIT) }
    var opCountText by remember { mutableStateOf("12") }
    var outputText by remember { mutableStateOf("1400") }
    var smvText by remember { mutableStateOf("7.2") }
    var opsText by remember { mutableStateOf("30") }
    var minsText by remember { mutableStateOf("480") }
    var targetEffText by remember { mutableStateOf("72") }
    var opSmvText by remember { mutableStateOf("0.85") }

    val input = IeCalculationInput(
        outputPieces = outputText.toIntOrNull() ?: 0,
        smv = smvText.toDoubleOrNull() ?: 0.0,
        operators = opsText.toIntOrNull() ?: 0,
        workingMinutes = minsText.toDoubleOrNull() ?: 0.0,
        targetEfficiencyPct = targetEffText.toDoubleOrNull() ?: 0.0,
        operationSmvForMachine = opSmvText.toDoubleOrNull() ?: 0.0
    )
    val res = ErpCalculators.calculateIeMetrics(input)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Industrial Engineering (IE) Suite",
                subtitle = "Efficiency = (Earned Mins / Available Mins) × 100"
            )
        }

        item {
            ElevatedCard(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!res.isValid) {
                        Text(res.errorMessage ?: "Invalid IE inputs", color = Crimson600)
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Line Efficiency", style = MaterialTheme.typography.labelSmall)
                                Text("${res.efficiencyPct}%", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Shift Target / Hr", style = MaterialTheme.typography.labelSmall)
                                Text("${res.targetOutputPerShift} pcs (${res.targetOutputPerHour}/hr)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Earned: ${res.earnedMinutes} min", style = MaterialTheme.typography.bodyMedium)
                            Text("Avail: ${res.availableMinutes} min", style = MaterialTheme.typography.bodyMedium)
                            Text("Req. Machines: ${res.requiredMachines}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(styleName, { styleName = it }, label = { Text("Style / Operation Bulletin") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(FactoryType.KNIT, FactoryType.WOVEN, FactoryType.SWEATER).forEach { t ->
                            FilterChip(selected = garmentType == t, onClick = { garmentType = t }, label = { Text(t.label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(outputText, { outputText = it }, label = { Text("Actual Output") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(smvText, { smvText = it }, label = { Text("Total SMV") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(opCountText, { opCountText = it }, label = { Text("# Ops") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(0.8f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(opsText, { opsText = it }, label = { Text("Operators") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(minsText, { minsText = it }, label = { Text("Work Mins") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(targetEffText, { targetEffText = it }, label = { Text("Target Eff %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(opSmvText, { opSmvText = it }, label = { Text("Op SMV (Machines)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    Button(
                        onClick = { onSaveBulletin(styleName, garmentType, opCountText.toIntOrNull() ?: 1, input, res) },
                        enabled = res.isValid,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_ie_button")
                    ) {
                        Text("Save Operation Bulletin")
                    }
                }
            }
        }

        items(bulletins, key = { it.id }) { b ->
            OutlinedCard(shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("${b.styleName} (${b.garmentType})", fontWeight = FontWeight.SemiBold)
                        Text("SMV ${b.totalSmv} • ${b.operators} ops • ${b.operationCount} ops • Target ${b.targetOutput} pcs", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill("${b.requiredMachines} m/c", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }
    }
}

@Composable
private fun QualityTab(
    inspections: List<QualityInspectionEntity>,
    onSaveInspection: (String, InspectionStage, String, Int, Int, Int, Int, String, Boolean) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val passCount = inspections.count { it.passed }
            SectionHeader(
                title = "Quality & AQL Inspections",
                subtitle = "$passCount/${inspections.size} passed inspections",
                action = {
                    FilledTonalButton(onClick = { showAdd = true }) { Text("+ Inspection") }
                }
            )
        }

        if (inspections.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Verified,
                    title = "No QA Records Yet",
                    message = "Log Fabric, Cutting, Inline, Endline, or Final AQL inspections to track defect rates."
                )
            }
        } else {
            items(inspections, key = { it.id }) { q ->
                val rate = ErpCalculators.calculateDefectRatePct(q.sampleSize, q.defectiveQty)
                OutlinedCard(shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${q.poNumber} • ${q.stage} (${q.aqlLevel})", fontWeight = FontWeight.SemiBold)
                            Text("Sample ${q.sampleSize} • Defects ${q.defectiveQty} ($rate%) • ${q.defectCategory}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(
                            if (q.passed) "PASS" else "FAIL",
                            if (q.passed) Emerald100 else Crimson100,
                            if (q.passed) Emerald600 else Crimson600
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        var po by remember { mutableStateOf("PO-1001") }
        var stage by remember { mutableStateOf(InspectionStage.INLINE) }
        var aql by remember { mutableStateOf("AQL 2.5") }
        var sample by remember { mutableStateOf("200") }
        var crit by remember { mutableStateOf("0") }
        var maj by remember { mutableStateOf("2") }
        var min by remember { mutableStateOf("1") }
        var cat by remember { mutableStateOf("Open Seam / Skip Stitch") }
        var passed by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Record QA Inspection") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(po, { po = it }, label = { Text("PO Number") })
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        InspectionStage.entries.take(3).forEach { s ->
                            FilterChip(selected = stage == s, onClick = { stage = s }, label = { Text(s.name) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        InspectionStage.entries.drop(3).forEach { s ->
                            FilterChip(selected = stage == s, onClick = { stage = s }, label = { Text(s.name) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(aql, { aql = it }, label = { Text("AQL") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(sample, { sample = it }, label = { Text("Sample Size") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(crit, { crit = it }, label = { Text("Crit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(maj, { maj = it }, label = { Text("Maj") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(min, { min = it }, label = { Text("Min") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(cat, { cat = it }, label = { Text("Primary Defect") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = passed, onCheckedChange = { passed = it })
                        Spacer(Modifier.width(8.dp))
                        Text(if (passed) "Result: PASSED" else "Result: FAILED")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveInspection(
                        po, stage, aql,
                        sample.toIntOrNull() ?: 0,
                        crit.toIntOrNull() ?: 0,
                        maj.toIntOrNull() ?: 0,
                        min.toIntOrNull() ?: 0,
                        cat, passed
                    )
                    showAdd = false
                }) { Text("Save QA") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}
