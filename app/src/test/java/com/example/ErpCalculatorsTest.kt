package com.example

import com.example.domain.CostingInput
import com.example.domain.CurrencyCode
import com.example.domain.ErpCalculators
import com.example.domain.FabricConsumptionInput
import com.example.domain.IeCalculationInput
import com.example.domain.SecurityUtil
import org.junit.Assert.*
import org.junit.Test

class ErpCalculatorsTest {

    @Test
    fun `costing calculation computes accurate fob and profit`() {
        val input = CostingInput(
            fabricCost = 2.50,
            yarnCost = 0.50,
            trimsCost = 0.60,
            accessoriesCost = 0.25,
            cmCost = 1.15,
            washingCost = 0.20,
            printingCost = 0.10,
            embroideryCost = 0.20,
            packingCost = 0.25,
            commercialCost = 0.15,
            otherExpenses = 0.10,
            profitMarginPct = 10.0,
            quantity = 1000,
            currency = CurrencyCode.USD,
            bdtPerUsd = 119.5,
            eurPerUsd = 0.92
        )
        val result = ErpCalculators.calculateCosting(input)
        assertTrue(result.isValid)
        assertEquals(6.00, result.costPerPiece, 0.01)
        assertEquals(0.60, result.profitPerPiece, 0.01)
        assertEquals(6.60, result.fobPerPiece, 0.01)
        assertEquals(6000.0, result.totalBatchCost, 0.01)
        assertEquals(6600.0, result.totalFobValue, 0.01)
    }

    @Test
    fun `costing rejects negative inputs and invalid margin`() {
        val negative = ErpCalculators.calculateCosting(
            CostingInput(
                fabricCost = -1.0, yarnCost = 0.0, trimsCost = 0.0, accessoriesCost = 0.0,
                cmCost = 1.0, washingCost = 0.0, printingCost = 0.0, embroideryCost = 0.0,
                packingCost = 0.0, commercialCost = 0.0, otherExpenses = 0.0,
                profitMarginPct = 10.0, quantity = 100, currency = CurrencyCode.USD,
                bdtPerUsd = 119.5, eurPerUsd = 0.92
            )
        )
        assertFalse(negative.isValid)

        val badMargin = ErpCalculators.calculateCosting(
            CostingInput(
                fabricCost = 2.0, yarnCost = 0.0, trimsCost = 0.0, accessoriesCost = 0.0,
                cmCost = 1.0, washingCost = 0.0, printingCost = 0.0, embroideryCost = 0.0,
                packingCost = 0.0, commercialCost = 0.0, otherExpenses = 0.0,
                profitMarginPct = 100.0, quantity = 100, currency = CurrencyCode.BDT,
                bdtPerUsd = 119.5, eurPerUsd = 0.92
            )
        )
        assertFalse(badMargin.isValid)
    }

    @Test
    fun `ie efficiency prevents division by zero and computes accurate formula`() {
        val zeroOps = ErpCalculators.calculateIeMetrics(
            IeCalculationInput(outputPieces = 1000, smv = 8.0, operators = 0, workingMinutes = 480.0, targetEfficiencyPct = 70.0)
        )
        assertFalse(zeroOps.isValid)

        val zeroSmv = ErpCalculators.calculateIeMetrics(
            IeCalculationInput(outputPieces = 1000, smv = 0.0, operators = 25, workingMinutes = 480.0, targetEfficiencyPct = 70.0)
        )
        assertFalse(zeroSmv.isValid)

        val valid = ErpCalculators.calculateIeMetrics(
            IeCalculationInput(outputPieces = 1200, smv = 8.0, operators = 25, workingMinutes = 480.0, targetEfficiencyPct = 75.0, operationSmvForMachine = 0.8)
        )
        assertTrue(valid.isValid)
        // Earned = 9600, Available = 12000 -> Efficiency = 80.0%
        assertEquals(9600.0, valid.earnedMinutes, 0.01)
        assertEquals(12000.0, valid.availableMinutes, 0.01)
        assertEquals(80.0, valid.efficiencyPct, 0.01)
        assertTrue(valid.requiredMachines >= 1)
    }

