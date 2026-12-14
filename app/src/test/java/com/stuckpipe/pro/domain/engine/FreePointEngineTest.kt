package com.stuckpipe.pro.domain.engine

import com.stuckpipe.pro.domain.model.DrillStringSection
import com.stuckpipe.pro.domain.model.FreePointInput
import com.stuckpipe.pro.domain.model.PipeCategory
import com.stuckpipe.pro.domain.model.StretchReading
import com.stuckpipe.pro.domain.model.WearClass
import com.stuckpipe.pro.domain.model.WellboreGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreePointEngineTest {

    private fun sampleString(): List<DrillStringSection> = listOf(
        DrillStringSection(
            id = "dc", orderFromBit = 0, name = "6-1/2\" DC",
            category = PipeCategory.DRILL_COLLAR, lengthFt = 500.0,
            odIn = 6.5, idIn = 2.813, nominalWeightPpf = 91.0, grade = "AISI-4145H",
            minYieldPsi = 110000.0, areaNewSqIn = 26.97, areaPremiumSqIn = 26.97,
            areaClass2SqIn = 26.97, tensilePremiumLbs = 2966700.0,
            torsionalPremiumFtLbs = 95000.0, makeUpTorqueFtLbs = 30000.0
        ),
        DrillStringSection(
            id = "jar", orderFromBit = 1, name = "6-1/2\" Hydraulic Jar",
            category = PipeCategory.DRILLING_JAR, lengthFt = 30.0,
            odIn = 6.5, idIn = 2.75, nominalWeightPpf = 85.0, grade = "AISI-4145H",
            minYieldPsi = 110000.0, areaNewSqIn = 22.0, areaPremiumSqIn = 22.0,
            areaClass2SqIn = 22.0, tensilePremiumLbs = 2420000.0,
            torsionalPremiumFtLbs = 75000.0, makeUpTorqueFtLbs = 28000.0,
            jarUpTripKlb = 110.0, jarDownTripKlb = 65.0, jarResetLoadKlb = 15.0
        ),
        DrillStringSection(
            id = "dp", orderFromBit = 2, name = "5\" 19.5# S-135",
            category = PipeCategory.DRILL_PIPE, lengthFt = 11470.0,
            odIn = 5.0, idIn = 4.276, nominalWeightPpf = 19.5, grade = "S-135",
            minYieldPsi = 135000.0, areaNewSqIn = 5.275, areaPremiumSqIn = 4.30,
            areaClass2SqIn = 3.74, tensilePremiumLbs = 580500.0,
            torsionalPremiumFtLbs = 54000.0, makeUpTorqueFtLbs = 29000.0
        )
    )

    @Test
    fun singleGradeHookesLawMatchesApiExampleExactly() {
        // E = 30e6 psi, A_prem = 4.30 in^2, ΔF = 80 klb (80,000 lbs), ΔL = 65.0 in
        // L_prem = (30e6 * 4.30 * 65.0) / (12 * 80,000) = 8,734.375 ft
        // L_new  = (30e6 * 5.275 * 65.0) / (12 * 80,000) = 10,714.84 ft
        val wb = WellboreGeometry(bitDepthMdFt = 12000.0, casingShoeMdFt = 9000.0, kopOrWindowMdFt = 6000.0)
        val mapped = MinimumCurvatureEngine.mapDrillString(sampleString(), wb.bitDepthMdFt)
        val input = FreePointInput(
            readings = listOf(
                StretchReading("1", 200.0, 0.0),
                StretchReading("2", 240.0, 32.5),
                StretchReading("3", 280.0, 65.0)
            ),
            activeSafetyWearClass = WearClass.PREMIUM_80
        )
        val res = FreePointEngine.calculate(input, mapped, wb)

        assertEquals(0.8125, res.slopeInPerKlb, 0.0001)
        assertEquals(1.0, res.rSquared, 0.0001)
        assertFalse(res.dragOffsetWarning)
        assertEquals(8734.4, res.freePointPremiumFt, 2.0)
        assertEquals(10714.8, res.freePointNewFt, 2.0)
        assertEquals(true, res.aboveJar) // Jar is at 11470–11500 ft
        assertTrue(res.aboveCasingShoe)  // 8734 < 9000 ft
    }

    @Test
    fun detectsNonLinearDragOffsetInMultiPointReadings() {
        val readings = listOf(
            StretchReading("1", 200.0, 0.0),
            StretchReading("2", 250.0, 5.0),   // high drag, very small stretch
            StretchReading("3", 300.0, 25.0),  // drag breaks loose
            StretchReading("4", 350.0, 48.0)
        )
        val reg = FreePointEngine.regressStretchReadings(readings)
        assertTrue(reg.dragOffsetWarning)
        assertTrue(reg.rSquared < 0.99)
    }

    @Test
    fun rescaleReadingsKeepsMonotonicOrderAndUpdatesMaxHookload() {
        val initial = listOf(
            StretchReading("r1", 230.0, 0.0),
            StretchReading("r2", 280.0, 48.0),
            StretchReading("r3", 330.0, 96.0),
            StretchReading("r4", 380.0, 145.0)
        )
        // Lowering max hookload from 380 down to 320 must rescale r2 & r3 below 320 so max == 320
        val scaled = FreePointEngine.rescaleReadings(initial, 320.0, 145.0)
        assertEquals(230.0, scaled.first().hookloadKlb, 0.01)
        assertEquals(320.0, scaled.last().hookloadKlb, 0.01)
        assertEquals(320.0, scaled.maxOf { it.hookloadKlb }, 0.01)
        assertTrue(scaled[1].hookloadKlb < scaled[2].hookloadKlb && scaled[2].hookloadKlb < scaled[3].hookloadKlb)
    }
}
