package com.stuckpipe.pro.domain.engine

import com.stuckpipe.pro.domain.model.DrillStringSection
import com.stuckpipe.pro.domain.model.MudType
import com.stuckpipe.pro.domain.model.PillAndJarInput
import com.stuckpipe.pro.domain.model.PillChemicalType
import com.stuckpipe.pro.domain.model.PipeCategory
import com.stuckpipe.pro.domain.model.SafetyStatus
import com.stuckpipe.pro.domain.model.WellboreGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PillHydraulicsEngineTest {

    @Test
    fun annularInternalCapacityAndWellControlHydrostaticDrop() {
        // C_ann for 8.5" OH / 5.0" DP = (72.25 - 25.0) / 1029.4 = 0.04590 bbl/ft
        assertEquals(0.04590, PillHydraulicsEngine.annularCapBblPerFt(8.5, 5.0), 0.0001)
        // C_int for 4.276" ID = 18.284 / 1029.4 = 0.01776 bbl/ft
        assertEquals(0.01776, PillHydraulicsEngine.internalCapBblPerFt(4.276), 0.0001)

        val sections = listOf(
            DrillStringSection(
                id = "dc", orderFromBit = 0, name = "6.5\" DC",
                category = PipeCategory.DRILL_COLLAR, lengthFt = 500.0,
                odIn = 6.5, idIn = 2.813, nominalWeightPpf = 91.0, grade = "AISI-4145H",
                minYieldPsi = 110000.0, areaNewSqIn = 26.97, areaPremiumSqIn = 26.97,
                areaClass2SqIn = 26.97, tensilePremiumLbs = 2966700.0,
                torsionalPremiumFtLbs = 95000.0, makeUpTorqueFtLbs = 30000.0
            ),
            DrillStringSection(
                id = "dp", orderFromBit = 1, name = "5\" DP",
                category = PipeCategory.DRILL_PIPE, lengthFt = 9500.0,
                odIn = 5.0, idIn = 4.276, nominalWeightPpf = 19.5, grade = "S-135",
                minYieldPsi = 135000.0, areaNewSqIn = 5.275, areaPremiumSqIn = 4.30,
                areaClass2SqIn = 3.74, tensilePremiumLbs = 580500.0,
                torsionalPremiumFtLbs = 54000.0, makeUpTorqueFtLbs = 29000.0
            )
        )
        val wb = WellboreGeometry(
            bitDepthMdFt = 10000.0,
            casingShoeMdFt = 7000.0,
            openHoleSizeIn = 8.5,
            mudType = MudType.OBM,
            mudWeightPpg = 12.0,
            porePressurePpg = 11.7 // very narrow margin: 156 psi original overbalance
        )
        val traj = MinimumCurvatureEngine.computeTrajectory(emptyList(), 10000.0)
        val mapped = MinimumCurvatureEngine.mapDrillString(sections, 10000.0)

        // Spot an unweighted 8.0 ppg water pill in OBM -> triggers BOTH kick risk AND mud incompatibility warning!
        val pillInput = PillAndJarInput(
            pillDensityPpg = 8.0,
            pillType = PillChemicalType.WATER_OR_ACID_PILL,
            coverAboveStuckOrBhaFt = 500.0,
            washoutExcessPercent = 20.0,
            pipeReserveBbl = 10.0,
            coverToFreePoint = false
        )
        val res = PillHydraulicsEngine.calculatePill(pillInput, mapped, traj, wb, 9000.0)

        // Pill covers 9000 to 10000 ft (1000 ft TVD), ΔPh = 0.052 * (12 - 8) * 1000 = 208 psi > 156 psi OB
        assertEquals(208.0, res.deltaHydrostaticPsi, 1.0)
        assertEquals(SafetyStatus.CRITICAL, res.wellControlRisk)
        assertNotNull(res.mudCompatibilityWarning)
        assertTrue(res.displacementStrokes > 0)
    }
}
