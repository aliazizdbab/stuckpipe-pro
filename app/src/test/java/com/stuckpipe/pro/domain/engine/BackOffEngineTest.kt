package com.stuckpipe.pro.domain.engine

import com.stuckpipe.pro.domain.model.BackOffInput
import com.stuckpipe.pro.domain.model.DrillStringSection
import com.stuckpipe.pro.domain.model.PipeCategory
import com.stuckpipe.pro.domain.model.WearClass
import com.stuckpipe.pro.domain.model.WellboreGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackOffEngineTest {

    @Test
    fun neutralPointAndTorsionalTurnsMatchAnalyticalSolution() {
        val dp = DrillStringSection(
            id = "dp", orderFromBit = 0, name = "5\" 19.5# S-135",
            category = PipeCategory.DRILL_PIPE, lengthFt = 10000.0,
            odIn = 5.0, idIn = 4.276, nominalWeightPpf = 19.5, grade = "S-135",
            minYieldPsi = 135000.0, wearClass = WearClass.PREMIUM_80,
            areaNewSqIn = 5.275, areaPremiumSqIn = 4.30, areaClass2SqIn = 3.74,
            tensilePremiumLbs = 580500.0, torsionalPremiumFtLbs = 54000.0,
            makeUpTorqueFtLbs = 29000.0, toolJointType = "NC50"
        )
        val wb = WellboreGeometry(
            bitDepthMdFt = 10000.0,
            mudWeightPpg = 13.1, // BF = 0.800
            travelingBlockWeightKlb = 40.0
        )
        val traj = MinimumCurvatureEngine.computeTrajectory(emptyList(), 10000.0)
        val mapped = MinimumCurvatureEngine.mapDrillString(listOf(dp), 10000.0)

        val res = BackOffEngine.calculate(
            BackOffInput(
                targetBackOffMdFt = 8000.0,
                desiredLeftHandTorqueFtLbs = 12000.0,
                dragAllowanceKlb = 10.0,
                useAutoDragFromWellbore = false
            ),
            mapped, traj, wb
        )

        // Neutral HL = 40 + (8000 * 19.5 * 0.80 / 1000) = 40 + 124.8 = 164.8 klb
        assertEquals(164.8, res.neutralPointHookloadKlb, 0.2)
        assertEquals(154.8, res.neutralHookloadLowDragKlb, 0.2)
        assertEquals(174.8, res.neutralHookloadHighDragKlb, 0.2)

        // Safe LHT = 80% of 29,000 = 23,200 ft-lbs; 65% recommended = 18,850 ft-lbs
        assertEquals(23200.0, res.maxSafeLeftHandTorqueFtLbs, 1.0)
        assertEquals(18850.0, res.recommendedLht65FtLbs, 1.0)
        assertFalse(res.exceedsSafeLht)

        // Turns should be positive and around ~8–10 turns for 8,000 ft of 5" Premium DP at 12,000 ft-lbs
        assertTrue(res.twistTurns in 7.0..11.5)
    }

    @Test
    fun autoDragFromSurveyUpdatesBackOffNeutralWindowInDeviatedWell() {
        val base = com.stuckpipe.pro.data.local.ApiCatalogSeed.defaultWellCases().first()
        val traj = MinimumCurvatureEngine.computeTrajectory(base.surveys, base.wellbore.bitDepthMdFt)
        val mapped = MinimumCurvatureEngine.mapDrillString(base.drillString, base.wellbore.bitDepthMdFt)
        val resLowMu = BackOffEngine.calculate(
            base.backOffInput.copy(useAutoDragFromWellbore = true),
            mapped, traj, base.wellbore.copy(frictionFactorMu = 0.15)
        )
        val resHighMu = BackOffEngine.calculate(
            base.backOffInput.copy(useAutoDragFromWellbore = true),
            mapped, traj, base.wellbore.copy(frictionFactorMu = 0.35)
        )
        val spanLow = resLowMu.neutralHookloadHighDragKlb - resLowMu.neutralHookloadLowDragKlb
        val spanHigh = resHighMu.neutralHookloadHighDragKlb - resHighMu.neutralHookloadLowDragKlb
        assertTrue("Higher friction mu must widen Back-Off drag window", spanHigh > spanLow)
    }
}
