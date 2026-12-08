package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class FactoryType(val label: String) {
    KNIT("Knit"),
    WOVEN("Woven"),
    SWEATER("Sweater"),
    COMBINED("Combined Factory")
}

enum class FactoryStatus(val label: String) {
    ACTIVE("Active"),
    PENDING_APPROVAL("Pending Approval"),
    SUSPENDED("Suspended")
}

enum class UserRole(val label: String) {
    SUPER_ADMIN("Super Admin"),
    FACTORY_OWNER("Factory Owner"),
    MERCHANDISER("Merchandiser"),
    PRODUCTION_MANAGER("Production Manager"),
    IE_ENGINEER("Industrial Engineer"),
    QUALITY_MANAGER("Quality Manager"),
    COMMERCIAL_OFFICER("Commercial Officer"),
    INVENTORY_MANAGER("Inventory Manager"),
    HR_MANAGER("HR Manager"),
    ACCOUNTS_MANAGER("Accounts Manager")
}

enum class OrderStatus(val label: String) {
    INQUIRY("Buyer Inquiry"),
    SAMPLE_DEV("Sample Dev"),
    SAMPLE_APPROVED("Sample Approved"),
    FABRIC_BOOKING("Fabric Booking"),
    TRIMS_BOOKING("Trims Booking"),
    IN_PRODUCTION("In Production"),
    QUALITY_HOLD("Quality Hold"),
    SHIPPED("Shipped"),
    DELAYED("Delayed")
}

enum class InventoryCategory(val label: String) {
    FABRIC("Fabric"),
    YARN("Yarn"),
    TRIMS("Trims"),
    ACCESSORIES("Accessories")
}

enum class StockMovementType(val label: String) {
    RECEIVE("Receive"),
    ISSUE("Issue"),
    ADJUST("Adjust"),
    TRANSFER("Transfer")
}

enum class InspectionStage(val label: String) {
    FABRIC("Fabric Inspection"),
    CUTTING("Cutting Quality"),
    INLINE("Inline Inspection"),
    ENDLINE("Endline Inspection"),
    FINAL_AQL("Final AQL")
}

enum class CommercialDocType(val label: String) {
    LC("Letter of Credit (LC)"),
    EXP("Export Form (EXP)"),
    COMMERCIAL_INVOICE("Commercial Invoice"),
    PACKING_LIST("Packing List"),
    BILL_OF_LADING("Shipment B/L")
}

enum class FinanceTxType(val label: String) {
    INCOME("Income"),
    EXPENSE("Expense"),
    PAYABLE("Accounts Payable"),
    RECEIVABLE("Accounts Receivable")
}

@Entity(tableName = "factories")
data class FactoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val factoryType: String,
    val country: String,
    val address: String,
    val status: String = FactoryStatus.ACTIVE.name,
    val isApproved: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true), Index(value = ["factoryId"])]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val fullName: String,
    val email: String,
    val passwordHash: String,
    val passwordSalt: String,
    val role: String,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "production_units", indices = [Index(value = ["factoryId"])])
data class ProductionUnitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val unitName: String,
    val unitType: String,
    val lineCount: Int,
    val capacityPerDay: Int
)

@Entity(tableName = "departments", indices = [Index(value = ["factoryId"])])
data class DepartmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val name: String,
    val headName: String,
    val targetHeadcount: Int
)

@Entity(tableName = "buyers", indices = [Index(value = ["factoryId"])])
data class BuyerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val name: String,
    val country: String,
    val contactEmail: String,
    val paymentTerms: String
)

@Entity(tableName = "suppliers", indices = [Index(value = ["factoryId"])])
data class SupplierEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val name: String,
    val category: String,
    val contactEmail: String,
    val leadTimeDays: Int
)

@Entity(tableName = "orders", indices = [Index(value = ["factoryId"])])
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val poNumber: String,
    val styleName: String,
    val buyerName: String,
    val garmentType: String,
    val quantity: Int,
    val unitPriceUsd: Double,
    val exFactoryDateEpochMs: Long,
    val status: String,
    val sampleApproved: Boolean = false,
    val fabricApproved: Boolean = false,
    val trimsApproved: Boolean = false,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tna_milestones", indices = [Index(value = ["factoryId"]), Index(value = ["orderId"])])
data class TnaMilestoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val orderId: Long,
    val poNumber: String,
    val milestoneName: String,
    val dueDateEpochMs: Long,
    val isCompleted: Boolean = false,
    val completedAtEpochMs: Long? = null
)

