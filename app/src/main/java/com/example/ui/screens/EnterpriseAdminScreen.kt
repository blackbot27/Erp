package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.domain.ErpCalculators
import com.example.domain.ReportExporter
import com.example.ui.theme.*

@Composable
fun EnterpriseAdminScreen(
    currentUser: UserEntity,
    activeFactory: FactoryEntity?,
    units: List<ProductionUnitEntity>,
    departments: List<DepartmentEntity>,
    factoryUsers: List<UserEntity>,
    commercialDocs: List<CommercialDocEntity>,
    employees: List<EmployeeEntity>,
    financeTransactions: List<FinanceTransactionEntity>,
    auditLogs: List<AuditLogEntity>,
    allFactories: List<FactoryEntity>,
    totalUserCount: Int,
    allAuditLogs: List<AuditLogEntity>,
    settings: PlatformSettingsEntity,
    selectedSubTab: Int = 0,
    onSelectSubTab: (Int) -> Unit = {},
    onSaveCommercialDoc: (String, CommercialDocType, String, String, Double) -> Unit,
    onAdvancePayment: (CommercialDocEntity) -> Unit,
    onSaveEmployee: (String, String, String, String, UserRole, Double, Double, Double) -> Unit,
    onCycleAttendance: (EmployeeEntity) -> Unit,
    onAddFactoryUser: (String, String, String, UserRole, (Result<Unit>) -> Unit) -> Unit,
    onResetStaffPassword: (Long, String, (Result<Unit>) -> Unit) -> Unit,
    onSaveFinanceTx: (FinanceTxType, String, String, String, Double, Boolean) -> Unit,
    onToggleTxSettlement: (FinanceTransactionEntity) -> Unit,
    onAddUnit: (String, FactoryType, Int, Int) -> Unit,
    onAddDepartment: (String, String, Int) -> Unit,
    onApproveFactory: (Long) -> Unit,
    onToggleSuspension: (Long) -> Unit,
    onSwitchWorkspace: (Long) -> Unit,
    onUpdateRates: (Double, Double) -> Unit
) {
    val isSuperAdmin = currentUser.role == UserRole.SUPER_ADMIN.name
    val maxTab = if (isSuperAdmin) 4 else 3
    val subTab = selectedSubTab.coerceIn(0, maxTab)
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = subTab, edgePadding = 12.dp) {
            Tab(selected = subTab == 0, onClick = { onSelectSubTab(0) }, text = { Text("Commercial") })
            Tab(selected = subTab == 1, onClick = { onSelectSubTab(1) }, text = { Text("HR & Payroll") }, modifier = Modifier.testTag("tab_hr_payroll"))
            Tab(selected = subTab == 2, onClick = { onSelectSubTab(2) }, text = { Text("Accounts") })
            Tab(selected = subTab == 3, onClick = { onSelectSubTab(3) }, text = { Text("Factory") })
            if (isSuperAdmin) {
                Tab(selected = subTab == 4, onClick = { onSelectSubTab(4) }, text = { Text("Super Admin") }, modifier = Modifier.testTag("tab_super_admin"))
            }
        }

        when (subTab) {
            0 -> CommercialTab(commercialDocs, onSaveCommercialDoc, onAdvancePayment)
            1 -> HrPayrollTab(employees, factoryUsers, onSaveEmployee, onCycleAttendance, onAddFactoryUser, onResetStaffPassword)
            2 -> FinanceTab(
                transactions = financeTransactions,
                onSaveTx = onSaveFinanceTx,
                onToggleSettlement = onToggleTxSettlement,
                onExportCsv = {
                    ReportExporter.shareCsvReport(
                        context,
                        "merchai_finance.csv",
                        listOf("Type", "Category", "Ref", "Amount USD", "Status", "Description"),
                        financeTransactions.map { listOf(it.txType, it.category, it.referenceCode, "${it.amountUsd}", it.status, it.description) }
                    )
                }
            )
            3 -> FactoryWorkspaceTab(activeFactory, units, departments, auditLogs, onAddUnit, onAddDepartment)
            4 -> if (isSuperAdmin) {
                SuperAdminTab(
                    allFactories = allFactories,
                    activeFactoryId = activeFactory?.id ?: -1L,
                    totalUserCount = totalUserCount,
                    allAuditLogs = allAuditLogs,
                    settings = settings,
                    onApproveFactory = onApproveFactory,
                    onToggleSuspension = onToggleSuspension,
                    onSwitchWorkspace = onSwitchWorkspace,
                    onUpdateRates = onUpdateRates
                )
            }
        }
    }
}

