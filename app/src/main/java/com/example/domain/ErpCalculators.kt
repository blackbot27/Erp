package com.example.domain

import kotlin.math.ceil
import kotlin.math.roundToInt

enum class CurrencyCode(val symbol: String, val label: String) {
    USD("$", "USD ($)"),
    BDT("৳", "BDT (৳)"),
    EUR("€", "EUR (€)")
}

data class CostingInput(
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
    val currency: CurrencyCode,
    val bdtPerUsd: Double,
    val eurPerUsd: Double
)

data class CostingCalculation(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val totalBatchCost: Double = 0.0,
    val costPerPiece: Double = 0.0,
    val profitPerPiece: Double = 0.0,
    val fobPerPiece: Double = 0.0,
    val totalFobValue: Double = 0.0,
    val effectiveMarginPct: Double = 0.0
)

data class IeCalculationInput(
    val outputPieces: Int,
    val smv: Double,
    val operators: Int,
    val workingMinutes: Double,
    val targetEfficiencyPct: Double,
    val operationSmvForMachine: Double = 0.0
)

data class IeCalculationResult(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val earnedMinutes: Double = 0.0,
    val availableMinutes: Double = 0.0,
    val efficiencyPct: Double = 0.0,
    val targetOutputPerShift: Int = 0,
    val targetOutputPerHour: Int = 0,
    val requiredMachines: Int = 0
)

object ErpCalculators {

    fun calculateCosting(input: CostingInput): CostingCalculation {
        val components = listOf(
            input.fabricCost,
            input.yarnCost,
            input.trimsCost,
            input.accessoriesCost,
            input.cmCost,
            input.washingCost,
            input.printingCost,
            input.embroideryCost,
            input.packingCost,
            input.commercialCost,
            input.otherExpenses
        )
        if (components.any { it < 0.0 || it.isNaN() || it.isInfinite() }) {
            return CostingCalculation(isValid = false, errorMessage = "Cost components cannot be negative.")
        }
        if (input.quantity <= 0) {
            return CostingCalculation(isValid = false, errorMessage = "Order quantity must be greater than zero.")
        }
        if (input.profitMarginPct < 0.0 || input.profitMarginPct >= 100.0) {
            return CostingCalculation(isValid = false, errorMessage = "Profit margin must be between 0% and 99.9%.")
        }
        if (input.bdtPerUsd <= 0.0 || input.eurPerUsd <= 0.0) {
            return CostingCalculation(isValid = false, errorMessage = "Exchange rates must be greater than zero.")
        }

        // Inputs are entered per piece in the selected currency (standard garments costing sheet per garment/piece)
        val costPerPiece = components.sum()
        val profitPerPiece = costPerPiece * (input.profitMarginPct / 100.0)
        val fobPerPiece = costPerPiece + profitPerPiece
        val totalBatchCost = costPerPiece * input.quantity
        val totalFobValue = fobPerPiece * input.quantity
        val effectiveMargin = if (fobPerPiece > 0.0) (profitPerPiece / fobPerPiece) * 100.0 else 0.0

        return CostingCalculation(
            isValid = true,
            totalBatchCost = round2(totalBatchCost),
            costPerPiece = round2(costPerPiece),
            profitPerPiece = round2(profitPerPiece),
            fobPerPiece = round2(fobPerPiece),
            totalFobValue = round2(totalFobValue),
            effectiveMarginPct = round2(effectiveMargin)
        )
    }

    fun convertFromUsd(amountUsd: Double, target: CurrencyCode, bdtPerUsd: Double, eurPerUsd: Double): Double {
        return when (target) {
            CurrencyCode.USD -> round2(amountUsd)
            CurrencyCode.BDT -> round2(amountUsd * bdtPerUsd)
            CurrencyCode.EUR -> round2(amountUsd * eurPerUsd)
        }
    }

    fun convertToUsd(amount: Double, source: CurrencyCode, bdtPerUsd: Double, eurPerUsd: Double): Double {
        return when (source) {
            CurrencyCode.USD -> amount
            CurrencyCode.BDT -> if (bdtPerUsd > 0.0) amount / bdtPerUsd else 0.0
            CurrencyCode.EUR -> if (eurPerUsd > 0.0) amount / eurPerUsd else 0.0
        }
    }

