package com.example.data.repository

import com.example.data.local.*
import com.example.domain.ErpCalculators
import com.example.domain.SecurityUtil
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.TimeUnit

class ErpRepository(private val db: MerchaiDatabase) {
    private val authDao = db.authFactoryDao()
    private val merchDao = db.merchandisingDao()
    private val opsDao = db.operationsDao()
    private val adminDao = db.adminFinanceDao()

    // --- Platform & Super Admin ---
    fun observeAllFactories(): Flow<List<FactoryEntity>> = authDao.observeAllFactories()
    fun observeFactory(factoryId: Long): Flow<FactoryEntity?> = authDao.observeFactory(factoryId)
    fun observeTotalUserCount(): Flow<Int> = authDao.observeTotalUserCount()
    fun observeAllAuditLogs(): Flow<List<AuditLogEntity>> = authDao.observeAllAuditLogs()
    fun observePlatformSettings(): Flow<PlatformSettingsEntity?> = authDao.observePlatformSettings()

    suspend fun ensurePlatformDefaults(): PlatformSettingsEntity {
        return authDao.getPlatformSettings() ?: PlatformSettingsEntity().also {
            authDao.upsertPlatformSettings(it)
        }
    }

    suspend fun updatePlatformSettings(settings: PlatformSettingsEntity) {
        authDao.upsertPlatformSettings(settings.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun approveFactory(factoryId: Long, actorEmail: String, actorRole: String) {
        val factory = authDao.getFactoryById(factoryId) ?: return
        authDao.updateFactory(
            factory.copy(
                isApproved = true,
                status = FactoryStatus.ACTIVE.name
            )
        )
        logAction(factoryId, actorEmail, actorRole, "SUPER_ADMIN", "APPROVE_FACTORY", "Approved ${factory.name}")
    }

    suspend fun toggleFactorySuspension(factoryId: Long, actorEmail: String, actorRole: String) {
        val factory = authDao.getFactoryById(factoryId) ?: return
        val nextStatus = if (factory.status == FactoryStatus.SUSPENDED.name) {
            FactoryStatus.ACTIVE.name
        } else {
            FactoryStatus.SUSPENDED.name
        }
        authDao.updateFactory(factory.copy(status = nextStatus))
        logAction(factoryId, actorEmail, actorRole, "SUPER_ADMIN", "STATUS_CHANGE", "${factory.name} -> $nextStatus")
    }

    // --- Authentication & Registration ---
    suspend fun getUserById(userId: Long): UserEntity? = authDao.getUserById(userId)

    suspend fun registerFactoryAndOwner(
        factoryName: String,
        factoryType: FactoryType,
        country: String,
        address: String,
        ownerName: String,
        email: String,
        password: String,
        asSuperAdmin: Boolean = false
    ): Result<UserEntity> {
        val normalizedEmail = email.trim().lowercase()
        val cleanPassword = password.trim()
        if (factoryName.isBlank() || ownerName.isBlank() || normalizedEmail.isBlank() || cleanPassword.length < 6) {
            return Result.failure(IllegalArgumentException("All fields required. Password must be at least 6 characters."))
        }
        if (!normalizedEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Please enter a valid work email address."))
        }
        if (authDao.getUserByEmail(normalizedEmail) != null) {
            return Result.failure(IllegalStateException("An account with this email already exists. Try Sign In or Reset Password."))
        }

        val factoryId = authDao.insertFactory(
            FactoryEntity(
                name = factoryName.trim(),
                factoryType = factoryType.name,
                country = country.trim().ifBlank { "Bangladesh" },
                address = address.trim().ifBlank { "Industrial Zone" },
                status = FactoryStatus.ACTIVE.name,
                isApproved = true
            )
        )

        val salt = SecurityUtil.generateSalt()
        val hash = SecurityUtil.hashPassword(cleanPassword, salt)
        val role = if (asSuperAdmin) UserRole.SUPER_ADMIN.name else UserRole.FACTORY_OWNER.name
        val user = UserEntity(
            factoryId = factoryId,
            fullName = ownerName.trim(),
            email = normalizedEmail,
            passwordHash = hash,
            passwordSalt = salt,
            role = role
        )
        val userId = authDao.insertUser(user)
        val savedUser = user.copy(id = userId)
        logAction(factoryId, normalizedEmail, role, "AUTH", "REGISTER_FACTORY", "Registered $factoryName")
        return Result.success(savedUser)
    }

    suspend fun authenticate(email: String, password: String): Result<UserEntity> {
        val normalizedEmail = email.trim().lowercase()
        val cleanPassword = password.trim()
        if (normalizedEmail.isBlank() || cleanPassword.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter both email and password."))
        }
        val user = authDao.getUserByEmail(normalizedEmail)
            ?: return Result.failure(IllegalArgumentException("No account found for $normalizedEmail. Register a factory or try Demo Sign-In."))
        if (!user.isActive) {
            return Result.failure(IllegalStateException("This user account has been deactivated."))
        }
        if (!SecurityUtil.verifyPassword(cleanPassword, user.passwordSalt, user.passwordHash)) {
            return Result.failure(IllegalArgumentException("Incorrect password. You can use Forgot Password to reset it."))
        }
        val factory = authDao.getFactoryById(user.factoryId)
        if (factory != null && factory.status == FactoryStatus.SUSPENDED.name && user.role != UserRole.SUPER_ADMIN.name) {
            return Result.failure(IllegalStateException("Factory workspace is currently suspended by Super Admin."))
        }
        logAction(user.factoryId, user.email, user.role, "AUTH", "LOGIN", "User signed in")
        return Result.success(user)
    }

    suspend fun resetPasswordByEmail(email: String, newPassword: String): Result<Unit> {
        val normalizedEmail = email.trim().lowercase()
        val cleanPassword = newPassword.trim()
        if (normalizedEmail.isBlank() || cleanPassword.length < 6) {
            return Result.failure(IllegalArgumentException("Enter your registered email and a new password (6+ characters)."))
        }
        val user = authDao.getUserByEmail(normalizedEmail)
            ?: return Result.failure(IllegalArgumentException("No account registered with $normalizedEmail."))
        val newSalt = SecurityUtil.generateSalt()
        val newHash = SecurityUtil.hashPassword(cleanPassword, newSalt)
        authDao.updateUser(user.copy(passwordSalt = newSalt, passwordHash = newHash, isActive = true))
        logAction(user.factoryId, normalizedEmail, user.role, "AUTH", "PASSWORD_RESET", "Password reset via Sign In")
        return Result.success(Unit)
    }

    suspend fun resetStaffPassword(
        factoryId: Long,
        userId: Long,
        newPassword: String,
        actorEmail: String,
        actorRole: String
    ): Result<Unit> {
        val cleanPassword = newPassword.trim()
        if (cleanPassword.length < 6) {
            return Result.failure(IllegalArgumentException("New password must be at least 6 characters."))
        }
        val target = authDao.getUserById(userId)
            ?: return Result.failure(IllegalStateException("User not found."))
        if (target.factoryId != factoryId) {
            return Result.failure(IllegalStateException("Unauthorized cross-tenant password reset."))
        }
        val newSalt = SecurityUtil.generateSalt()
        val newHash = SecurityUtil.hashPassword(cleanPassword, newSalt)
        authDao.updateUser(target.copy(passwordSalt = newSalt, passwordHash = newHash, isActive = true))
        logAction(factoryId, actorEmail, actorRole, "HR_ADMIN", "RESET_STAFF_PASSWORD", "Reset password for ${target.email}")
        return Result.success(Unit)
    }

    suspend fun signInOrCreateDemoWorkspace(): Result<UserEntity> {
        val demoEmail = "demo@merchai.erp"
        val existing = authDao.getUserByEmail(demoEmail)
        if (existing != null) {
            val updated = if (!existing.isActive) existing.copy(isActive = true).also { authDao.updateUser(it) } else existing
            val factory = authDao.getFactoryById(updated.factoryId)
            if (factory != null && factory.status != FactoryStatus.ACTIVE.name) {
                authDao.updateFactory(factory.copy(status = FactoryStatus.ACTIVE.name, isApproved = true))
            }
            logAction(updated.factoryId, updated.email, updated.role, "AUTH", "DEMO_LOGIN", "Signed into demo workspace")
            return Result.success(updated)
        }
        val created = registerFactoryAndOwner(
            factoryName = "Apex Smart Garments Ltd.",
            factoryType = FactoryType.COMBINED,
            country = "Bangladesh",
            address = "Gazipur Industrial Zone",
            ownerName = "Demo Factory Admin",
            email = demoEmail,
            password = "Demo@1234",
            asSuperAdmin = true
        ).getOrElse { return Result.failure(it) }
        populateSampleWorkspace(created.factoryId, created.email, created.role)
        return Result.success(created)
    }

    // --- Factory Users, Units, Departments ---
    fun observeFactoryUsers(factoryId: Long): Flow<List<UserEntity>> = authDao.observeUsersByFactory(factoryId)
    fun observeUnits(factoryId: Long): Flow<List<ProductionUnitEntity>> = authDao.observeUnits(factoryId)
    fun observeDepartments(factoryId: Long): Flow<List<DepartmentEntity>> = authDao.observeDepartments(factoryId)
    fun observeAuditLogs(factoryId: Long): Flow<List<AuditLogEntity>> = authDao.observeAuditLogs(factoryId)
    fun observeNotifications(factoryId: Long): Flow<List<NotificationEntity>> = authDao.observeNotifications(factoryId)

    suspend fun addFactoryUser(
        factoryId: Long,
        fullName: String,
        email: String,
        password: String,
        role: UserRole,
        actorEmail: String,
        actorRole: String
    ): Result<Unit> {
        authDao.getFactoryById(factoryId)
            ?: return Result.failure(IllegalStateException("Factory not found."))
        val normEmail = email.trim().lowercase()
        val cleanPassword = password.trim()
        if (fullName.isBlank() || normEmail.isBlank() || cleanPassword.length < 6) {
            return Result.failure(IllegalArgumentException("Enter valid name, email, and 6+ char password."))
        }
        if (authDao.getUserByEmail(normEmail) != null) {
            return Result.failure(IllegalStateException("Email already registered."))
        }
        val salt = SecurityUtil.generateSalt()
        val hash = SecurityUtil.hashPassword(cleanPassword, salt)
        authDao.insertUser(
            UserEntity(
                factoryId = factoryId,
                fullName = fullName.trim(),
                email = normEmail,
                passwordHash = hash,
                passwordSalt = salt,
                role = role.name
            )
        )
        logAction(factoryId, actorEmail, actorRole, "HR_ADMIN", "CREATE_USER", "Added $normEmail as ${role.label}")
        return Result.success(Unit)
    }

    suspend fun addProductionUnit(
        factoryId: Long,
        unitName: String,
        unitType: FactoryType,
        lineCount: Int,
        capacityPerDay: Int,
        actorEmail: String,
        actorRole: String
    ): Result<Unit> {
        authDao.getFactoryById(factoryId)
            ?: return Result.failure(IllegalStateException("Factory not found."))
        if (unitName.isBlank() || lineCount <= 0 || capacityPerDay <= 0) {
            return Result.failure(IllegalArgumentException("Unit name, lines, and capacity must be positive."))
        }
        authDao.insertUnit(
            ProductionUnitEntity(
                factoryId = factoryId,
                unitName = unitName.trim(),
                unitType = unitType.name,
                lineCount = lineCount,
                capacityPerDay = capacityPerDay
            )
        )
        logAction(factoryId, actorEmail, actorRole, "FACTORY", "ADD_UNIT", "Added unit $unitName")
        return Result.success(Unit)
    }

    suspend fun addDepartment(factoryId: Long, name: String, headName: String, targetHeadcount: Int) {
        if (name.isBlank()) return
        authDao.insertDepartment(
            DepartmentEntity(
                factoryId = factoryId,
                name = name.trim(),
                headName = headName.trim().ifBlank { "Unassigned" },
                targetHeadcount = targetHeadcount.coerceAtLeast(1)
            )
        )
    }

    suspend fun markNotificationsRead(factoryId: Long) = authDao.markAllNotificationsRead(factoryId)

    // --- Merchandising & Costing ---
    fun observeBuyers(factoryId: Long) = merchDao.observeBuyers(factoryId)
    fun observeSuppliers(factoryId: Long) = merchDao.observeSuppliers(factoryId)
    fun observeOrders(factoryId: Long) = merchDao.observeOrders(factoryId)
    fun observeTnaMilestones(factoryId: Long) = merchDao.observeTnaMilestones(factoryId)
    fun observeCostings(factoryId: Long) = merchDao.observeCostings(factoryId)
    fun observeFabricConsumptions(factoryId: Long) = merchDao.observeFabricConsumptions(factoryId)

    suspend fun saveBuyer(buyer: BuyerEntity) = merchDao.insertBuyer(buyer)
    suspend fun deleteBuyer(id: Long, factoryId: Long) = merchDao.deleteBuyer(id, factoryId)

    suspend fun saveSupplier(supplier: SupplierEntity) = merchDao.insertSupplier(supplier)
    suspend fun deleteSupplier(id: Long, factoryId: Long) = merchDao.deleteSupplier(id, factoryId)

    suspend fun createOrderWithTna(
        order: OrderEntity,
        actorEmail: String,
        actorRole: String
    ): Long {
        val orderId = merchDao.insertOrder(order)
        val now = System.currentTimeMillis()
        val span = (order.exFactoryDateEpochMs - now).coerceAtLeast(TimeUnit.DAYS.toMillis(14))
        val milestones = listOf(
            "Proto & Fit Sample" to (now + (span * 0.15).toLong()),
            "Sample Approval" to (now + (span * 0.25).toLong()),
            "Fabric Booking & Lab Dip" to (now + (span * 0.35).toLong()),
            "Trims & Accessories In-House" to (now + (span * 0.50).toLong()),
            "Cutting & Line Allocation" to (now + (span * 0.65).toLong()),
            "Final AQL & Ex-Factory" to order.exFactoryDateEpochMs
        )
        milestones.forEach { (name, due) ->
            merchDao.insertTnaMilestone(
                TnaMilestoneEntity(
                    factoryId = order.factoryId,
                    orderId = orderId,
                    poNumber = order.poNumber,
                    milestoneName = name,
                    dueDateEpochMs = due
                )
            )
        }
        logAction(order.factoryId, actorEmail, actorRole, "MERCHANDISING", "CREATE_ORDER", "Created ${order.poNumber} (${order.quantity} pcs)")
        return orderId
    }

    suspend fun updateOrderStatus(order: OrderEntity, nextStatus: OrderStatus, actorEmail: String, actorRole: String) {
        merchDao.updateOrder(order.copy(status = nextStatus.name))
        if (nextStatus == OrderStatus.DELAYED) {
            authDao.insertNotification(
                NotificationEntity(
                    factoryId = order.factoryId,
                    title = "Delayed Order Alert: ${order.poNumber}",
                    message = "${order.styleName} (${order.buyerName}) marked Delayed.",
                    severity = "CRITICAL"
                )
            )
        }
        logAction(order.factoryId, actorEmail, actorRole, "MERCHANDISING", "UPDATE_ORDER_STATUS", "${order.poNumber} -> ${nextStatus.label}")
    }

    suspend fun toggleOrderApproval(order: OrderEntity, field: String) {
        val updated = when (field) {
            "sample" -> order.copy(sampleApproved = !order.sampleApproved)
            "fabric" -> order.copy(fabricApproved = !order.fabricApproved)
            "trims" -> order.copy(trimsApproved = !order.trimsApproved)
            else -> order
        }
        merchDao.updateOrder(updated)
    }

    suspend fun deleteOrder(orderId: Long, factoryId: Long) {
        merchDao.deleteTnaForOrder(orderId, factoryId)
        merchDao.deleteOrder(orderId, factoryId)
    }

    suspend fun toggleTnaMilestone(milestone: TnaMilestoneEntity) {
        val nextDone = !milestone.isCompleted
        merchDao.updateTnaMilestone(
            milestone.copy(
                isCompleted = nextDone,
                completedAtEpochMs = if (nextDone) System.currentTimeMillis() else null
            )
        )
    }

    suspend fun saveCosting(costing: CostingEntity, actorEmail: String, actorRole: String) {
        merchDao.insertCosting(costing.copy(updatedAt = System.currentTimeMillis()))
        logAction(
            costing.factoryId,
            actorEmail,
            actorRole,
            "COSTING",
            "SAVE_COSTING",
            "${costing.poNumber} FOB ${costing.currency} ${costing.fobPerPiece}/pc"
        )
    }

    suspend fun deleteCosting(id: Long, factoryId: Long) = merchDao.deleteCosting(id, factoryId)

    suspend fun saveFabricConsumption(item: FabricConsumptionEntity, actorEmail: String, actorRole: String) {
        merchDao.insertFabricConsumption(item.copy(updatedAt = System.currentTimeMillis()))
        logAction(
            item.factoryId,
            actorEmail,
            actorRole,
            "CONSUMPTION",
            "SAVE_CONSUMPTION",
            "${item.poNumber} ${item.fabricType}: ${item.consumptionPerDozen} ${item.unitLabel}/doz (Total ${item.totalFabricRequired} ${item.unitLabel})"
        )
    }

    suspend fun deleteFabricConsumption(id: Long, factoryId: Long) = merchDao.deleteFabricConsumption(id, factoryId)

    // --- Production, Inventory, IE, Quality ---
    fun observeProductionLogs(factoryId: Long) = opsDao.observeProductionLogs(factoryId)
    fun observeInventory(factoryId: Long) = opsDao.observeInventory(factoryId)
    fun observeStockMovements(factoryId: Long) = opsDao.observeStockMovements(factoryId)
    fun observeIeBulletins(factoryId: Long) = opsDao.observeIeBulletins(factoryId)
    fun observeQualityInspections(factoryId: Long) = opsDao.observeQualityInspections(factoryId)

    suspend fun saveProductionLog(log: ProductionLogEntity, actorEmail: String, actorRole: String) {
        opsDao.insertProductionLog(log)
        logAction(
            log.factoryId,
            actorEmail,
            actorRole,
            "PRODUCTION",
            "LOG_OUTPUT",
            "${log.garmentType}/${log.workflowStage} ${log.poNumber}: ${log.actualQty}/${log.targetQty} (${log.efficiencyPct}%)"
        )
    }

    suspend fun deleteProductionLog(id: Long, factoryId: Long) = opsDao.deleteProductionLog(id, factoryId)

    suspend fun saveInventoryItem(item: InventoryItemEntity, actorEmail: String, actorRole: String) {
        val id = opsDao.insertInventoryItem(item.copy(updatedAt = System.currentTimeMillis()))
        if (item.currentStock <= item.reorderLevel) {
            authDao.insertNotification(
                NotificationEntity(
                    factoryId = item.factoryId,
                    title = "Low Stock: ${item.name}",
                    message = "Remaining ${item.currentStock} ${item.unitOfMeasure} (Reorder at ${item.reorderLevel}).",
                    severity = "WARNING"
                )
            )
        }
        logAction(item.factoryId, actorEmail, actorRole, "INVENTORY", "UPSERT_ITEM", "${item.sku} ${item.name} (#$id)")
    }

    suspend fun recordStockMovement(
        factoryId: Long,
        itemId: Long,
        type: StockMovementType,
        quantity: Double,
        targetLocation: String,
        note: String,
        actorEmail: String,
        actorRole: String
    ): Result<Unit> {
        if (quantity <= 0.0) {
            return Result.failure(IllegalArgumentException("Movement quantity must be greater than zero."))
        }
        val item = opsDao.getInventoryItem(itemId, factoryId)
            ?: return Result.failure(IllegalStateException("Inventory item not found."))
        val nextStock = when (type) {
            StockMovementType.RECEIVE -> item.currentStock + quantity
            StockMovementType.ISSUE -> {
                if (item.currentStock < quantity) {
                    return Result.failure(IllegalStateException("Insufficient stock (${item.currentStock} ${item.unitOfMeasure} available)."))
                }
                item.currentStock - quantity
            }
            StockMovementType.ADJUST -> quantity
            StockMovementType.TRANSFER -> item.currentStock
        }
        val nextLocation = if (type == StockMovementType.TRANSFER && targetLocation.isNotBlank()) {
            targetLocation.trim()
        } else item.warehouseLocation

        opsDao.updateInventoryItem(
            item.copy(
                currentStock = ErpCalculators.round2(nextStock),
                warehouseLocation = nextLocation,
                updatedAt = System.currentTimeMillis()
            )
        )
        opsDao.insertStockMovement(
            StockMovementEntity(
                factoryId = factoryId,
                itemId = itemId,
                itemName = item.name,
                movementType = type.name,
                quantityDelta = quantity,
                referenceNote = note.trim(),
                targetLocation = nextLocation
            )
        )
        if (nextStock <= item.reorderLevel) {
            authDao.insertNotification(
                NotificationEntity(
                    factoryId = factoryId,
                    title = "Low Stock Alert: ${item.name}",
                    message = "Stock at ${ErpCalculators.round2(nextStock)} ${item.unitOfMeasure} (Reorder: ${item.reorderLevel}).",
                    severity = "WARNING"
                )
            )
        }
        logAction(factoryId, actorEmail, actorRole, "INVENTORY", "STOCK_${type.name}", "${item.name}: $quantity ${item.unitOfMeasure}")
        return Result.success(Unit)
    }

    suspend fun saveIeBulletin(bulletin: IeBulletinEntity, actorEmail: String, actorRole: String) {
        opsDao.insertIeBulletin(bulletin)
        logAction(bulletin.factoryId, actorEmail, actorRole, "IE", "SAVE_BULLETIN", "${bulletin.styleName} SMV ${bulletin.totalSmv}")
    }

    suspend fun deleteIeBulletin(id: Long, factoryId: Long) = opsDao.deleteIeBulletin(id, factoryId)

    suspend fun saveQualityInspection(inspection: QualityInspectionEntity, actorEmail: String, actorRole: String) {
        opsDao.insertQualityInspection(inspection)
        if (!inspection.passed) {
            authDao.insertNotification(
                NotificationEntity(
                    factoryId = inspection.factoryId,
                    title = "QA Inspection Failed: ${inspection.poNumber}",
                    message = "${inspection.stage} failed with ${inspection.defectiveQty}/${inspection.sampleSize} defects (${inspection.defectCategory}).",
                    severity = "CRITICAL"
                )
            )
        }
        logAction(
            inspection.factoryId,
            actorEmail,
            actorRole,
            "QUALITY",
            "INSPECTION",
            "${inspection.poNumber} ${inspection.stage}: ${if (inspection.passed) "PASS" else "FAIL"}"
        )
    }

    // --- Commercial, HR, Finance ---
    fun observeCommercialDocs(factoryId: Long) = adminDao.observeCommercialDocs(factoryId)
    fun observeEmployees(factoryId: Long) = adminDao.observeEmployees(factoryId)
    fun observeFinanceTransactions(factoryId: Long) = adminDao.observeFinanceTransactions(factoryId)

    suspend fun saveCommercialDoc(doc: CommercialDocEntity, actorEmail: String, actorRole: String) {
        adminDao.insertCommercialDoc(doc)
        logAction(doc.factoryId, actorEmail, actorRole, "COMMERCIAL", "SAVE_DOC", "${doc.docType} ${doc.docNumber}")
    }

    suspend fun advanceCommercialPayment(doc: CommercialDocEntity) {
        val next = when (doc.paymentStatus) {
            "PENDING" -> "LC_OPENED"
            "LC_OPENED" -> "DOC_SUBMITTED"
            "DOC_SUBMITTED" -> "PAID"
            else -> "PAID"
        }
        adminDao.updateCommercialDoc(doc.copy(paymentStatus = next))
    }

    suspend fun saveEmployee(employee: EmployeeEntity, actorEmail: String, actorRole: String) {
        adminDao.insertEmployee(employee)
        logAction(employee.factoryId, actorEmail, actorRole, "HR", "SAVE_EMPLOYEE", "${employee.employeeCode} ${employee.fullName}")
    }

    suspend fun cycleAttendance(employee: EmployeeEntity) {
        val next = when (employee.attendanceStatus) {
            "PRESENT" -> "LATE"
            "LATE" -> "LEAVE"
            "LEAVE" -> "ABSENT"
            else -> "PRESENT"
        }
        val nextLeave = if (next == "LEAVE" && employee.leaveBalanceDays > 0) {
            employee.leaveBalanceDays - 1
        } else employee.leaveBalanceDays
        adminDao.updateEmployee(employee.copy(attendanceStatus = next, leaveBalanceDays = nextLeave))
    }

    suspend fun saveFinanceTransaction(tx: FinanceTransactionEntity, actorEmail: String, actorRole: String) {
        adminDao.insertFinanceTransaction(tx)
        logAction(tx.factoryId, actorEmail, actorRole, "FINANCE", "RECORD_${tx.txType}", "${tx.referenceCode} $${tx.amountUsd}")
    }

    suspend fun toggleTransactionSettlement(tx: FinanceTransactionEntity) {
        val next = if (tx.status == "SETTLED") "PENDING" else "SETTLED"
        adminDao.updateFinanceTransaction(tx.copy(status = next))
    }

    suspend fun logAction(
        factoryId: Long,
        actorEmail: String,
        actorRole: String,
        module: String,
        action: String,
        details: String,
        isAiAction: Boolean = false
    ) {
        authDao.insertAuditLog(
            AuditLogEntity(
                factoryId = factoryId,
                actorEmail = actorEmail,
                actorRole = actorRole,
                module = module,
                action = action,
                details = details,
                isAiAction = isAiAction
            )
        )
    }

    /**
     * Explicitly triggered ONLY when user taps "Create Interactive Sample Workspace" during onboarding.
     * Populates realistic garment manufacturing records scoped strictly to the newly created factoryId.
     */
    suspend fun populateSampleWorkspace(factoryId: Long, actorEmail: String, actorRole: String) {
        val now = System.currentTimeMillis()
        val dayMs = TimeUnit.DAYS.toMillis(1)

        authDao.insertUnit(ProductionUnitEntity(factoryId = factoryId, unitName = "Unit 1 - Knit Floor", unitType = FactoryType.KNIT.name, lineCount = 12, capacityPerDay = 18000))
        authDao.insertUnit(ProductionUnitEntity(factoryId = factoryId, unitName = "Unit 2 - Sweater Linking", unitType = FactoryType.SWEATER.name, lineCount = 8, capacityPerDay = 6500))
        authDao.insertDepartment(DepartmentEntity(factoryId = factoryId, name = "Merchandising", headName = "Nadia Karim", targetHeadcount = 14))
        authDao.insertDepartment(DepartmentEntity(factoryId = factoryId, name = "Industrial Engineering", headName = "Tariq Hasan", targetHeadcount = 8))
        authDao.insertDepartment(DepartmentEntity(factoryId = factoryId, name = "Quality Assurance", headName = "Rashed Chowdhury", targetHeadcount = 22))

        merchDao.insertBuyer(BuyerEntity(factoryId = factoryId, name = "Nordic Apparel AB", country = "Sweden", contactEmail = "sourcing@nordicapparel.se", paymentTerms = "LC 60 Days"))
        merchDao.insertBuyer(BuyerEntity(factoryId = factoryId, name = "Atelier Metro", country = "France", contactEmail = "orders@ateliermetro.fr", paymentTerms = "TT 30 Days"))
        merchDao.insertSupplier(SupplierEntity(factoryId = factoryId, name = "Delta Spinning Mills", category = "YARN", contactEmail = "sales@deltaspinning.com", leadTimeDays = 14))
        merchDao.insertSupplier(SupplierEntity(factoryId = factoryId, name = "YKK Fasteners BD", category = "TRIMS", contactEmail = "orders@ykk-supply.com", leadTimeDays = 7))

        val po1Id = merchDao.insertOrder(
            OrderEntity(
                factoryId = factoryId,
                poNumber = "PO-1001",
                styleName = "Men's Combed Polo",
                buyerName = "Nordic Apparel AB",
                garmentType = FactoryType.KNIT.name,
                quantity = 25000,
                unitPriceUsd = 6.45,
                exFactoryDateEpochMs = now + 18 * dayMs,
                status = OrderStatus.IN_PRODUCTION.name,
                sampleApproved = true,
                fabricApproved = true,
                trimsApproved = true,
                notes = "180 GSM Pique Knit, Navy & Heather Grey"
            )
        )
        merchDao.insertOrder(
            OrderEntity(
                factoryId = factoryId,
                poNumber = "PO-1002",
                styleName = "12GG Merino Crew Sweater",
                buyerName = "Atelier Metro",
                garmentType = FactoryType.SWEATER.name,
                quantity = 12000,
                unitPriceUsd = 11.80,
                exFactoryDateEpochMs = now + 5 * dayMs,
                status = OrderStatus.DELAYED.name,
                sampleApproved = true,
                fabricApproved = false,
                trimsApproved = true,
                notes = "Linking bottleneck — pending lab dip approval"
            )
        )
        merchDao.insertTnaMilestone(TnaMilestoneEntity(factoryId = factoryId, orderId = po1Id, poNumber = "PO-1001", milestoneName = "Proto & PP Sample", dueDateEpochMs = now - 5 * dayMs, isCompleted = true, completedAtEpochMs = now - 4 * dayMs))
        merchDao.insertTnaMilestone(TnaMilestoneEntity(factoryId = factoryId, orderId = po1Id, poNumber = "PO-1001", milestoneName = "Bulk Fabric In-House", dueDateEpochMs = now + 2 * dayMs, isCompleted = false))
        merchDao.insertTnaMilestone(TnaMilestoneEntity(factoryId = factoryId, orderId = po1Id, poNumber = "PO-1001", milestoneName = "Final AQL Inspection", dueDateEpochMs = now + 15 * dayMs, isCompleted = false))

        merchDao.insertCosting(
            CostingEntity(
                factoryId = factoryId,
                poNumber = "PO-1001",
                styleName = "Men's Combed Polo",
                currency = "USD",
                exchangeRateBdt = 119.5,
                exchangeRateEur = 0.92,
                fabricCost = 2.45,
                yarnCost = 0.40,
                trimsCost = 0.55,
                accessoriesCost = 0.25,
                cmCost = 1.15,
                washingCost = 0.18,
                printingCost = 0.12,
                embroideryCost = 0.20,
                packingCost = 0.22,
                commercialCost = 0.15,
                otherExpenses = 0.08,
                profitMarginPct = 12.0,
                quantity = 25000,
                totalCost = 143750.0,
                costPerPiece = 5.75,
                fobPerPiece = 6.44,
                profitPerPiece = 0.69
            )
        )

        merchDao.insertFabricConsumption(
            FabricConsumptionEntity(
                factoryId = factoryId,
                poNumber = "PO-1001",
                styleName = "Men's Combed Polo",
                garmentType = FactoryType.KNIT.name,
                fabricType = "180 GSM Pique Knit",
                bodyLengthCm = 72.0,
                chestWidthCm = 52.0,
                sleeveLengthCm = 22.0,
                sleeveWidthCm = 20.0,
                allowanceCm = 4.0,
                gsm = 180.0,
                fabricWidthCm = 0.0,
                wastagePct = 8.0,
                orderQty = 25000,
                fabricPricePerUnitUsd = 5.20,
                netPerPiece = 0.1726,
                grossPerPiece = 0.1864,
                consumptionPerDozen = 2.24,
                unitLabel = "kg",
                totalFabricRequired = 4660.0,
                totalFabricCostUsd = 24232.0
            )
        )

        opsDao.insertProductionLog(
            ProductionLogEntity(
                factoryId = factoryId,
                poNumber = "PO-1001",
                garmentType = FactoryType.KNIT.name,
                workflowStage = "Sewing",
                unitName = "Unit 1 - Knit Floor",
                lineName = "Line K-04",
                targetQty = 1400,
                actualQty = 1260,
                operators = 32,
                workingMinutes = 480.0,
                smv = 8.4,
                efficiencyPct = 68.91,
                remarks = "Steady line balance"
            )
        )
        opsDao.insertProductionLog(
            ProductionLogEntity(
                factoryId = factoryId,
                poNumber = "PO-1002",
                garmentType = FactoryType.SWEATER.name,
                workflowStage = "Linking",
                unitName = "Unit 2 - Sweater Linking",
                lineName = "Linking Sec-B",
                targetQty = 650,
                actualQty = 520,
                operators = 24,
                workingMinutes = 480.0,
                smv = 13.5,
                efficiencyPct = 60.94,
                remarks = "Collar linking re-check"
            )
        )

        opsDao.insertInventoryItem(InventoryItemEntity(factoryId = factoryId, sku = "FAB-180-NVY", name = "180 GSM Pique Navy", category = "FABRIC", unitOfMeasure = "kg", currentStock = 1450.0, reorderLevel = 600.0, unitCostUsd = 5.20, warehouseLocation = "Store A - Rack 3", supplierName = "Delta Spinning Mills"))
        opsDao.insertInventoryItem(InventoryItemEntity(factoryId = factoryId, sku = "TRM-BTN-04", name = "4-Hole Pearl Button", category = "TRIMS", unitOfMeasure = "gross", currentStock = 85.0, reorderLevel = 120.0, unitCostUsd = 3.10, warehouseLocation = "Trims Vault 1", supplierName = "YKK Fasteners BD"))
        opsDao.insertInventoryItem(InventoryItemEntity(factoryId = factoryId, sku = "YRN-MER-12", name = "2/30 Merino Wool Yarn", category = "YARN", unitOfMeasure = "kg", currentStock = 310.0, reorderLevel = 400.0, unitCostUsd = 14.50, warehouseLocation = "Yarn Shed 2", supplierName = "Delta Spinning Mills"))

        opsDao.insertIeBulletin(IeBulletinEntity(factoryId = factoryId, styleName = "Men's Combed Polo", garmentType = FactoryType.KNIT.name, operationCount = 14, totalSmv = 8.4, operators = 32, workingMinutes = 480.0, targetEfficiencyPct = 72.0, targetOutput = 1317, requiredMachines = 30))

        opsDao.insertQualityInspection(QualityInspectionEntity(factoryId = factoryId, poNumber = "PO-1001", stage = InspectionStage.INLINE.name, aqlLevel = "AQL 2.5", sampleSize = 200, defectiveQty = 3, criticalDefects = 0, majorDefects = 2, minorDefects = 1, defectCategory = "Skip Stitch", passed = true, inspectorName = "Sadia Akter"))
        opsDao.insertQualityInspection(QualityInspectionEntity(factoryId = factoryId, poNumber = "PO-1002", stage = InspectionStage.FINAL_AQL.name, aqlLevel = "AQL 1.5", sampleSize = 315, defectiveQty = 11, criticalDefects = 1, majorDefects = 6, minorDefects = 4, defectCategory = "Linking Hole", passed = false, inspectorName = "Rashed Chowdhury"))

        adminDao.insertCommercialDoc(CommercialDocEntity(factoryId = factoryId, poNumber = "PO-1001", docType = CommercialDocType.LC.name, docNumber = "LC-884920", bankOrCarrier = "Standard Chartered", amountUsd = 161250.0, paymentStatus = "LC_OPENED", shipmentDateEpochMs = now + 18 * dayMs))
        adminDao.insertEmployee(EmployeeEntity(factoryId = factoryId, employeeCode = "EMP-101", fullName = "Ariful Islam", departmentName = "Production", designation = "Line Supervisor", roleTitle = UserRole.PRODUCTION_MANAGER.label, basicSalaryUsd = 420.0, overtimeUsd = 45.0, deductionsUsd = 10.0, attendanceStatus = "PRESENT", leaveBalanceDays = 12))
        adminDao.insertEmployee(EmployeeEntity(factoryId = factoryId, employeeCode = "EMP-102", fullName = "Nadia Karim", departmentName = "Merchandising", designation = "Sr. Merchandiser", roleTitle = UserRole.MERCHANDISER.label, basicSalaryUsd = 680.0, overtimeUsd = 0.0, deductionsUsd = 0.0, attendanceStatus = "PRESENT", leaveBalanceDays = 14))

        adminDao.insertFinanceTransaction(FinanceTransactionEntity(factoryId = factoryId, txType = FinanceTxType.RECEIVABLE.name, category = "Export LC", referenceCode = "LC-884920", description = "Nordic Apparel AB PO-1001", amountUsd = 161250.0, status = "PENDING"))
        adminDao.insertFinanceTransaction(FinanceTransactionEntity(factoryId = factoryId, txType = FinanceTxType.EXPENSE.name, category = "Raw Material", referenceCode = "INV-2041", description = "Delta Spinning Yarn Batch", amountUsd = 42800.0, status = "SETTLED"))
        adminDao.insertFinanceTransaction(FinanceTransactionEntity(factoryId = factoryId, txType = FinanceTxType.INCOME.name, category = "Export Realized", referenceCode = "EXP-9910", description = "Previous Woven Shipment", amountUsd = 94500.0, status = "SETTLED"))

        authDao.insertNotification(
            NotificationEntity(
                factoryId = factoryId,
                title = "Low Stock: 4-Hole Pearl Button & Merino Yarn",
                message = "2 inventory SKUs are below reorder threshold.",
                severity = "WARNING"
            )
        )
        logAction(factoryId, actorEmail, actorRole, "WORKSPACE", "SEED_SAMPLE", "Initialized sample factory workspace")
    }
}
