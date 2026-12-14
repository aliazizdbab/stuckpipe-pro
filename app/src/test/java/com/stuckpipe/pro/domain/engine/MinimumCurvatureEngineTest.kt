package com.stuckpipe.pro.domain.engine

import com.stuckpipe.pro.domain.model.DrillStringSection
import com.stuckpipe.pro.domain.model.PipeCategory
import com.stuckpipe.pro.domain.model.SurveyStation
import com.stuckpipe.pro.domain.model.WellboreGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MinimumCurvatureEngineTest {

    @Test
    fun verticalWellHasTvdEqualToMdAndZeroDls() {
        val stations = listOf(
            SurveyStation("s0", 0.0, 0.0, 0.0),
            SurveyStation("s1", 5000.0, 0.0, 0.0),
            SurveyStation("s2", 10000.0, 0.0, 0.0)
        )
        val traj = MinimumCurvatureEngine.computeTrajectory(stations, 10000.0)
        val (tvd, inc) = MinimumCurvatureEngine.interpolateAtMd(traj, 7500.0)
        assertEquals(7500.0, tvd, 0.01)
        assertEquals(0.0, inc, 0.01)
        assertEquals(0.0, MinimumCurvatureEngine.maxDoglegSeverity(traj), 0.001)
    }

    @Test
    fun deviatedWellMinimumCurvatureMatchesStandardReference() {
        // Classic build-section check: 0° at 1000 ft to 30° at 2000 ft along North (Azm = 0)
        // Dogleg = 30° = 0.5236 rad, RF = (2/0.5236)*tan(15°) = 1.0233
        // dTVD = 0.5 * 1000 * (cos 0 + cos 30) * 1.0233 = 954.8 ft -> TVD = 1954.8 ft
        val stations = listOf(
            SurveyStation("s0", 0.0, 0.0, 0.0),
            SurveyStation("s1", 1000.0, 0.0, 0.0),
            SurveyStation("s2", 2000.0, 30.0, 0.0)
        )
        val traj = MinimumCurvatureEngine.computeTrajectory(stations, 2000.0)
        val last = traj.last()
        assertEquals(1954.9, last.tvdFt, 1.0)
        assertEquals(3.0, last.dlsDegPer100Ft, 0.05)
        assertTrue(last.northFt > 250.0)
    }

    @Test
    fun buoyancyAndAxialWeightInVerticalWell() {
        val dp = DrillStringSection(
            id = "dp1", orderFromBit = 0, name = "5\" 19.5# S-135",
            category = PipeCategory.DRILL_PIPE, lengthFt = 10000.0,
            odIn = 5.0, idIn = 4.276, nominalWeightPpf = 19.5, grade = "S-135",
            minYieldPsi = 135000.0, areaNewSqIn = 5.275, areaPremiumSqIn = 4.30,
            areaClass2SqIn = 3.74, tensilePremiumLbs = 580500.0,
            torsionalPremiumFtLbs = 54000.0, makeUpTorqueFtLbs = 29000.0
        )
        val wb = WellboreGeometry(bitDepthMdFt = 10000.0, mudWeightPpg = 13.1)
        assertEquals(0.80, wb.buoyancyFactor, 0.001)

        val traj = MinimumCurvatureEngine.computeTrajectory(emptyList(), 10000.0)
        val mapped = MinimumCurvatureEngine.mapDrillString(listOf(dp), 10000.0)
        // 10,000 ft * 19.5 ppf * 0.80 = 156.0 klb
        val wt = MinimumCurvatureEngine.computeAxialBuoyedWeightKlb(mapped, traj, wb.buoyancyFactor, 0.0, 10000.0)
        assertEquals(156.0, wt, 0.2)

        // Full String Weight & Weight Indicator Verification Check
        // Block = 42 klb (default) + 156 klb buoyed = 198.0 klb expected static HL
        val summaryOk = MinimumCurvatureEngine.computeStringWeightSummary(
            mapped, traj, wb.copy(travelingBlockWeightKlb = 42.0), observedRotatingHookloadKlb = 200.0
        )
        assertEquals(195.0, summaryOk.totalAirWeightKlb, 0.2)
        assertEquals(198.0, summaryOk.expectedStaticHookloadKlb, 0.3)
        assertEquals(com.stuckpipe.pro.domain.model.SafetyStatus.SAFE, summaryOk.indicatorStatus)

        // Large indicator error (+35 klb) must flag CRITICAL
        val summaryBad = MinimumCurvatureEngine.computeStringWeightSummary(
            mapped, traj, wb.copy(travelingBlockWeightKlb = 42.0), observedRotatingHookloadKlb = 235.0
        )
        assertEquals(com.stuckpipe.pro.domain.model.SafetyStatus.CRITICAL, summaryBad.indicatorStatus)
    }
}