@Composable
private fun CommercialTab(
    docs: List<CommercialDocEntity>,
    onSaveDoc: (String, CommercialDocType, String, String, Double) -> Unit,
    onAdvancePayment: (CommercialDocEntity) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Commercial & Export Docs",
                subtitle = "LC, EXP, Invoices, Packing Lists & B/L",
                action = { FilledTonalButton(onClick = { showAdd = true }) { Text("+ Document") } }
            )
        }
        if (docs.isEmpty()) {
            item { EmptyStateCard(Icons.Default.Description, "No Commercial Documents", "Add LC, EXP, Commercial Invoice, or Packing List records.") }
        } else {
            items(docs, key = { it.id }) { doc ->
                ElevatedCard(shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${doc.docNumber} • ${doc.docType}", fontWeight = FontWeight.SemiBold)
                            Text("${doc.poNumber} • ${doc.bankOrCarrier} • $${doc.amountUsd}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusPill(
                                doc.paymentStatus,
                                if (doc.paymentStatus == "PAID") Emerald100 else Amber100,
                                if (doc.paymentStatus == "PAID") Emerald600 else Amber600
                            )
                            if (doc.paymentStatus != "PAID") {
                                TextButton(onClick = { onAdvancePayment(doc) }) { Text("Advance") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var po by remember { mutableStateOf("PO-1001") }
        var type by remember { mutableStateOf(CommercialDocType.LC) }
        var num by remember { mutableStateOf("LC-${100 + docs.size}") }
        var bank by remember { mutableStateOf("HSBC Trade Finance") }
        var amt by remember { mutableStateOf("50000") }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Commercial Document") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(po, { po = it }, label = { Text("PO Number") })
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CommercialDocType.entries.take(3).forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.name) })
                        }
                    }
                    OutlinedTextField(num, { num = it }, label = { Text("Document Number") })
                    OutlinedTextField(bank, { bank = it }, label = { Text("Bank / Carrier") })
                    OutlinedTextField(amt, { amt = it }, label = { Text("Amount (USD)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveDoc(po, type, num, bank, amt.toDoubleOrNull() ?: 0.0)
                    showAdd = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun HrPayrollTab(
    employees: List<EmployeeEntity>,
    factoryUsers: List<UserEntity>,
    onSaveEmployee: (String, String, String, String, UserRole, Double, Double, Double) -> Unit,
    onCycleAttendance: (EmployeeEntity) -> Unit,
    onAddFactoryUser: (String, String, String, UserRole, (Result<Unit>) -> Unit) -> Unit,
    onResetStaffPassword: (Long, String, (Result<Unit>) -> Unit) -> Unit
) {
    var showAddEmp by remember { mutableStateOf(false) }
    var showAddUser by remember { mutableStateOf(false) }
    var resetTargetUser by remember { mutableStateOf<UserEntity?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val totalPayroll = ErpCalculators.round2(employees.sumOf { ErpCalculators.calculateNetPayroll(it.basicSalaryUsd, it.overtimeUsd, it.deductionsUsd) })
            SectionHeader(
                title = "HR, Attendance & Payroll",
                subtitle = "${employees.size} employees • Monthly Net Payroll $$totalPayroll",
                action = { FilledTonalButton(onClick = { showAddEmp = true }) { Text("+ Employee") } }
            )
        }

        items(employees, key = { "emp_${it.id}" }) { e ->
            val net = ErpCalculators.calculateNetPayroll(e.basicSalaryUsd, e.overtimeUsd, e.deductionsUsd)
            OutlinedCard(shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${e.employeeCode} • ${e.fullName}", fontWeight = FontWeight.SemiBold)
                        Text("${e.departmentName} (${e.designation}) • Net $$net • Leave: ${e.leaveBalanceDays}d", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FilterChip(
                        selected = e.attendanceStatus == "PRESENT",
                        onClick = { onCycleAttendance(e) },
                        label = { Text(e.attendanceStatus) }
                    )
                }
            }
        }

        item {
            SectionHeader(
                title = "Factory User Accounts (RBAC)",
                subtitle = "${factoryUsers.size} authorized workspace users",
                action = {
                    OutlinedButton(
                        onClick = { showAddUser = true },
                        modifier = Modifier.testTag("add_staff_user_button")
                    ) { Text("+ Staff Login") }
                }
            )
        }
        items(factoryUsers, key = { "usr_${it.id}" }) { u ->
            OutlinedCard(shape = RoundedCornerShape(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(u.fullName, fontWeight = FontWeight.SemiBold)
                        Text(u.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StatusPill(u.role, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                        IconButton(
                            onClick = { resetTargetUser = u },
                            modifier = Modifier.testTag("reset_staff_pw_${u.id}")
                        ) {
                            Icon(Icons.Default.LockReset, contentDescription = "Reset staff password")
                        }
                    }
                }
            }
        }
    }

    if (showAddEmp) {
        var code by remember { mutableStateOf("EMP-${101 + employees.size}") }
        var name by remember { mutableStateOf("") }
        var dept by remember { mutableStateOf("Production") }
        var desig by remember { mutableStateOf("Sewing Operator") }
        var basic by remember { mutableStateOf("280") }
        var ot by remember { mutableStateOf("45") }
        var ded by remember { mutableStateOf("0") }
        AlertDialog(
            onDismissRequest = { showAddEmp = false },
            title = { Text("Add Employee") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(code, { code = it }, label = { Text("Code") })
                    OutlinedTextField(name, { name = it }, label = { Text("Full Name") })
                    OutlinedTextField(dept, { dept = it }, label = { Text("Department") })
                    OutlinedTextField(desig, { desig = it }, label = { Text("Designation") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(basic, { basic = it }, label = { Text("Basic $") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(ot, { ot = it }, label = { Text("OT $") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(ded, { ded = it }, label = { Text("Ded $") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveEmployee(code, name, dept, desig, UserRole.PRODUCTION_MANAGER, basic.toDoubleOrNull() ?: 0.0, ot.toDoubleOrNull() ?: 0.0, ded.toDoubleOrNull() ?: 0.0)
                    showAddEmp = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddEmp = false }) { Text("Cancel") } }
        )
    }

    if (showAddUser) {
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var pass by remember { mutableStateOf("") }
        var showPass by remember { mutableStateOf(false) }
        var role by remember { mutableStateOf(UserRole.MERCHANDISER) }
        var dialogError by remember { mutableStateOf<String?>(null) }
        var saving by remember { mutableStateOf(false) }

        val staffRoles = remember {
            UserRole.entries.filter { it != UserRole.SUPER_ADMIN }
        }

        AlertDialog(
            onDismissRequest = { if (!saving) showAddUser = false },
            title = { Text("Add Factory Staff Login") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; dialogError = null },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("staff_name_input")
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; dialogError = null },
                        label = { Text("Staff Email") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth().testTag("staff_email_input")
                    )
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it; dialogError = null },
                        label = { Text("Password (6+ chars)") },
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(
                                    if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPass) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("staff_password_input")
                    )
                    Text("Role", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        staffRoles.forEach { r ->
                            FilterChip(
                                selected = role == r,
                                onClick = { role = r },
                                label = { Text(r.label) }
                            )
                        }
                    }
                    if (!dialogError.isNullOrBlank()) {
                        Text(
                            text = dialogError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("staff_dialog_error")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !saving,
                    onClick = {
                        val cleanName = name.trim()
                        val cleanEmail = email.trim()
                        val cleanPass = pass.trim()
                        when {
                            cleanName.isBlank() -> dialogError = "Enter staff full name."
                            cleanEmail.isBlank() || !cleanEmail.contains("@") -> dialogError = "Enter a valid staff email."
                            cleanPass.length < 6 -> dialogError = "Password must be at least 6 characters."
                            else -> {
                                saving = true
                                onAddFactoryUser(cleanName, cleanEmail, cleanPass, role) { result ->
                                    saving = false
                                    result.fold(
                                        onSuccess = { showAddUser = false },
                                        onFailure = { err -> dialogError = err.message ?: "Could not create user." }
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("staff_create_submit_button")
                ) { Text(if (saving) "Creating..." else "Create Login") }
            },
            dismissButton = {
                TextButton(enabled = !saving, onClick = { showAddUser = false }) { Text("Cancel") }
            }
        )
    }

    resetTargetUser?.let { target ->
        var newPass by remember { mutableStateOf("") }
        var showPass by remember { mutableStateOf(false) }
        var dialogError by remember { mutableStateOf<String?>(null) }
        var saving by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!saving) resetTargetUser = null },
            title = { Text("Reset Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Set a new login password for ${target.fullName} (${target.email}).",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it; dialogError = null },
                        label = { Text("New Password (6+ chars)") },
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(
                                    if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPass) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("staff_reset_password_input")
                    )
                    if (!dialogError.isNullOrBlank()) {
                        Text(dialogError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !saving,
                    onClick = {
                        val clean = newPass.trim()
                        if (clean.length < 6) {
                            dialogError = "Password must be at least 6 characters."
                        } else {
                            saving = true
                            onResetStaffPassword(target.id, clean) { result ->
                                saving = false
                                result.fold(
                                    onSuccess = { resetTargetUser = null },
                                    onFailure = { err -> dialogError = err.message ?: "Reset failed." }
                                )
                            }
                        }
                    },
                    modifier = Modifier.testTag("staff_reset_submit_button")
                ) { Text(if (saving) "Saving..." else "Update Password") }
            },
            dismissButton = {
                TextButton(enabled = !saving, onClick = { resetTargetUser = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FinanceTab(
    transactions: List<FinanceTransactionEntity>,
    onSaveTx: (FinanceTxType, String, String, String, Double, Boolean) -> Unit,
    onToggleSettlement: (FinanceTransactionEntity) -> Unit,
    onExportCsv: () -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    val income = ErpCalculators.round2(transactions.filter { it.txType == FinanceTxType.INCOME.name }.sumOf { it.amountUsd })
    val expense = ErpCalculators.round2(transactions.filter { it.txType == FinanceTxType.EXPENSE.name }.sumOf { it.amountUsd })
    val receivable = ErpCalculators.round2(transactions.filter { it.txType == FinanceTxType.RECEIVABLE.name && it.status == "PENDING" }.sumOf { it.amountUsd })
    val payable = ErpCalculators.round2(transactions.filter { it.txType == FinanceTxType.PAYABLE.name && it.status == "PENDING" }.sumOf { it.amountUsd })
    val pnl = ErpCalculators.round2(income - expense)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Accounts & Finance",
                subtitle = "Cash Flow, P&L, Receivables & Payables",
                action = {
                    Row {
                        IconButton(onClick = onExportCsv) { Icon(Icons.Default.Download, contentDescription = "Export Finance CSV") }
                        FilledTonalButton(onClick = { showAdd = true }) { Text("+ Entry") }
                    }
                }
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("NET P&L", "$$pnl", "In $$income / Out $$expense", Icons.AutoMirrored.Filled.TrendingUp, if (pnl >= 0) Emerald600 else Crimson600, Modifier.weight(1f))
                KpiCard("AR / AP PENDING", "$$receivable", "Payable: $$payable", Icons.AutoMirrored.Filled.ReceiptLong, Cyan500, Modifier.weight(1f))
            }
        }
        items(transactions, key = { it.id }) { tx ->
            OutlinedCard(shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${tx.referenceCode} • ${tx.txType} (${tx.category})", fontWeight = FontWeight.SemiBold)
                        Text(tx.description.ifBlank { "Recorded entry" }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("$${tx.amountUsd}", fontWeight = FontWeight.Bold)
                        TextButton(onClick = { onToggleSettlement(tx) }) { Text(tx.status) }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var type by remember { mutableStateOf(FinanceTxType.INCOME) }
        var cat by remember { mutableStateOf("Export Settlement") }
        var ref by remember { mutableStateOf("TX-${100 + transactions.size}") }
        var desc by remember { mutableStateOf("") }
        var amt by remember { mutableStateOf("12500") }
        var settled by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Record Financial Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FinanceTxType.entries.forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.name) })
                        }
                    }
                    OutlinedTextField(ref, { ref = it }, label = { Text("Reference Code") })
                    OutlinedTextField(cat, { cat = it }, label = { Text("Category") })
                    OutlinedTextField(amt, { amt = it }, label = { Text("Amount (USD)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(desc, { desc = it }, label = { Text("Description") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = settled, onCheckedChange = { settled = it })
                        Spacer(Modifier.width(8.dp))
                        Text(if (settled) "Status: SETTLED" else "Status: PENDING")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveTx(type, cat, ref, desc, amt.toDoubleOrNull() ?: 0.0, settled)
                    showAdd = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun FactoryWorkspaceTab(
    factory: FactoryEntity?,
    units: List<ProductionUnitEntity>,
    departments: List<DepartmentEntity>,
    auditLogs: List<AuditLogEntity>,
    onAddUnit: (String, FactoryType, Int, Int) -> Unit,
    onAddDepartment: (String, String, Int) -> Unit
) {
    var showAddUnit by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(title = "Factory Workspace", subtitle = factory?.name ?: "")
        }
        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(factory?.name ?: "Factory Workspace", fontWeight = FontWeight.Bold)
                        Text(
                            "${factory?.factoryType ?: "COMBINED"} • ${factory?.address ?: ""}, ${factory?.country ?: ""}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val status = factory?.status ?: FactoryStatus.ACTIVE.name
                    StatusPill(
                        status.replace("_", " "),
                        if (status == FactoryStatus.ACTIVE.name) Emerald100 else Crimson100,
                        if (status == FactoryStatus.ACTIVE.name) Emerald600 else Crimson600
                    )
                }
            }
        }
        item {
            SectionHeader(
                title = "Production Units",
                subtitle = "${units.size} active units",
                action = { FilledTonalButton(onClick = { showAddUnit = true }) { Text("+ Unit") } }
            )
        }
        items(units, key = { "u_${it.id}" }) { u ->
            OutlinedCard(shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${u.unitName} (${u.unitType})", fontWeight = FontWeight.SemiBold)
                    Text("${u.lineCount} lines • ${u.capacityPerDay} pcs/day", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item { SectionHeader(title = "Recent Tenant Audit Logs", subtitle = "${auditLogs.size} events") }
        items(auditLogs.take(15), key = { "log_${it.id}" }) { l ->
            Text("• [${l.module}] ${l.action}: ${l.details} (${l.actorEmail})", style = MaterialTheme.typography.bodyMedium)
        }
    }

    if (showAddUnit) {
        var name by remember { mutableStateOf("Unit ${units.size + 1}") }
        var type by remember { mutableStateOf(FactoryType.KNIT) }
        var lines by remember { mutableStateOf("10") }
        var cap by remember { mutableStateOf("12000") }
        AlertDialog(
            onDismissRequest = { showAddUnit = false },
            title = { Text("Add Production Unit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Unit Name") })
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(FactoryType.KNIT, FactoryType.WOVEN, FactoryType.SWEATER).forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                        }
                    }
                    OutlinedTextField(lines, { lines = it }, label = { Text("Sewing/Linking Lines") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(cap, { cap = it }, label = { Text("Daily Capacity (pcs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddUnit(name, type, lines.toIntOrNull() ?: 1, cap.toIntOrNull() ?: 1000)
                    showAddUnit = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddUnit = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SuperAdminTab(
    allFactories: List<FactoryEntity>,
    activeFactoryId: Long,
    totalUserCount: Int,
    allAuditLogs: List<AuditLogEntity>,
    settings: PlatformSettingsEntity,
    onApproveFactory: (Long) -> Unit,
    onToggleSuspension: (Long) -> Unit,
    onSwitchWorkspace: (Long) -> Unit,
    onUpdateRates: (Double, Double) -> Unit
) {
    val activeFactories = allFactories.count { it.status == FactoryStatus.ACTIVE.name }
    val inactiveFactories = allFactories.count { it.status != FactoryStatus.ACTIVE.name }

    var bdtText by remember(settings.bdtPerUsd) { mutableStateOf("${settings.bdtPerUsd}") }
    var eurText by remember(settings.eurPerUsd) { mutableStateOf("${settings.eurPerUsd}") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(title = "Platform Super Admin Console", subtitle = "Multi-Tenant Factory Governance & Logs")
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("FACTORIES", "${allFactories.size}", "$activeFactories active / $inactiveFactories inactive", Icons.Default.Domain, Cyan500, Modifier.weight(1f))
                KpiCard("TOTAL USERS", "$totalUserCount", "Across ${allFactories.size} factories", Icons.Default.Group, Emerald600, Modifier.weight(1f))
            }
        }
        item {
            ElevatedCard(shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Platform Exchange Rates (USD Base)", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(bdtText, { bdtText = it }, label = { Text("BDT / USD") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        OutlinedTextField(eurText, { eurText = it }, label = { Text("EUR / USD") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        Button(onClick = { onUpdateRates(bdtText.toDoubleOrNull() ?: 119.5, eurText.toDoubleOrNull() ?: 0.92) }) { Text("Save") }
                    }
                }
            }
        }
        item { SectionHeader(title = "Registered Tenant Factories") }
        items(allFactories, key = { "fac_${it.id}" }) { fac ->
            ElevatedCard(shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${fac.name} (#${fac.id})", fontWeight = FontWeight.Bold)
                            Text("${fac.factoryType} • ${fac.country}", style = MaterialTheme.typography.bodyMedium)
                        }
                        StatusPill(
                            fac.status.replace("_", " "),
                            if (fac.status == FactoryStatus.ACTIVE.name) Emerald100 else Crimson100,
                            if (fac.status == FactoryStatus.ACTIVE.name) Emerald600 else Crimson600
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!fac.isApproved) {
                            FilledTonalButton(onClick = { onApproveFactory(fac.id) }) { Text("Approve") }
                        }
                        OutlinedButton(onClick = { onToggleSuspension(fac.id) }) {
                            Text(if (fac.status == FactoryStatus.SUSPENDED.name) "Activate" else "Suspend")
                        }
                        if (fac.id != activeFactoryId) {
                            TextButton(onClick = { onSwitchWorkspace(fac.id) }) { Text("Inspect Workspace") }
                        } else {
                            StatusPill("Inspecting", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                    }
                }
            }
        }
        item { SectionHeader(title = "Global System Audit Logs", subtitle = "${allAuditLogs.size} events") }
        items(allAuditLogs.take(15), key = { "glog_${it.id}" }) { log ->
            Text("• [Fac #${log.factoryId}] ${log.module}/${log.action}: ${log.details}", style = MaterialTheme.typography.bodyMedium)
        }
    }
}
