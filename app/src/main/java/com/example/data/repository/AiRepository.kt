package com.example.data.repository

import com.example.data.local.*
import com.example.domain.ErpCalculators
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AiAgentResponse(
    val title: String,
    val body: String,
    val requiresConfirmation: Boolean = false,
    val suggestedActionLabel: String? = null,
    val pendingActionSummary: String? = null
)

interface AiRepository {
    val isLiveGeminiConnected: Boolean
    suspend fun queryErpAssistant(
        factoryId: Long,
        actorEmail: String,
        actorRole: String,
        prompt: String
    ): AiAgentResponse

    suspend fun executeConfirmedAction(
        factoryId: Long,
        actorEmail: String,
        actorRole: String,
        actionSummary: String
    ): String
}

/**
 * Placeholder implementation used when Firebase AI Logic is not enabled.
 * Reads ONLY authorized tenant records from Room for [factoryId] — never invents business data
 * and logs every query to AuditLogEntity.
 */
class PlaceholderAiRepository(private val db: MerchaiDatabase) : AiRepository {
    override val isLiveGeminiConnected: Boolean = false

    private val merchDao = db.merchandisingDao()
    private val opsDao = db.operationsDao()
    private val adminDao = db.adminFinanceDao()
    private val authDao = db.authFactoryDao()