    @Test
    fun `security util hashes and verifies salted password`() {
        val salt = SecurityUtil.generateSalt()
        val hash = SecurityUtil.hashPassword("Merchai@2026", salt)
        assertTrue(SecurityUtil.verifyPassword("Merchai@2026", salt, hash))
        assertFalse(SecurityUtil.verifyPassword("WrongPass", salt, hash))
    }

    @Test
    fun `fabric consumption calculates knit kg and woven yards accurately`() {
        val knit = ErpCalculators.calculateFabricConsumption(
            FabricConsumptionInput(
                isWoven = false,
                bodyLengthCm = 72.0,
                chestWidthCm = 54.0,
                sleeveLengthCm = 23.0,
                sleeveWidthCm = 20.0,
                allowanceCm = 4.0,
                gsm = 180.0,
                fabricWidthCm = 0.0,
                wastagePct = 8.0,
                orderQty = 1000,
                fabricPricePerUnitUsd = 6.5
            )
        )
        assertTrue(knit.isValid)
        assertEquals("kg", knit.unitLabel)
        // Body: (76*58*2)/10000 = 0.8816 m2; Sleeve: (27*24*2)/10000 = 0.1296 m2 -> total = 1.0112 m2
        assertEquals(1.0112, knit.panelAreaM2, 0.0001)
        // Net kg/pc = 1.0112 * 180 / 1000 = 0.1820 kg; Gross = 0.182016 * 1.08 = 0.1966 kg
        assertEquals(0.1820, knit.netPerPiece, 0.0002)
        assertEquals(0.1966, knit.grossPerPiece, 0.0002)
        assertEquals(2.36, knit.consumptionPerDozen, 0.02)
        assertEquals(196.58, knit.totalFabricRequired, 0.05)

        val woven = ErpCalculators.calculateFabricConsumption(
            FabricConsumptionInput(
                isWoven = true,
                bodyLengthCm = 76.0,
                chestWidthCm = 56.0,
                sleeveLengthCm = 62.0,
                sleeveWidthCm = 22.0,
                allowanceCm = 3.0,
                gsm = 0.0,
                fabricWidthCm = 148.0,
                wastagePct = 5.0,
                orderQty = 500,
                fabricPricePerUnitUsd = 3.2
            )
        )
        assertTrue(woven.isValid)
        assertEquals("yd", woven.unitLabel)
        assertTrue(woven.consumptionPerDozen > 0.0)
        assertTrue(woven.totalFabricRequired > 0.0)
        assertTrue(woven.totalFabricCostUsd > 0.0)
    }

    @Test
    fun `fabric consumption validates positive measurements and fabric specs`() {
        val zeroBody = ErpCalculators.calculateFabricConsumption(
            FabricConsumptionInput(
                isWoven = false,
                bodyLengthCm = 0.0,
                chestWidthCm = 50.0,
                sleeveLengthCm = 20.0,
                sleeveWidthCm = 18.0,
                allowanceCm = 2.0,
                gsm = 180.0,
                fabricWidthCm = 0.0,
                wastagePct = 5.0,
                orderQty = 100,
                fabricPricePerUnitUsd = 5.0
            )
        )
        assertFalse(zeroBody.isValid)

        val zeroGsm = ErpCalculators.calculateFabricConsumption(
            FabricConsumptionInput(
                isWoven = false,
                bodyLengthCm = 70.0,
                chestWidthCm = 50.0,
                sleeveLengthCm = 20.0,
                sleeveWidthCm = 18.0,
                allowanceCm = 2.0,
                gsm = 0.0,
                fabricWidthCm = 0.0,
                wastagePct = 5.0,
                orderQty = 100,
                fabricPricePerUnitUsd = 5.0
            )
        )
        assertFalse(zeroGsm.isValid)

        val zeroWovenWidth = ErpCalculators.calculateFabricConsumption(
            FabricConsumptionInput(
                isWoven = true,
                bodyLengthCm = 70.0,
                chestWidthCm = 50.0,
                sleeveLengthCm = 20.0,
                sleeveWidthCm = 18.0,
                allowanceCm = 2.0,
                gsm = 0.0,
                fabricWidthCm = 0.0,
                wastagePct = 5.0,
                orderQty = 100,
                fabricPricePerUnitUsd = 5.0
            )
        )
        assertFalse(zeroWovenWidth.isValid)
    }
}
