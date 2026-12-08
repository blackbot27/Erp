package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.preferences.UserPreferences
import com.example.data.repository.AiAgentResponse
import com.example.data.repository.AiRepository
import com.example.data.repository.ErpRepository
import com.example.domain.CostingCalculation
import com.example.domain.CostingInput
import com.example.domain.CurrencyCode
import com.example.domain.ErpCalculators
import com.example.domain.FabricConsumptionInput
import com.example.domain.FabricConsumptionResult
import com.example.domain.IeCalculationInput
import com.example.domain.IeCalculationResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface SessionState {
    data object Loading : SessionState
    data object SignedOut : SessionState
    data class SignedIn(
        val user: UserEntity,
        val activeFactoryId: Long
    ) : SessionState
}

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Success(val response: AiAgentResponse) : AiUiState
    data class Error(val message: String) : AiUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MerchaiViewModel(
    private val repo: ErpRepository,
    private val aiRepo: AiRepository,
    private val prefs: UserPreferences
) : ViewModel() {

    private val _sessionState = MutableStateFlow<SessionState>(SessionState.Loading)
    val sessionState: StateFlow<SessionState> = _sessionState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _isAuthSubmitting = MutableStateFlow(false)
    val isAuthSubmitting: StateFlow<Boolean> = _isAuthSubmitting.asStateFlow()

    val isDarkTheme: StateFlow<Boolean> = prefs.sessionFlow
        .map { it.isDarkTheme }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val allFactories: StateFlow<List<FactoryEntity>> = repo.observeAllFactories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalUserCount: StateFlow<Int> = repo.observeTotalUserCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val allAuditLogs: StateFlow<List<AuditLogEntity>> = repo.observeAllAuditLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val platformSettings: StateFlow<PlatformSettingsEntity> = repo.observePlatformSettings()
        .map { it ?: PlatformSettingsEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlatformSettingsEntity())

    private val activeFactoryIdFlow: Flow<Long?> = sessionState.map { state ->
        (state as? SessionState.SignedIn)?.activeFactoryId
    }.distinctUntilChanged()

    private fun <T> tenantFlow(empty: T, block: (Long) -> Flow<T>): StateFlow<T> =
        activeFactoryIdFlow.flatMapLatest { fid ->
            if (fid == null) flowOf(empty) else block(fid)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), empty)

    val activeFactory: StateFlow<FactoryEntity?> = tenantFlow(null) { repo.observeFactory(it) }
    val factoryUsers: StateFlow<List<UserEntity>> = tenantFlow(emptyList()) { repo.observeFactoryUsers(it) }
    val units: StateFlow<List<ProductionUnitEntity>> = tenantFlow(emptyList()) { repo.observeUnits(it) }
    val departments: StateFlow<List<DepartmentEntity>> = tenantFlow(emptyList()) { repo.observeDepartments(it) }
    val buyers: StateFlow<List<BuyerEntity>> = tenantFlow(emptyList()) { repo.observeBuyers(it) }
    val suppliers: StateFlow<List<SupplierEntity>> = tenantFlow(emptyList()) { repo.observeSuppliers(it) }
    val orders: StateFlow<List<OrderEntity>> = tenantFlow(emptyList()) { repo.observeOrders(it) }
    val tnaMilestones: StateFlow<List<TnaMilestoneEntity>> = tenantFlow(emptyList()) { repo.observeTnaMilestones(it) }
    val costings: StateFlow<List<CostingEntity>> = tenantFlow(emptyList()) { repo.observeCostings(it) }
    val fabricConsumptions: StateFlow<List<FabricConsumptionEntity>> = tenantFlow(emptyList()) { repo.observeFabricConsumptions(it) }
    val productionLogs: StateFlow<List<ProductionLogEntity>> = tenantFlow(emptyList()) { repo.observeProductionLogs(it) }
    val inventory: StateFlow<List<InventoryItemEntity>> = tenantFlow(emptyList()) { repo.observeInventory(it) }
    val stockMovements: StateFlow<List<StockMovementEntity>> = tenantFlow(emptyList()) { repo.observeStockMovements(it) }
    val ieBulletins: StateFlow<List<IeBulletinEntity>> = tenantFlow(emptyList()) { repo.observeIeBulletins(it) }
    val qualityInspections: StateFlow<List<QualityInspectionEntity>> = tenantFlow(emptyList()) { repo.observeQualityInspections(it) }
    val commercialDocs: StateFlow<List<CommercialDocEntity>> = tenantFlow(emptyList()) { repo.observeCommercialDocs(it) }
    val employees: StateFlow<List<EmployeeEntity>> = tenantFlow(emptyList()) { repo.observeEmployees(it) }
    val financeTransactions: StateFlow<List<FinanceTransactionEntity>> = tenantFlow(emptyList()) { repo.observeFinanceTransactions(it) }
    val auditLogs: StateFlow<List<AuditLogEntity>> = tenantFlow(emptyList()) { repo.observeAuditLogs(it) }
    val notifications: StateFlow<List<NotificationEntity>> = tenantFlow(emptyList()) { repo.observeNotifications(it) }

    init {
        viewModelScope.launch {
            repo.ensurePlatformDefaults()
            val pref = prefs.sessionFlow.first()
            if (pref.loggedInUserId > 0L) {
                val user = repo.getUserById(pref.loggedInUserId)
                if (user != null && user.isActive) {
                    _sessionState.value = SessionState.SignedIn(user, user.factoryId)
                } else {
                    prefs.clearSession()
                    _sessionState.value = SessionState.SignedOut
                }
            } else {
                _sessionState.value = SessionState.SignedOut
            }
        }
    }

    fun clearMessage() {
        _toastMessage.value = null
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun toggleTheme() {
        viewModelScope.launch {
            prefs.setDarkTheme(!isDarkTheme.value)
        }
    }

    fun signIn(email: String, password: String) {
        if (_isAuthSubmitting.value) return
        viewModelScope.launch {
            _authError.value = null
            _isAuthSubmitting.value = true
            try {
                repo.authenticate(email, password).fold(
                    onSuccess = { user ->
                        prefs.setLoggedInUserId(user.id)
                        _sessionState.value = SessionState.SignedIn(user, user.factoryId)
                    },
                    onFailure = { err ->
                        _authError.value = err.message ?: "Authentication failed"
                    }
                )
            } finally {
                _isAuthSubmitting.value = false
            }
        }
    }

    fun signInDemoWorkspace() {
        if (_isAuthSubmitting.value) return
        viewModelScope.launch {
            _authError.value = null
            _isAuthSubmitting.value = true
            try {
                repo.signInOrCreateDemoWorkspace().fold(
                    onSuccess = { user ->
                        prefs.setLoggedInUserId(user.id)
                        _sessionState.value = SessionState.SignedIn(user, user.factoryId)
                        _toastMessage.value = "Signed in to demo factory workspace"
                    },
                    onFailure = { err ->
                        _authError.value = err.message ?: "Could not open demo workspace"
                    }
                )
            } finally {
                _isAuthSubmitting.value = false
            }
        }
    }

    fun resetPassword(
        email: String,
        newPassword: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repo.resetPasswordByEmail(email, newPassword)
            res.onSuccess {
                _authError.value = null
                _toastMessage.value = "Password updated. You can sign in now."
            }
            onResult(res)
        }
    }

    fun registerFactory(
        factoryName: String,
        factoryType: FactoryType,
        country: String,
        address: String,
        ownerName: String,
        email: String,
        password: String,
        asSuperAdmin: Boolean,
        includeSampleData: Boolean
    ) {
        if (_isAuthSubmitting.value) return
        viewModelScope.launch {
            _authError.value = null
            _isAuthSubmitting.value = true
            try {
                repo.registerFactoryAndOwner(
                    factoryName = factoryName,
                    factoryType = factoryType,
                    country = country,
                    address = address,
                    ownerName = ownerName,
                    email = email,
                    password = password,
                    asSuperAdmin = asSuperAdmin
                ).fold(
                    onSuccess = { user ->
                        if (includeSampleData) {
                            repo.populateSampleWorkspace(user.factoryId, user.email, user.role)
                        }
                        prefs.setLoggedInUserId(user.id)
                        _sessionState.value = SessionState.SignedIn(user, user.factoryId)
                        _toastMessage.value = "Workspace ready for ${factoryName.trim()}"
                    },
                    onFailure = { err ->
                        _authError.value = err.message ?: "Registration failed"
                    }
                )
            } finally {
                _isAuthSubmitting.value = false
            }
        }
    }

    fun switchTenantWorkspace(factoryId: Long) {
        val current = _sessionState.value as? SessionState.SignedIn ?: return
        if (current.user.role == UserRole.SUPER_ADMIN.name) {
            _sessionState.value = current.copy(activeFactoryId = factoryId)
            _toastMessage.value = "Switched Super Admin inspection view to Factory #$factoryId"
        }
    }

    fun signOut() {
        viewModelScope.launch {
            prefs.clearSession()
            _aiState.value = AiUiState.Idle
            _sessionState.value = SessionState.SignedOut
        }
    }

    // --- Super Admin & Factory Management ---
    fun approveFactory(factoryId: Long) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        viewModelScope.launch {
            repo.approveFactory(factoryId, s.user.email, s.user.role)
            _toastMessage.value = "Factory approved"
        }
    }

    fun toggleFactorySuspension(factoryId: Long) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        viewModelScope.launch {
            repo.toggleFactorySuspension(factoryId, s.user.email, s.user.role)
            _toastMessage.value = "Factory status updated"
        }
    }

    fun saveFabricConsumption(
        poNumber: String,
        styleName: String,
        garmentType: FactoryType,
        fabricType: String,
        input: FabricConsumptionInput,
        result: FabricConsumptionResult
    ) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        if (!result.isValid) {
            _toastMessage.value = result.errorMessage ?: "Invalid fabric consumption inputs"
            return
        }
        viewModelScope.launch {
            repo.saveFabricConsumption(
                FabricConsumptionEntity(
                    factoryId = s.activeFactoryId,
                    poNumber = poNumber.trim().uppercase().ifBlank { "PO-NEW" },
                    styleName = styleName.trim().ifBlank { "Custom Style" },
                    garmentType = garmentType.name,
                    fabricType = fabricType.trim().ifBlank { "Single Jersey" },
                    bodyLengthCm = input.bodyLengthCm,
                    chestWidthCm = input.chestWidthCm,
                    sleeveLengthCm = input.sleeveLengthCm,
                    sleeveWidthCm = input.sleeveWidthCm,
                    allowanceCm = input.allowanceCm,
                    gsm = input.gsm,
                    fabricWidthCm = input.fabricWidthCm,
                    wastagePct = input.wastagePct,
                    orderQty = input.orderQty,
                    fabricPricePerUnitUsd = input.fabricPricePerUnitUsd,
                    netPerPiece = result.netPerPiece,
                    grossPerPiece = result.grossPerPiece,
                    consumptionPerDozen = result.consumptionPerDozen,
                    unitLabel = result.unitLabel,
                    totalFabricRequired = result.totalFabricRequired,
                    totalFabricCostUsd = result.totalFabricCostUsd
                ),
                s.user.email,
                s.user.role
            )
            _toastMessage.value = "Fabric consumption saved (${result.consumptionPerDozen} ${result.unitLabel}/doz)"
        }
    }

    fun deleteFabricConsumption(id: Long) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        viewModelScope.launch { repo.deleteFabricConsumption(id, s.activeFactoryId) }
    }

    fun updateExchangeRates(bdtPerUsd: Double, eurPerUsd: Double) {
        if (bdtPerUsd <= 0 || eurPerUsd <= 0) {
            _toastMessage.value = "Exchange rates must be positive"
            return
        }
        viewModelScope.launch {
            val current = platformSettings.value
            repo.updatePlatformSettings(current.copy(bdtPerUsd = bdtPerUsd, eurPerUsd = eurPerUsd))
            _toastMessage.value = "Platform exchange rates saved"
        }
    }

    fun addFactoryUser(
        fullName: String,
        email: String,
        password: String,
        role: UserRole,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        viewModelScope.launch {
            val res = repo.addFactoryUser(s.activeFactoryId, fullName, email, password, role, s.user.email, s.user.role)
            res.fold(
                onSuccess = { _toastMessage.value = "Staff login created for ${email.trim().lowercase()}" },
                onFailure = { _toastMessage.value = it.message }
            )
            onResult(res)
        }
    }

    fun resetStaffPassword(
        userId: Long,
        newPassword: String,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        viewModelScope.launch {
            val res = repo.resetStaffPassword(s.activeFactoryId, userId, newPassword, s.user.email, s.user.role)
            res.fold(
                onSuccess = { _toastMessage.value = "Staff password updated" },
                onFailure = { _toastMessage.value = it.message }
            )
            onResult(res)
        }
    }

    fun addProductionUnit(name: String, type: FactoryType, lines: Int, capacity: Int) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        viewModelScope.launch {
            repo.addProductionUnit(s.activeFactoryId, name, type, lines, capacity, s.user.email, s.user.role).fold(
                onSuccess = { _toastMessage.value = "Production unit added" },
                onFailure = { _toastMessage.value = it.message }
            )
        }
    }

    fun addDepartment(name: String, head: String, headcount: Int) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        viewModelScope.launch {
            repo.addDepartment(s.activeFactoryId, name, head, headcount)
            _toastMessage.value = "Department saved"
        }
    }

    fun markNotificationsRead() {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        viewModelScope.launch { repo.markNotificationsRead(s.activeFactoryId) }
    }

    // --- Merchandising & Costing ---
    fun saveBuyer(name: String, country: String, email: String, paymentTerms: String) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        if (name.isBlank()) return
        viewModelScope.launch {
            repo.saveBuyer(BuyerEntity(factoryId = s.activeFactoryId, name = name.trim(), country = country.trim(), contactEmail = email.trim(), paymentTerms = paymentTerms.trim()))
            _toastMessage.value = "Buyer saved"
        }
    }

    fun deleteBuyer(id: Long) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        viewModelScope.launch { repo.deleteBuyer(id, s.activeFactoryId) }
    }

    fun saveSupplier(name: String, category: String, email: String, leadDays: Int) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        if (name.isBlank()) return
        viewModelScope.launch {
            repo.saveSupplier(SupplierEntity(factoryId = s.activeFactoryId, name = name.trim(), category = category, contactEmail = email.trim(), leadTimeDays = leadDays.coerceAtLeast(1)))
            _toastMessage.value = "Supplier saved"
        }
    }

    fun createOrder(
        poNumber: String,
        styleName: String,
        buyerName: String,
        garmentType: FactoryType,
        quantity: Int,
        unitPriceUsd: Double,
        daysToExFactory: Int,
        notes: String
    ) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        if (poNumber.isBlank() || styleName.isBlank() || quantity <= 0) {
            _toastMessage.value = "PO number, style, and positive quantity are required"
            return
        }
        viewModelScope.launch {
            val exFactory = System.currentTimeMillis() + (daysToExFactory.coerceAtLeast(1) * 86400_000L)
            repo.createOrderWithTna(
                OrderEntity(
                    factoryId = s.activeFactoryId,
                    poNumber = poNumber.trim().uppercase(),
                    styleName = styleName.trim(),
                    buyerName = buyerName.trim().ifBlank { "Direct Buyer" },
                    garmentType = garmentType.name,
                    quantity = quantity,
                    unitPriceUsd = unitPriceUsd.coerceAtLeast(0.0),
                    exFactoryDateEpochMs = exFactory,
                    status = OrderStatus.INQUIRY.name,
                    notes = notes.trim()
                ),
                s.user.email,
                s.user.role
            )
            _toastMessage.value = "Order ${poNumber.uppercase()} & T&A calendar created"
        }
    }

    fun updateOrderStatus(order: OrderEntity, status: OrderStatus) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        viewModelScope.launch {
            repo.updateOrderStatus(order, status, s.user.email, s.user.role)
        }
    }

    fun toggleOrderApproval(order: OrderEntity, field: String) {
        viewModelScope.launch { repo.toggleOrderApproval(order, field) }
    }

    fun deleteOrder(orderId: Long) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        viewModelScope.launch { repo.deleteOrder(orderId, s.activeFactoryId) }
    }

    fun toggleTnaMilestone(milestone: TnaMilestoneEntity) {
        viewModelScope.launch { repo.toggleTnaMilestone(milestone) }
    }

    fun saveCosting(
        poNumber: String,
        styleName: String,
        input: CostingInput,
        calc: CostingCalculation
    ) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        if (!calc.isValid) {
            _toastMessage.value = calc.errorMessage ?: "Invalid costing values"
            return
        }
        viewModelScope.launch {
            repo.saveCosting(
                CostingEntity(
                    factoryId = s.activeFactoryId,
                    poNumber = poNumber.trim().uppercase().ifBlank { "PO-NEW" },
                    styleName = styleName.trim().ifBlank { "Custom Style" },
                    currency = input.currency.name,
                    exchangeRateBdt = input.bdtPerUsd,
                    exchangeRateEur = input.eurPerUsd,
                    fabricCost = input.fabricCost,
                    yarnCost = input.yarnCost,
                    trimsCost = input.trimsCost,
                    accessoriesCost = input.accessoriesCost,
                    cmCost = input.cmCost,
                    washingCost = input.washingCost,
                    printingCost = input.printingCost,
                    embroideryCost = input.embroideryCost,
                    packingCost = input.packingCost,
                    commercialCost = input.commercialCost,
                    otherExpenses = input.otherExpenses,
                    profitMarginPct = input.profitMarginPct,
                    quantity = input.quantity,
                    totalCost = calc.totalBatchCost,
                    costPerPiece = calc.costPerPiece,
                    fobPerPiece = calc.fobPerPiece,
                    profitPerPiece = calc.profitPerPiece
                ),
                s.user.email,
                s.user.role
            )
            _toastMessage.value = "Costing saved (${input.currency.symbol}${calc.fobPerPiece}/pc FOB)"
        }
    }

    // --- Production, Inventory, IE, Quality ---
    fun saveProductionLog(
        poNumber: String,
        garmentType: FactoryType,
        stage: String,
        unitName: String,
        lineName: String,
        targetQty: Int,
        actualQty: Int,
        operators: Int,
        workingMinutes: Double,
        smv: Double,
        remarks: String
    ) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        val ie = ErpCalculators.calculateIeMetrics(
            IeCalculationInput(
                outputPieces = actualQty,
                smv = smv,
                operators = operators,
                workingMinutes = workingMinutes,
                targetEfficiencyPct = 70.0
            )
        )
        if (!ie.isValid) {
            _toastMessage.value = ie.errorMessage ?: "Invalid production metrics"
            return
        }
        viewModelScope.launch {
            repo.saveProductionLog(
                ProductionLogEntity(
                    factoryId = s.activeFactoryId,
                    poNumber = poNumber.trim().uppercase().ifBlank { "PO-GENERAL" },
                    garmentType = garmentType.name,
                    workflowStage = stage,
                    unitName = unitName.ifBlank { "Main Unit" },
                    lineName = lineName.ifBlank { "Line 01" },
                    targetQty = targetQty.coerceAtLeast(1),
                    actualQty = actualQty,
                    operators = operators,
                    workingMinutes = workingMinutes,
                    smv = smv,
                    efficiencyPct = ie.efficiencyPct,
                    remarks = remarks.trim()
                ),
                s.user.email,
                s.user.role
            )
            _toastMessage.value = "Production logged (${ie.efficiencyPct}% efficiency)"
        }
    }

    fun saveInventoryItem(
        sku: String,
        name: String,
        category: InventoryCategory,
        uom: String,
        stock: Double,
        reorderLevel: Double,
        unitCostUsd: Double,
        location: String,
        supplier: String
    ) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        if (sku.isBlank() || name.isBlank() || stock < 0.0 || reorderLevel < 0.0) {
            _toastMessage.value = "Enter valid SKU, name, and non-negative quantities"
            return
        }
        viewModelScope.launch {
            repo.saveInventoryItem(
                InventoryItemEntity(
                    factoryId = s.activeFactoryId,
                    sku = sku.trim().uppercase(),
                    name = name.trim(),
                    category = category.name,
                    unitOfMeasure = uom.trim().ifBlank { "pcs" },
                    currentStock = stock,
                    reorderLevel = reorderLevel,
                    unitCostUsd = unitCostUsd.coerceAtLeast(0.0),
                    warehouseLocation = location.trim().ifBlank { "Main Store" },
                    supplierName = supplier.trim().ifBlank { "Default Supplier" }
                ),
                s.user.email,
                s.user.role
            )
            _toastMessage.value = "Inventory item saved"
        }
    }

    fun recordStockMovement(itemId: Long, type: StockMovementType, qty: Double, targetLocation: String, note: String) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        viewModelScope.launch {
            repo.recordStockMovement(s.activeFactoryId, itemId, type, qty, targetLocation, note, s.user.email, s.user.role).fold(
                onSuccess = { _toastMessage.value = "Stock ${type.label.lowercase()} recorded" },
                onFailure = { _toastMessage.value = it.message }
            )
        }
    }

    fun saveIeBulletin(
        styleName: String,
        garmentType: FactoryType,
        operationCount: Int,
        input: IeCalculationInput,
        result: IeCalculationResult
    ) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        if (!result.isValid || styleName.isBlank()) {
            _toastMessage.value = result.errorMessage ?: "Provide style name and valid IE inputs"
            return
        }
        viewModelScope.launch {
            repo.saveIeBulletin(
                IeBulletinEntity(
                    factoryId = s.activeFactoryId,
                    styleName = styleName.trim(),
                    garmentType = garmentType.name,
                    operationCount = operationCount.coerceAtLeast(1),
                    totalSmv = input.smv,
                    operators = input.operators,
                    workingMinutes = input.workingMinutes,
                    targetEfficiencyPct = input.targetEfficiencyPct,
                    targetOutput = result.targetOutputPerShift,
                    requiredMachines = result.requiredMachines
                ),
                s.user.email,
                s.user.role
            )
            _toastMessage.value = "IE Bulletin saved (${result.targetOutputPerShift} pcs/shift target)"
        }
    }

    fun saveQualityInspection(
        poNumber: String,
        stage: InspectionStage,
        aqlLevel: String,
        sampleSize: Int,
        critical: Int,
        major: Int,
        minor: Int,
        defectCategory: String,
        passed: Boolean
    ) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        if (poNumber.isBlank() || sampleSize <= 0) {
            _toastMessage.value = "PO number and positive sample size required"
            return
        }
        val totalDefective = (critical + major + minor).coerceAtLeast(0)
        viewModelScope.launch {
            repo.saveQualityInspection(
                QualityInspectionEntity(
                    factoryId = s.activeFactoryId,
                    poNumber = poNumber.trim().uppercase(),
                    stage = stage.name,
                    aqlLevel = aqlLevel,
                    sampleSize = sampleSize,
                    defectiveQty = totalDefective,
                    criticalDefects = critical.coerceAtLeast(0),
                    majorDefects = major.coerceAtLeast(0),
                    minorDefects = minor.coerceAtLeast(0),
                    defectCategory = defectCategory.trim().ifBlank { "Workmanship" },
                    passed = passed,
                    inspectorName = s.user.fullName
                ),
                s.user.email,
                s.user.role
            )
            _toastMessage.value = "QA inspection recorded (${if (passed) "PASS" else "FAIL"})"
        }
    }

    // --- Commercial, HR, Finance ---
    fun saveCommercialDoc(poNumber: String, docType: CommercialDocType, docNumber: String, bankOrCarrier: String, amountUsd: Double) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        if (docNumber.isBlank()) return
        viewModelScope.launch {
            repo.saveCommercialDoc(
                CommercialDocEntity(
                    factoryId = s.activeFactoryId,
                    poNumber = poNumber.trim().uppercase().ifBlank { "PO-GENERAL" },
                    docType = docType.name,
                    docNumber = docNumber.trim().uppercase(),
                    bankOrCarrier = bankOrCarrier.trim().ifBlank { "Partner Bank" },
                    amountUsd = amountUsd.coerceAtLeast(0.0),
                    paymentStatus = "PENDING",
                    shipmentDateEpochMs = System.currentTimeMillis() + 10L * 86400_000L
                ),
                s.user.email,
                s.user.role
            )
            _toastMessage.value = "Commercial document saved"
        }
    }

    fun advanceCommercialPayment(doc: CommercialDocEntity) {
        viewModelScope.launch { repo.advanceCommercialPayment(doc) }
    }

    fun saveEmployee(code: String, name: String, dept: String, designation: String, role: UserRole, basicUsd: Double, overtimeUsd: Double, deductionsUsd: Double) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        if (code.isBlank() || name.isBlank()) return
        viewModelScope.launch {
            repo.saveEmployee(
                EmployeeEntity(
                    factoryId = s.activeFactoryId,
                    employeeCode = code.trim().uppercase(),
                    fullName = name.trim(),
                    departmentName = dept.trim().ifBlank { "Production" },
                    designation = designation.trim().ifBlank { "Operator" },
                    roleTitle = role.label,
                    basicSalaryUsd = basicUsd.coerceAtLeast(0.0),
                    overtimeUsd = overtimeUsd.coerceAtLeast(0.0),
                    deductionsUsd = deductionsUsd.coerceAtLeast(0.0),
                    attendanceStatus = "PRESENT",
                    leaveBalanceDays = 14
                ),
                s.user.email,
                s.user.role
            )
            _toastMessage.value = "Employee record saved"
        }
    }

    fun cycleAttendance(employee: EmployeeEntity) {
        viewModelScope.launch { repo.cycleAttendance(employee) }
    }

    fun saveFinanceTransaction(txType: FinanceTxType, category: String, refCode: String, desc: String, amountUsd: Double, settled: Boolean) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        if (amountUsd <= 0.0 || refCode.isBlank()) {
            _toastMessage.value = "Reference code and positive amount required"
            return
        }
        viewModelScope.launch {
            repo.saveFinanceTransaction(
                FinanceTransactionEntity(
                    factoryId = s.activeFactoryId,
                    txType = txType.name,
                    category = category.trim().ifBlank { "Operations" },
                    referenceCode = refCode.trim().uppercase(),
                    description = desc.trim(),
                    amountUsd = amountUsd,
                    status = if (settled) "SETTLED" else "PENDING"
                ),
                s.user.email,
                s.user.role
            )
            _toastMessage.value = "Transaction recorded"
        }
    }

    fun toggleTransactionSettlement(tx: FinanceTransactionEntity) {
        viewModelScope.launch { repo.toggleTransactionSettlement(tx) }
    }

    // --- MERCHAI Intelligence (Placeholder AI Repository) ---
    fun askAiAssistant(prompt: String) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            try {
                val res = aiRepo.queryErpAssistant(s.activeFactoryId, s.user.email, s.user.role, prompt)
                _aiState.value = AiUiState.Success(res)
            } catch (e: Exception) {
                _aiState.value = AiUiState.Error(e.message ?: "AI query failed")
            }
        }
    }

    fun confirmAiAction(actionSummary: String) {
        val s = _sessionState.value as? SessionState.SignedIn ?: return
        viewModelScope.launch {
            val resultMsg = aiRepo.executeConfirmedAction(s.activeFactoryId, s.user.email, s.user.role, actionSummary)
            _toastMessage.value = resultMsg
        }
    }
}

class MerchaiViewModelFactory(
    private val repo: ErpRepository,
    private val aiRepo: AiRepository,
    private val prefs: UserPreferences
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return MerchaiViewModel(repo, aiRepo, prefs) as T
    }
}
