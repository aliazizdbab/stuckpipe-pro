package com.stuckpipe.pro.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.stuckpipe.pro.core.i18n.AppLanguage
import com.stuckpipe.pro.core.i18n.AppStrings
import com.stuckpipe.pro.core.theme.FormulaPalette
import com.stuckpipe.pro.domain.engine.AcademyEngine
import com.stuckpipe.pro.domain.model.LiveSubstitutionSheet
import com.stuckpipe.pro.ui.components.LiveEquationPanel
import com.stuckpipe.pro.ui.components.SectionCard
import com.stuckpipe.pro.ui.components.parseLocalizedDoubleOrNull

/**
 * Dedicated Manual Calculation Academy:
 * 1. Oilfield Constant Derivations (0.052, 1029.4, 65.5, 735294, 0.096167)
 * 2. Step-by-Step Worked Examples with Live Substitution Cards
 * 3. "Test Yourself" Guided Manual Calculator Practice (hides final answer, verifies user math!)
 */
@Composable
fun AcademyScreen(language: AppLanguage) {
    var tab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(
                selected = tab == 0,
                onClick = { tab = 0 },
                text = { Text(AppStrings.t(language, "اشتقاق الثوابت", "Constants"), maxLines = 1) }
            )
            Tab(
                selected = tab == 1,
                onClick = { tab = 1 },
                text = { Text(AppStrings.t(language, "أمثلة محلولة", "Worked Examples"), maxLines = 1) }
            )
            Tab(
                selected = tab == 2,
                onClick = { tab = 2 },
                text = { Text(AppStrings.t(language, "اختبر نفسك", "Test Yourself"), maxLines = 1) }
            )
        }

        when (tab) {
            0 -> ConstantDerivationsTab(language)
            1 -> WorkedExamplesTab(language)
            else -> ManualPracticeTab(language)
        }
    }
}

@Composable
private fun ConstantDerivationsTab(language: AppLanguage) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = AppStrings.t(
                            language,
                            "افهم مصدر كل ثابت هندسي في حقول النفط بدلاً من حفظه — لتتمكن من الحساب بالآلة الحاسبة على البريمة بدون أي تطبيق!",
                            "Understand where every oilfield constant comes from instead of blind memorization — so you can calculate manually on the rig floor without any app!"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        items(AcademyEngine.constantDerivations, key = { it.id }) { cd ->
            SectionCard(
                title = "${cd.constantValue}  —  ${cd.name.get(language)}"
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = cd.formulaUsedIn,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(2.dp))
                        cd.derivationSteps.forEachIndexed { i, line ->
                            Text(
                                text = "${i + 1}. $line",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
                Text(cd.explanation.get(language), style = MaterialTheme.typography.bodySmall)
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(6.dp))
                        Text(cd.rigFloorTip.get(language), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkedExamplesTab(language: AppLanguage) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(AcademyEngine.workedExamples, key = { it.id }) { ex ->
            SectionCard(
                title = ex.title.get(language),
                subtitle = ex.category.get(language)
            ) {
                Text(ex.scenario.get(language), style = MaterialTheme.typography.bodyMedium)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(AppStrings.t(language, "المعطيات:", "Given Data:"), style = MaterialTheme.typography.labelLarge)
                        ex.givenData.forEach { g ->
                            Text("• ${g.get(language)}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
                LiveEquationPanel(
                    sheet = LiveSubstitutionSheet(
                        title = ex.title,
                        steps = ex.steps,
                        fieldShortcut = ex.fieldShortcut
                    ),
                    language = language,
                    initiallyExpanded = true
                )
                Surface(
                    color = FormulaPalette.SafeGreen.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, FormulaPalette.SafeGreen.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "★ ${ex.keyTakeaway.get(language)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ManualPracticeTab(language: AppLanguage) {
    val userInputs = remember { mutableStateMapOf<String, String>() }
    val results = remember { mutableStateMapOf<String, AcademyEngine.VerificationResult>() }
    val revealedHints = remember { mutableStateMapOf<String, Boolean>() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = AppStrings.t(
                        language,
                        "وضع التدريب اليدوي: النتائج مخفية عمداً! استخدم الورقة والقلم أو الآلة الحاسبة، أدخل إجابتك لكل خطوة، وسيقوم المحرك الهندسي بتصحيح حلك فوراً.",
                        "Manual Practice Mode: Final answers are hidden! Grab a pocket calculator, compute each step by hand, enter your result, and verify your math instantly."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        items(AcademyEngine.practiceProblems, key = { it.id }) { problem ->
            SectionCard(
                title = problem.title.get(language),
                subtitle = problem.difficulty.get(language)
            ) {
                Text(problem.scenario.get(language), style = MaterialTheme.typography.bodyMedium)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        problem.givenData.forEach { g ->
                            Text("• ${g.get(language)}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        }
                    }
                }

                problem.subSteps.forEach { step ->
                    val inputVal = userInputs[step.id] ?: ""
                    val checkRes = results[step.id]
                    val hintShown = revealedHints[step.id] == true

                    Surface(
                        border = BorderStroke(
                            1.dp,
                            when {
                                checkRes?.isCorrect == true -> FormulaPalette.SafeGreen
                                checkRes?.isCorrect == false -> FormulaPalette.DangerRed
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            }
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(step.prompt.get(language), style = MaterialTheme.typography.labelLarge)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = inputVal,
                                    onValueChange = { userInputs[step.id] = it },
                                    label = { Text(if (step.unit.isNotBlank()) "Answer (${step.unit})" else "Answer") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        val num = inputVal.parseLocalizedDoubleOrNull()
                                        if (num != null) {
                                            results[step.id] = AcademyEngine.verifyUserAnswer(step, num)
                                        }
                                    }
                                ) {
                                    Text(AppStrings.t(language, "تحقق", "Check"))
                                }
                                OutlinedButton(onClick = { revealedHints[step.id] = !hintShown }) {
                                    Text(AppStrings.t(language, "تلميح", "Hint"))
                                }
                            }

                            if (hintShown) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = "Hint: ${step.hintFormula}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = FormulaPalette.VarAmber,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            if (checkRes != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (checkRes.isCorrect) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = FormulaPalette.SafeGreen)
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = checkRes.feedback.get(language),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (checkRes.isCorrect) FormulaPalette.SafeGreen else FormulaPalette.DangerRed,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
