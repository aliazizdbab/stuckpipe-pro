package com.stuckpipe.pro.domain.engine

import com.stuckpipe.pro.data.local.ApiCatalogSeed
import com.stuckpipe.pro.domain.model.PipeCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WellValidatorAndCatalogTest {

    @Test
    fun apiCatalogContainsAllRequired35And5InchPipesAndBhaTools() {
        val catalog = ApiCatalogSeed.defaultTubularCatalog()

        // Verify all 3-1/2" drill pipe weights & grades
        val dp35 = catalog.filter { it.category == PipeCategory.DRILL_PIPE && it.sizeLabel == "3-1/2\"" }
        assertTrue("Expected >= 10 variants of 3-1/2\" DP", dp35.size >= 10)
        assertTrue(dp35.any { it.nominalWeightPpf == 9.50 })
        assertTrue(dp35.any { it.nominalWeightPpf == 13.30 && it.grade == "S-135" })
        assertTrue(dp35.any { it.nominalWeightPpf == 15.50 && it.grade == "G-105" })

        // Verify all 5" drill pipe weights & grades
        val dp5 = catalog.filter { it.category == PipeCategory.DRILL_PIPE && it.sizeLabel == "5\"" }
        assertTrue("Expected >= 14 variants of 5\" DP", dp5.size >= 14)
        listOf(19.50, 20.50, 21.90, 25.60, 27.00).forEach { wt ->
            assertTrue("Missing 5\" DP weight $wt ppf", dp5.any { it.nominalWeightPpf == wt })
        }
        listOf("E-75", "X-95", "G-105", "S-135").forEach { gr ->
            assertTrue("Missing 5\" DP grade $gr", dp5.any { it.grade == gr })
        }

        // Verify 3-1/2" & 5" HWDP + BHA tools (Motors, MWD, Stabilizers, Subs, Bits)
        val hwdp = catalog.filter { it.category == PipeCategory.HWDP }
        assertTrue(hwdp.any { it.sizeLabel == "3-1/2\"" && it.name.contains("Spiral") })
        assertTrue(hwdp.any { it.sizeLabel == "5\"" && it.name.contains("Tri-Spiral") })

        val bhaSubs = catalog.filter { it.category == PipeCategory.BHA_SUB }
        assertTrue(bhaSubs.any { it.name.contains("PDM Mud Motor") })
        assertTrue(bhaSubs.any { it.name.contains("MWD") })
        assertTrue(bhaSubs.any { it.name.contains("Stabilizer") })
        assertTrue(bhaSubs.any { it.name.contains("Cross-Over") })
        assertTrue(bhaSubs.any { it.name.contains("Accelerator") })
    }

    @Test
    fun validatorDetectsAndAutoFixesStringMismatchAndInvalidGeometry() {
        val base = ApiCatalogSeed.defaultWellCases().first()
        val broken = base.copy(
            wellbore = base.wellbore.copy(casingShoeMdFt = 15_000.0), // > 12,500 ft bit depth
            drillString = base.drillString.mapIndexed { idx, s ->
                if (idx == base.drillString.lastIndex) s.copy(lengthFt = 5_000.0) else s
            }
        )
        val issues = WellValidatorEngine.validate(broken)
        assertTrue(issues.any { it.id == "shoe_gt_td" })
        assertTrue(issues.any { it.id == "string_len_mismatch" })

        val fixed = WellValidatorEngine.autoFix(broken)
        assertTrue(fixed.wellbore.casingShoeMdFt < fixed.wellbore.bitDepthMdFt)
        assertEquals(fixed.wellbore.bitDepthMdFt, fixed.drillString.sumOf { it.lengthFt }, 1.0)
    }
}