@Entity(tableName = "costings", indices = [Index(value = ["factoryId"])])
data class CostingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val poNumber: String,
    val styleName: String,
    val currency: String,
    val exchangeRateBdt: Double,
    val exchangeRateEur: Double,
    val fabricCost: Double,
    val yarnCost: Double,
    val trimsCost: Double,
    val accessoriesCost: Double,
    val cmCost: Double,
    val washingCost: Double,
    val printingCost: Double,
    val embroideryCost: Double,
    val packingCost: Double,
    val commercialCost: Double,
    val otherExpenses: Double,
    val profitMarginPct: Double,
    val quantity: Int,
    val totalCost: Double,
    val costPerPiece: Double,
    val fobPerPiece: Double,
    val profitPerPiece: Double,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "fabric_consumptions", indices = [Index(value = ["factoryId"])])
data class FabricConsumptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val poNumber: String,
    val styleName: String,
    val garmentType: String,
    val fabricType: String,
    val bodyLengthCm: Double,
    val chestWidthCm: Double,
    val sleeveLengthCm: Double,
    val sleeveWidthCm: Double,
    val allowanceCm: Double,
    val gsm: Double,
    val fabricWidthCm: Double,
    val wastagePct: Double,
    val orderQty: Int,
    val fabricPricePerUnitUsd: Double,
    val netPerPiece: Double,
    val grossPerPiece: Double,
    val consumptionPerDozen: Double,
    val unitLabel: String,
    val totalFabricRequired: Double,
    val totalFabricCostUsd: Double,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "production_logs", indices = [Index(value = ["factoryId"])])
data class ProductionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val poNumber: String,
    val garmentType: String,
    val workflowStage: String,
    val unitName: String,
    val lineName: String,
    val targetQty: Int,
    val actualQty: Int,
    val operators: Int,
    val workingMinutes: Double,
    val smv: Double,
    val efficiencyPct: Double,
    val logDateEpochMs: Long = System.currentTimeMillis(),
    val remarks: String = ""
)

@Entity(tableName = "inventory_items", indices = [Index(value = ["factoryId"])])
data class InventoryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val sku: String,
    val name: String,
    val category: String,
    val unitOfMeasure: String,
    val currentStock: Double,
    val reorderLevel: Double,
    val unitCostUsd: Double,
    val warehouseLocation: String,
    val supplierName: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "stock_movements", indices = [Index(value = ["factoryId"])])
data class StockMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val itemId: Long,
    val itemName: String,
    val movementType: String,
    val quantityDelta: Double,
    val referenceNote: String,
    val targetLocation: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ie_bulletins", indices = [Index(value = ["factoryId"])])
data class IeBulletinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val styleName: String,
    val garmentType: String,
    val operationCount: Int,
    val totalSmv: Double,
    val operators: Int,
    val workingMinutes: Double,
    val targetEfficiencyPct: Double,
    val targetOutput: Int,
    val requiredMachines: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "quality_inspections", indices = [Index(value = ["factoryId"])])
data class QualityInspectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val poNumber: String,
    val stage: String,
    val aqlLevel: String,
    val sampleSize: Int,
    val defectiveQty: Int,
    val criticalDefects: Int,
    val majorDefects: Int,
    val minorDefects: Int,
    val defectCategory: String,
    val passed: Boolean,
    val inspectorName: String,
    val inspectedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "commercial_docs", indices = [Index(value = ["factoryId"])])
data class CommercialDocEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val poNumber: String,
    val docType: String,
    val docNumber: String,
    val bankOrCarrier: String,
    val amountUsd: Double,
    val paymentStatus: String,
    val shipmentDateEpochMs: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "employees", indices = [Index(value = ["factoryId"])])
data class EmployeeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val employeeCode: String,
    val fullName: String,
    val departmentName: String,
    val designation: String,
    val roleTitle: String,
    val basicSalaryUsd: Double,
    val overtimeUsd: Double,
    val deductionsUsd: Double,
    val attendanceStatus: String,
    val leaveBalanceDays: Int
)

@Entity(tableName = "finance_transactions", indices = [Index(value = ["factoryId"])])
data class FinanceTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val txType: String,
    val category: String,
    val referenceCode: String,
    val description: String,
    val amountUsd: Double,
    val status: String,
    val txDateEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs", indices = [Index(value = ["factoryId"])])
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val actorEmail: String,
    val actorRole: String,
    val module: String,
    val action: String,
    val details: String,
    val isAiAction: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notifications", indices = [Index(value = ["factoryId"])])
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factoryId: Long,
    val title: String,
    val message: String,
    val severity: String,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "platform_settings")
data class PlatformSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val bdtPerUsd: Double = 119.5,
    val eurPerUsd: Double = 0.92,
    val maintenanceMode: Boolean = false,
    val defaultTrialDays: Int = 14,
    val updatedAt: Long = System.currentTimeMillis()
)
