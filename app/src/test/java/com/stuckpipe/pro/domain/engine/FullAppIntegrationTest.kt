package com.stuckpipe.pro.domain.engine

import com.stuckpipe.pro.core.state.UndoRedoHistory
import com.stuckpipe.pro.core.units.UnitConverter
import com.stuckpipe.pro.core.units.UnitSystem
import com.stuckpipe.pro.data.local.ApiCatalogSeed
import com.stuckpipe.pro.data.repository.FullBackupBundle
import com.stuckpipe.pro.domain.model.PipeCategory
import com.stuckpipe.pro.domain.model.WellCaseState
import com.stuckpipe.pro.ui.components.normalizeNumericInput
import com.stuckpipe.pro.ui.components.parseLocalizedDoubleOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Full end-to-end integration & regression test suite verifying:
 * - Backspace & Arabic/Persian numeric parsing edge cases
 * - US <-> Metric/SI round-trip unit conversions
 * - Save / Undo / Redo history stack integrity
 * - Cross-module variable bindings (3-1/2" vs 5" swap, Mud Weight, Bit Depth, Survey, LHT)
 * - JSON Backup/Restore & v1.0.0 backward-compatibility
 * - Extreme edge cases (no NaN / Infinity)
 */
class FullAppIntegrationTest {

    @Test
    fun arabicAndBackspaceNumericInputNormalizationIsBulletproof() {
        // Arabic-Indic digits & Arabic decimal separator
        assertEquals(15000.0, "١٥٠٠٠".parseLocalizedDoubleOrNull()!!, 0.001)
        assertEquals(12.5, "١٢٫٥".parseLocalizedDoubleOrNull()!!, 0.001)
        assertEquals(0.118, "٠،١١٨".parseLocalizedDoubleOrNull()!!, 0.0001)
        // Persian digits
        assertEquals(350.25, "۳۵۰.۲۵".parseLocalizedDoubleOrNull()!!, 0.001)
        // Multiple decimal points & garbage characters stripped cleanly
        assertEquals("12.34", "12..3a4".normalizeNumericInput())
        assertEquals(12.34, "12..3a4".parseLocalizedDoubleOrNull()!!, 0.001)
        // Backspace cleared states return null cleanly without throwing
        assertNull("".parseLocalizedDoubleOrNull())
        assertNull(".".parseLocalizedDoubleOrNull())
        assertNull("-".parseLocalizedDoubleOrNull())
    }

    @Test
    fun usToSiAndBackRoundTripConversionsAreExact() {
        val si = UnitSystem.METRIC_SI
        assertEquals(12500.0, UnitConverter.depthToUs(UnitConverter.depthFromUs(12500.0, si), si), 0.01)
        assertEquals(5.0, UnitConverter.smallLenToUs(UnitConverter.smallLenFromUs(5.0, si), si), 0.001)
        assertEquals(320.5, UnitConverter.forceToUs(UnitConverter.forceFromUs(320.5, si), si), 0.01)
        assertEquals(12.2, UnitConverter.mudWeightToUs(UnitConverter.mudWeightFromUs(12.2, si), si), 0.001)
        assertEquals(85.0, UnitConverter.volumeToUs(UnitConverter.volumeFromUs(85.0, si), si), 0.01)
        assertEquals(4500.0, UnitConverter.pressureToUs(UnitConverter.pressureFromUs(4500.0, si), si), 0.1)
        assertEquals(29500.0, UnitConverter.torqueToUs(UnitConverter.torqueFromUs(29500.0, si), si), 0.1)
    }

    @Test
    fun undoRedoSaveHistoryStackTracksChangesProperly() {
        var hist = UndoRedoHistory(present = 100)
        assertFalse(hist.canUndo)
        assertFalse(hist.canRedo)
        assertFalse(hist.hasUnsavedChanges)

        hist = hist.push(200).push(300)
        assertTrue(hist.canUndo)
        assertTrue(hist.hasUnsavedChanges)
        assertEquals(300, hist.present)

        hist = hist.undo()
        assertEquals(200, hist.present)
        assertTrue(hist.canRedo)

        hist = hist.redo()
        assertEquals(300, hist.present)
        assertFalse(hist.canRedo)

        hist = hist.markSaved()
        assertFalse(hist.hasUnsavedChanges)

        hist = hist.undo().push(250)
        assertEquals(250, hist.present)
        assertFalse(hist.canRedo) // Pushing clears future branch
    }