    override suspend fun queryErpAssistant(
        factoryId: Long,
        actorEmail: String,
        actorRole: String,
        prompt: String
    ): AiAgentResponse {
        val q = prompt.trim().lowercase()
        val orders = merchDao.getOrdersList(factoryId)
        val costings = merchDao.getCostingsList(factoryId)
        val prodLogs = opsDao.getProductionLogsList(factoryId)
        val inventory = opsDao.getInventoryList(factoryId)
        val inspections = opsDao.getQualityInspectionsList(factoryId)
        val finance = adminDao.getFinanceTransactionsList(factoryId)

        val consumptions = merchDao.getFabricConsumptionsList(factoryId)

        val response = when {
            "consumption" in q || ("fabric" in q && "approval" !in q) -> {
                val body = if (consumptions.isEmpty()) {
                    "No saved fabric consumption sheets found for this factory. Calculate one in Merchandising > Consumption."
                } else {
                    buildString {
                        appendLine("Fabric Consumption Analysis (${consumptions.size} saved style(s)):")
                        consumptions.take(5).forEach { c ->
                            appendLine("• ${c.poNumber} (${c.styleName} • ${c.fabricType}): ${c.grossPerPiece} ${c.unitLabel}/pc (${c.consumptionPerDozen} ${c.unitLabel}/doz) | Order ${c.orderQty} pcs -> Total ${c.totalFabricRequired} ${c.unitLabel} ($${c.totalFabricCostUsd})")
                        }
                    }
                }
                AiAgentResponse(title = "Fabric Consumption Analysis", body = body)
            }

            "delayed" in q || "risk" in q || "shipment" in q -> {
                val now = System.currentTimeMillis()
                val delayed = orders.filter {
                    it.status == OrderStatus.DELAYED.name ||
                        (!it.fabricApproved && it.exFactoryDateEpochMs - now < 10L * 86400_000L && it.status != OrderStatus.SHIPPED.name)
                }
                val body = if (delayed.isEmpty()) {
                    "No delayed or at-risk orders found in your factory workspace (${orders.size} total orders checked)."
                } else {
                    val fmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                    buildString {
                        appendLine("Detected ${delayed.size} order(s) with delay or shipment risk:")
                        delayed.forEach { o ->
                            val riskReason = buildList {
                                if (o.status == OrderStatus.DELAYED.name) add("Marked DELAYED")
                                if (!o.fabricApproved) add("Pending Fabric Approval")
                                if (!o.trimsApproved) add("Pending Trims Approval")
                            }.joinToString(", ").ifBlank { "Tight Ex-Factory Window" }
                            appendLine("• ${o.poNumber} — ${o.styleName} (${o.buyerName}) | Qty: ${o.quantity} | Ex-Factory: ${fmt.format(Date(o.exFactoryDateEpochMs))} | Risk: $riskReason")
                        }
                    }
                }
                AiAgentResponse(title = "Order Delay & Shipment Risk Analysis", body = body)
            }

            "fob" in q || "cost" in q -> {
                val poMatch = Regex("po-?\\d+", RegexOption.IGNORE_CASE).find(prompt)?.value?.uppercase()
                val matched = if (poMatch != null) {
                    costings.filter { it.poNumber.equals(poMatch, ignoreCase = true) }
                } else costings
                val body = if (matched.isEmpty()) {
                    "No saved costing records matched${if (poMatch != null) " $poMatch" else ""} in your factory database. Create a costing sheet in the Costing module first."
                } else {
                    buildString {
                        matched.take(5).forEach { c ->
                            appendLine("• ${c.poNumber} (${c.styleName}): Cost/pc ${c.currency} ${c.costPerPiece}, Profit ${c.profitMarginPct}% (${c.currency} ${c.profitPerPiece}/pc), FOB ${c.currency} ${c.fobPerPiece}/pc, Batch Total ${c.currency} ${ErpCalculators.round2(c.fobPerPiece * c.quantity)}")
                        }
                    }
                }
                AiAgentResponse(title = "Costing & FOB Analysis", body = body)
            }

            "production" in q || "efficiency" in q || "today" in q -> {
                val body = if (prodLogs.isEmpty()) {
                    "No production logs recorded yet for this factory."
                } else {
                    val totalTarget = prodLogs.sumOf { it.targetQty }
                    val totalActual = prodLogs.sumOf { it.actualQty }
                    val avgEff = ErpCalculators.round2(prodLogs.map { it.efficiencyPct }.average())
                    buildString {
                        appendLine("Production Summary across ${prodLogs.size} floor entries:")
                        appendLine("• Target Output: $totalTarget pcs | Actual Output: $totalActual pcs | Avg Efficiency: $avgEff%")
                        prodLogs.take(5).forEach { l ->
                            appendLine("• ${l.poNumber} [${l.garmentType} - ${l.workflowStage}] ${l.lineName}: ${l.actualQty}/${l.targetQty} (${l.efficiencyPct}%)")
                        }
                    }
                }
                AiAgentResponse(title = "Production Performance Analysis", body = body)
            }

            "fabric" in q || "approval" in q -> {
                val pending = orders.filter { !it.fabricApproved || !it.trimsApproved || !it.sampleApproved }
                val body = if (pending.isEmpty()) {
                    "All active orders have Sample, Fabric, and Trims approvals completed."
                } else {
                    buildString {
                        appendLine("${pending.size} order(s) have pending approvals:")
                        pending.forEach { o ->
                            val flags = listOfNotNull(
                                if (!o.sampleApproved) "Sample" else null,
                                if (!o.fabricApproved) "Fabric" else null,
                                if (!o.trimsApproved) "Trims" else null
                            ).joinToString(", ")
                            appendLine("• ${o.poNumber} (${o.buyerName}): Pending $flags")
                        }
                    }
                }
                AiAgentResponse(title = "Pending Merchandising Approvals", body = body)
            }

            "stock" in q || "inventory" in q || "forecast" in q -> {
                val low = inventory.filter { it.currentStock <= it.reorderLevel }
                val totalVal = ErpCalculators.round2(inventory.sumOf { it.currentStock * it.unitCostUsd })
                val body = buildString {
                    appendLine("Inventory Snapshot: ${inventory.size} SKUs tracked (Total Stock Value: $${totalVal}).")
                    if (low.isEmpty()) {
                        appendLine("All SKUs are above reorder thresholds.")
                    } else {
                        appendLine("Low Stock Alerts (${low.size} SKUs):")
                        low.forEach { item ->
                            val suggestedOrder = ErpCalculators.round2((item.reorderLevel * 2.0) - item.currentStock)
                            appendLine("• ${item.sku} ${item.name}: ${item.currentStock} ${item.unitOfMeasure} (Reorder ${item.reorderLevel}) -> Forecast Replenishment: +$suggestedOrder ${item.unitOfMeasure}")
                        }
                    }
                }
                AiAgentResponse(title = "Inventory & Replenishment Forecast", body = body)
            }

            "email" in q || "buyer" in q || "draft" in q -> {
                val targetOrder = orders.firstOrNull { it.status == OrderStatus.DELAYED.name } ?: orders.firstOrNull()
                val body = if (targetOrder == null) {
                    "No orders exist in your workspace to reference in a buyer email."
                } else {
                    buildString {
                        appendLine("Subject: Production & Shipment Update — ${targetOrder.poNumber} (${targetOrder.styleName})")
                        appendLine()
                        appendLine("Dear ${targetOrder.buyerName} Sourcing Team,")
                        appendLine("We are writing to share a verified ERP status update for ${targetOrder.poNumber} (${targetOrder.styleName}, ${targetOrder.quantity} pcs).")
                        appendLine("Current Stage: ${targetOrder.status}. Fabric Approved: ${if (targetOrder.fabricApproved) "Yes" else "Pending"}.")
                        appendLine("Please confirm your feedback so our merchandising and production teams stay aligned with the ex-factory schedule.")
                        appendLine()
                        appendLine("Best regards,\nMerchandising Desk")
                    }
                }
                AiAgentResponse(
                    title = "Buyer Email Draft",
                    body = body,
                    requiresConfirmation = targetOrder != null,
                    suggestedActionLabel = "Log Email Draft to Audit & Notifications",
                    pendingActionSummary = "Logged buyer email draft for ${targetOrder?.poNumber ?: "workspace"}"
                )
            }

            else -> {
                val failedQa = inspections.count { !it.passed }
                val income = ErpCalculators.round2(finance.filter { it.txType == FinanceTxType.INCOME.name }.sumOf { it.amountUsd })
                val expense = ErpCalculators.round2(finance.filter { it.txType == FinanceTxType.EXPENSE.name }.sumOf { it.amountUsd })
                val body = buildString {
                    appendLine("Factory Workspace Overview (verified from local ERP database):")
                    appendLine("• Orders: ${orders.size} total (${orders.count { it.status == OrderStatus.DELAYED.name }} delayed)")
                    appendLine("• Costing Sheets: ${costings.size} saved")
                    appendLine("• Production Logs: ${prodLogs.size} entries")
                    appendLine("• Inventory SKUs: ${inventory.size} (${inventory.count { it.currentStock <= it.reorderLevel }} low-stock alerts)")
                    appendLine("• QA Inspections: ${inspections.size} ($failedQa failed)")
                    appendLine("• Realized Cash Flow: Income $$income | Expense $$expense")
                    appendLine()
                    appendLine("Try asking: \"Show all delayed orders\", \"Calculate FOB of PO-1001\", \"Show today's production\", \"Pending fabric approvals\", \"Inventory forecast\", or \"Prepare a buyer email\".")
                }
                AiAgentResponse(title = "MERCHAI Intelligence Summary", body = body)
            }
        }

        authDao.insertAuditLog(
            AuditLogEntity(
                factoryId = factoryId,
                actorEmail = actorEmail,
                actorRole = actorRole,
                module = "MERCHAI_AI",
                action = "AI_QUERY_PLACEHOLDER",
                details = "Prompt: \"${prompt.take(120)}\" -> ${response.title}",
                isAiAction = true
            )
        )
        return response
    }

    override suspend fun executeConfirmedAction(
        factoryId: Long,
        actorEmail: String,
        actorRole: String,
        actionSummary: String
    ): String {
        authDao.insertNotification(
            NotificationEntity(
                factoryId = factoryId,
                title = "AI Action Confirmed",
                message = actionSummary,
                severity = "INFO"
            )
        )
        authDao.insertAuditLog(
            AuditLogEntity(
                factoryId = factoryId,
                actorEmail = actorEmail,
                actorRole = actorRole,
                module = "MERCHAI_AI",
                action = "AI_CONFIRMED_ACTION",
                details = actionSummary,
                isAiAction = true
            )
        )
        return "Confirmed & logged: $actionSummary"
    }
}
