package com.stuckpipe.pro.domain.engine

import com.stuckpipe.pro.domain.model.CirculationStatus
import com.stuckpipe.pro.domain.model.DiagnosticInput
import com.stuckpipe.pro.domain.model.FormationType
import com.stuckpipe.pro.domain.model.LastOperation
import com.stuckpipe.pro.domain.model.RotationStatus
import com.stuckpipe.pro.domain.model.WellboreGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsAndAcademyEngineTest {

    @Test
    fun differentialStickingRanksFirstWhenStaticWithFreeCirculationInSandstone() {
        val diag = DiagnosticsEngine.diagnose(
            DiagnosticInput(
                circulation = CirculationStatus.FREE,
                rotation = RotationStatus.IMPOSSIBLE,
                lastOperation = LastOperation.STATIC,
                formation = FormationType.SANDSTONE,
                highOverbalance = true
            ),
            WellboreGeometry(),
            maxDlsDegPer100Ft = 1.5
        )
        assertEquals("DIFFERENTIAL", diag.rankedMechanisms.first().mechanismKey)
        assertEquals(100, diag.rankedMechanisms.sumOf { it.probabilityPercent })
    }

    @Test
    fun packOffRanksFirstWhenCirculationIsImpossibleInShale() {
        val diag = DiagnosticsEngine.diagnose(
            DiagnosticInput(
                circulation = CirculationStatus.IMPOSSIBLE,
                rotation = RotationStatus.IMPOSSIBLE,
                lastOperation = LastOperation.DRILLING,
                formation = FormationType.SHALE,
                highOverbalance = false,
                cuttingsIncreaseObserved = true
            ),
            WellboreGeometry(),
            maxDlsDegPer100Ft = 1.0
        )
        assertEquals("PACK_OFF", diag.rankedMechanisms.first().mechanismKey)
    }

    @Test
    fun academyPracticeVerifierAcceptsWithinToleranceAndRejectsWrongAnswer() {
        val step = AcademyEngine.practiceProblems.first().subSteps.first() // expected 0.525
        val ok = AcademyEngine.verifyUserAnswer(step, 0.528)
        assertTrue(ok.isCorrect)

        val wrong = AcademyEngine.verifyUserAnswer(step, 0.90)
        assertFalse(wrong.isCorrect)
    }
}
