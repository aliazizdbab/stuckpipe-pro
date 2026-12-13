package com.stuckpipe.pro.domain.model

import com.stuckpipe.pro.core.i18n.BiText
import kotlinx.serialization.Serializable

@Serializable
enum class VarColorTag {
    BLUE,
    TEAL,
    AMBER,
    PURPLE,
    CRIMSON,
    GREEN
}

@Serializable
data class VariableChip(
    val symbol: String,
    val meaning: BiText,
    val liveValue: String,
    val unit: String,
    val colorTag: VarColorTag
)

@Serializable
data class FormulaStep(
    val stepTitle: BiText,
    val symbolicFormula: String,
    val liveSubstitution: String,
    val intermediateCalculation: String,
    val unitCancellation: String,
    val resultLine: String,
    val variables: List<VariableChip> = emptyList()
)

@Serializable
data class FieldShortcut(
    val title: BiText,
    val shortcutFormula: String,
    val liveShortcutSubstitution: String,
    val shortcutResult: String,
    val constantExplanation: BiText
)

@Serializable
data class LiveSubstitutionSheet(
    val title: BiText,
    val steps: List<FormulaStep>,
    val fieldShortcut: FieldShortcut? = null
)

@Serializable
data class ConstantDerivation(
    val id: String,
    val constantValue: String,
    val name: BiText,
    val formulaUsedIn: String,
    val derivationSteps: List<String>,
    val explanation: BiText,
    val rigFloorTip: BiText
)

@Serializable
data class WorkedExample(
    val id: String,
    val title: BiText,
    val category: BiText,
    val scenario: BiText,
    val givenData: List<BiText>,
    val steps: List<FormulaStep>,
    val fieldShortcut: FieldShortcut,
    val keyTakeaway: BiText
)

@Serializable
data class PracticeSubStep(
    val id: String,
    val prompt: BiText,
    val hintFormula: String,
    val expectedValue: Double,
    val unit: String,
    val tolerancePercent: Double = 3.0,
    val solutionExplanation: BiText
)

@Serializable
data class ManualPracticeProblem(
    val id: String,
    val title: BiText,
    val difficulty: BiText,
    val scenario: BiText,
    val givenData: List<BiText>,
    val subSteps: List<PracticeSubStep>
)
