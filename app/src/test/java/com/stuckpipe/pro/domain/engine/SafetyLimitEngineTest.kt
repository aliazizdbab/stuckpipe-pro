package com.stuckpipe.pro.domain.engine

import com.stuckpipe.pro.domain.model.DrillStringSection
import com.stuckpipe.pro.domain.model.FreePointInput
import com.stuckpipe.pro.domain.model.PipeCategory
import com.stuckpipe.pro.domain.model.SafetyStatus
import com.stuckpipe.pro.domain.model.StretchReading
import com.stuckpipe.pro.domain.model.WearClass
import com.stuckpipe.pro.domain.model.WellboreGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyLimitEngineTest {

    @Test
    fun apiRp7gMopAndCombinedTensionTorqueVerifyCorrectly() {
        val dp = DrillStringSection(
            id = "dp", orderFromBit = 0, name = "5\" 19.5# S-135",
            category = PipeCategory.DRILL_PIPE, lengthFt = 10000.0,
            odIn = 5.0, idIn = 4.276, nominalWeightPpf = 19.5, grade = "S-135",
            minYieldPsi = 135000.0, areaNewSqIn = 5.275, areaPremiumSqIn = 4.30,
            areaClass2SqIn = 3.74, tensilePremiumLbs = 580500.0,
            torsionalPremiumFtLbs = 54000.0, makeUpTorqueFtLbs = 29000.0
        )
        val wb = WellboreGeometry(bitDepthMdFt = 10000.0, travelingBlockWeightKlb = 40.0)
        val mapped = MinimumCurvatureEngine.mapDrillString(listOf(dp), 10000.0)

        // Safe load at zero torque: HL = 340 -> T_top = 300 klb (51.7% of 580.5 klb)
        val safeRes = SafetyLimitEngine.calculate(
            FreePointInput(
                readings = listOf(StretchReading("1", 200.0, 0.0), StretchReading("2", 340.0, 30.0)),
                appliedSurfaceTorqueFtLbs = 0.0,
                activeSafetyWearClass = WearClass.PREMIUM_80
            ),
            mapped, wb
        )
        assertEquals(300.0, safeRes.actualTopTensionKlb, 0.01)
        assertEquals(580.5 * 0.85 + 40.0, safeRes.maxSafeHookload85Klb, 0.2)
        assertEquals(580.5 * 0.90 + 40.0, safeRes.maxSafeHookload90Klb, 0.2)
        assertEquals(SafetyStatus.SAFE, safeRes.status)

        // Adding 30,000 ft-lbs torque must significantly reduce combined tension capacity
        val torqueRes = SafetyLimitEngine.calculate(
            FreePointInput(
                readings = listOf(StretchReading("1", 200.0, 0.0), StretchReading("2", 520.0, 50.0)),
                appliedSurfaceTorqueFtLbs = 30000.0,
                activeSafetyWearClass = WearClass.PREMIUM_80
            ),
            mapped, wb
        )
        assertTrue(torqueRes.combinedTensionLimitAtTorqueKlb < safeRes.combinedTensionLimitAtTorqueKlb)
        assertEquals(SafetyStatus.CRITICAL, torqueRes.status)

        // Verify standalone vs combined torque limits at current tension:
        // Pure torque limit must be capped by Tool Joint MUT (29,000 ft-lbs)
        assertEquals(29000.0, safeRes.toolJointMutFtLbs, 1.0)
        assertTrue(safeRes.governingPureTorqueFtLbs <= 29000.0)
        // High tension (480 klb top tension) must reduce allowable torque compared to 300 klb
        assertTrue(torqueRes.maxAllowableTorqueAtTension100FtLbs <= safeRes.maxAllowableTorqueAtTension100FtLbs)
    }
}