    @Test
    fun swapping5InchStringTo35InchPropagatesAcrossAllEngineeringModules() {
        val cat = ApiCatalogSeed.defaultTubularCatalog().associateBy { it.id }
        val baseWell = ApiCatalogSeed.defaultWellCases().first()
        val dp35Spec = cat.getValue("dp_312_133_s135") // 3-1/2" 13.30# S-135 NC38 (MUT 15,200)

        val well35 = baseWell.copy(
            drillString = baseWell.drillString.map { sec ->
                if (sec.category == PipeCategory.DRILL_PIPE) {
                    ApiCatalogSeed.toSection(dp35Spec, sec.orderFromBit, sec.lengthFt, sec.wearClass)
                } else sec
            }
        )

        fun eval(w: WellCaseState) = run {
            val traj = MinimumCurvatureEngine.computeTrajectory(w.surveys, w.wellbore.bitDepthMdFt)
            val mapped = MinimumCurvatureEngine.mapDrillString(w.drillString, w.wellbore.bitDepthMdFt)
            val wt = MinimumCurvatureEngine.computeStringWeightSummary(mapped, traj, w.wellbore, 180.0)
            val fp = FreePointEngine.calculate(w.freePointInput, mapped, w.wellbore)
            val sf = SafetyLimitEngine.calculate(w.freePointInput, mapped, w.wellbore)
            val pl = PillHydraulicsEngine.calculatePill(w.pillAndJarInput, mapped, traj, w.wellbore, fp.freePointActiveFt)
            val jr = PillHydraulicsEngine.calculateJar(mapped, traj, w.wellbore, sf.maxSafeHookload90Klb)
            val bo = BackOffEngine.calculate(w.backOffInput, mapped, traj, w.wellbore)
            Triple(wt, sf, bo) to Triple(fp, pl, jr)
        }

        val (r5, r5b) = eval(baseWell)
        val (r35, r35b) = eval(well35)

        // 3-1/2" 13.3# string must weigh less than 5" 19.5# string
        assertTrue(r35.first.totalAirWeightKlb < r5.first.totalAirWeightKlb)
        assertTrue(r35.first.expectedStaticHookloadKlb < r5.first.expectedStaticHookloadKlb)

        // 3-1/2" NC38 has much lower tensile yield & MUT than 5" NC50
        assertTrue(r35.second.premiumTensileYieldKlb < r5.second.premiumTensileYieldKlb)
        assertTrue(r35.third.maxSafeLeftHandTorqueFtLbs < r5.third.maxSafeLeftHandTorqueFtLbs)
        assertEquals(15_200.0 * 0.80, r35.third.maxSafeLeftHandTorqueFtLbs, 1.0)

        // Same stretch with smaller cross-sectional area => shallower Free Point for 3-1/2" DP
        assertTrue(r35b.first.freePointPremiumFt < r5b.first.freePointPremiumFt)
        // Smaller OD (3.5" vs 5") => larger annular capacity => more pill volume needed
        assertTrue(r35b.second.totalPillVolumeBbl > r5b.second.totalPillVolumeBbl)
        // Lighter string above jar => lower Jar Fire UP hookload
        assertTrue(r35b.third.surfaceHookloadToFireUpKlb < r5b.third.surfaceHookloadToFireUpKlb)
    }

    @Test
    fun backupBundleJsonRoundTripsAndHandlesLegacyV100Json() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val bundle = FullBackupBundle(
            wellCases = ApiCatalogSeed.defaultWellCases(),
            tubularCatalog = ApiCatalogSeed.defaultTubularCatalog(),
            bhaTemplates = ApiCatalogSeed.defaultBhaTemplates()
        )
        val encoded = json.encodeToString(bundle)
        val decoded = json.decodeFromString<FullBackupBundle>(encoded)
        assertEquals(3, decoded.wellCases.size)
        assertTrue(decoded.tubularCatalog.size >= 80)
        assertEquals(3, decoded.bhaTemplates.size)

        // Simulate minimal legacy v1.0.0 WellCaseState JSON missing newer v1.1/v1.2 fields
        val legacyJson = """{"id":"legacy_1","name":"Legacy Well"}"""
        val legacyWell = json.decodeFromString<WellCaseState>(legacyJson)
        assertNotNull(legacyWell)
        assertEquals("Legacy Well", legacyWell.name)
        assertNull(legacyWell.wirelineFpitMdFt)
        assertNull(legacyWell.observedRotatingHookloadKlb)
        assertTrue(legacyWell.backOffInput.useAutoDragFromWellbore)
    }

    @Test
    fun enginesNeverProduceNaNOrInfinityOnDegenerateInputs() {
        val emptyWell = WellCaseState(id = "e", name = "Empty")
        val traj = MinimumCurvatureEngine.computeTrajectory(emptyWell.surveys, emptyWell.wellbore.bitDepthMdFt)
        val mapped = MinimumCurvatureEngine.mapDrillString(emptyWell.drillString, emptyWell.wellbore.bitDepthMdFt)
        val wt = MinimumCurvatureEngine.computeStringWeightSummary(mapped, traj, emptyWell.wellbore)
        val fp = FreePointEngine.calculate(emptyWell.freePointInput, mapped, emptyWell.wellbore)
        val sf = SafetyLimitEngine.calculate(emptyWell.freePointInput, mapped, emptyWell.wellbore)
        val pl = PillHydraulicsEngine.calculatePill(emptyWell.pillAndJarInput, mapped, traj, emptyWell.wellbore, fp.freePointActiveFt)
        val bo = BackOffEngine.calculate(emptyWell.backOffInput, mapped, traj, emptyWell.wellbore)

        listOf(
            wt.expectedStaticHookloadKlb,
            fp.freePointPremiumFt,
            sf.combinedMaxHookloadAtTorqueKlb,
            sf.maxAllowableTorqueAtTension90FtLbs,
            pl.totalPillVolumeBbl,
            pl.overbalanceAfterPillPsi,
            bo.neutralPointHookloadKlb,
            bo.twistTurns
        ).forEach { v ->
            assertFalse("Value must not be NaN", v.isNaN())
            assertFalse("Value must not be Infinite", v.isInfinite())
        }
    }
}