    /**
     * Efficiency (%) = (Total Earned Minutes / Total Available Minutes) x 100
     * Strictly prevents division-by-zero and invalid negative values.
     */
    fun calculateIeMetrics(input: IeCalculationInput): IeCalculationResult {
        if (input.outputPieces < 0) {
            return IeCalculationResult(isValid = false, errorMessage = "Output pieces cannot be negative.")
        }
        if (input.smv <= 0.0 || input.smv.isNaN()) {
            return IeCalculationResult(isValid = false, errorMessage = "SMV must be greater than zero.")
        }
        if (input.operators <= 0) {
            return IeCalculationResult(isValid = false, errorMessage = "Operator count must be greater than zero.")
        }
        if (input.workingMinutes <= 0.0 || input.workingMinutes.isNaN()) {
            return IeCalculationResult(isValid = false, errorMessage = "Working minutes must be greater than zero.")
        }
        if (input.targetEfficiencyPct <= 0.0 || input.targetEfficiencyPct > 150.0) {
            return IeCalculationResult(isValid = false, errorMessage = "Target efficiency must be between 1% and 150%.")
        }

        val earnedMinutes = input.outputPieces * input.smv
        val availableMinutes = input.operators * input.workingMinutes
        if (availableMinutes <= 0.0) {
            return IeCalculationResult(isValid = false, errorMessage = "Total available minutes must exceed zero.")
        }

        val efficiencyPct = (earnedMinutes / availableMinutes) * 100.0
        val targetFraction = input.targetEfficiencyPct / 100.0
        val targetOutputShift = ((availableMinutes * targetFraction) / input.smv).roundToInt()
        val workingHours = input.workingMinutes / 60.0
        val targetOutputHour = if (workingHours > 0.0) (targetOutputShift / workingHours).roundToInt() else 0

        val opSmv = if (input.operationSmvForMachine > 0.0) input.operationSmvForMachine else input.smv
        val requiredMachines = if (targetOutputHour > 0) {
            ceil((targetOutputHour * opSmv) / (60.0 * targetFraction)).toInt().coerceAtLeast(1)
        } else 0

        return IeCalculationResult(
            isValid = true,
            earnedMinutes = round2(earnedMinutes),
            availableMinutes = round2(availableMinutes),
            efficiencyPct = round2(efficiencyPct),
            targetOutputPerShift = targetOutputShift,
            targetOutputPerHour = targetOutputHour,
            requiredMachines = requiredMachines
        )
    }

    fun calculateDefectRatePct(sampleSize: Int, defectiveQty: Int): Double {
        if (sampleSize <= 0 || defectiveQty < 0) return 0.0
        return round2((defectiveQty.toDouble() / sampleSize.toDouble()) * 100.0)
    }

    fun calculateNetPayroll(basic: Double, overtime: Double, deductions: Double): Double {
        return round2((basic + overtime - deductions).coerceAtLeast(0.0))
    }

    fun round2(value: Double): Double {
        if (value.isNaN() || value.isInfinite()) return 0.0
        return (value * 100.0).roundToInt() / 100.0
    }

    fun round4(value: Double): Double {
        if (value.isNaN() || value.isInfinite()) return 0.0
        return (value * 10000.0).roundToInt() / 10000.0
    }

    fun calculateFabricConsumption(input: FabricConsumptionInput): FabricConsumptionResult {
        if (input.bodyLengthCm <= 0.0 || input.chestWidthCm <= 0.0) {
            return FabricConsumptionResult(isValid = false, errorMessage = "Body length and chest width must be greater than zero.")
        }
        if (input.sleeveLengthCm < 0.0 || input.sleeveWidthCm < 0.0 || input.allowanceCm < 0.0) {
            return FabricConsumptionResult(isValid = false, errorMessage = "Sleeve and allowance dimensions cannot be negative.")
        }
        if (input.wastagePct < 0.0 || input.wastagePct >= 100.0) {
            return FabricConsumptionResult(isValid = false, errorMessage = "Wastage must be between 0% and 99.9%.")
        }
        if (input.orderQty <= 0) {
            return FabricConsumptionResult(isValid = false, errorMessage = "Order quantity must be greater than zero.")
        }
        if (input.fabricPricePerUnitUsd < 0.0) {
            return FabricConsumptionResult(isValid = false, errorMessage = "Fabric price cannot be negative.")
        }

        val bodyAreaM2 = ((input.bodyLengthCm + input.allowanceCm) * (input.chestWidthCm + input.allowanceCm) * 2.0) / 10000.0
        val sleeveAreaM2 = if (input.sleeveLengthCm > 0.0 && input.sleeveWidthCm > 0.0) {
            ((input.sleeveLengthCm + input.allowanceCm) * (input.sleeveWidthCm + input.allowanceCm) * 2.0) / 10000.0
        } else 0.0
        val totalPanelAreaM2 = bodyAreaM2 + sleeveAreaM2

        return if (input.isWoven) {
            if (input.fabricWidthCm <= 0.0) {
                return FabricConsumptionResult(isValid = false, errorMessage = "Fabric width (cm) must be greater than zero for woven fabric.")
            }
            val widthMeters = input.fabricWidthCm / 100.0
            val netMetersPerPiece = totalPanelAreaM2 / widthMeters
            val netYardsPerPiece = netMetersPerPiece * 1.0936133
            val grossYardsPerPiece = netYardsPerPiece * (1.0 + input.wastagePct / 100.0)
            val yardsPerDozen = grossYardsPerPiece * 12.0
            val totalYards = grossYardsPerPiece * input.orderQty
            val totalCost = totalYards * input.fabricPricePerUnitUsd
            val costPerPiece = totalCost / input.orderQty

            FabricConsumptionResult(
                isValid = true,
                panelAreaM2 = round4(totalPanelAreaM2),
                netPerPiece = round4(netYardsPerPiece),
                grossPerPiece = round4(grossYardsPerPiece),
                consumptionPerDozen = round2(yardsPerDozen),
                unitLabel = "yd",
                totalFabricRequired = round2(totalYards),
                totalFabricCostUsd = round2(totalCost),
                fabricCostPerPieceUsd = round2(costPerPiece)
            )
        } else {
            if (input.gsm <= 0.0) {
                return FabricConsumptionResult(isValid = false, errorMessage = "GSM must be greater than zero for knit/sweater fabric.")
            }
            val netKgPerPiece = (totalPanelAreaM2 * input.gsm) / 1000.0
            val grossKgPerPiece = netKgPerPiece * (1.0 + input.wastagePct / 100.0)
            val kgPerDozen = grossKgPerPiece * 12.0
            val totalKg = grossKgPerPiece * input.orderQty
            val totalCost = totalKg * input.fabricPricePerUnitUsd
            val costPerPiece = totalCost / input.orderQty

            FabricConsumptionResult(
                isValid = true,
                panelAreaM2 = round4(totalPanelAreaM2),
                netPerPiece = round4(netKgPerPiece),
                grossPerPiece = round4(grossKgPerPiece),
                consumptionPerDozen = round2(kgPerDozen),
                unitLabel = "kg",
                totalFabricRequired = round2(totalKg),
                totalFabricCostUsd = round2(totalCost),
                fabricCostPerPieceUsd = round2(costPerPiece)
            )
        }
    }
}

data class FabricConsumptionInput(
    val isWoven: Boolean,
    val bodyLengthCm: Double,
    val chestWidthCm: Double,
    val sleeveLengthCm: Double,
    val sleeveWidthCm: Double,
    val allowanceCm: Double,
    val gsm: Double,
    val fabricWidthCm: Double,
    val wastagePct: Double,
    val orderQty: Int,
    val fabricPricePerUnitUsd: Double
)

data class FabricConsumptionResult(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val panelAreaM2: Double = 0.0,
    val netPerPiece: Double = 0.0,
    val grossPerPiece: Double = 0.0,
    val consumptionPerDozen: Double = 0.0,
    val unitLabel: String = "kg",
    val totalFabricRequired: Double = 0.0,
    val totalFabricCostUsd: Double = 0.0,
    val fabricCostPerPieceUsd: Double = 0.0
)
