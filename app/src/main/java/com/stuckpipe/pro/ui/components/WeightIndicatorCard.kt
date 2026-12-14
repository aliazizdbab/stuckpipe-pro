package com.stuckpipe.pro.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.stuckpipe.pro.core.i18n.AppLanguage
import com.stuckpipe.pro.core.i18n.AppStrings
import com.stuckpipe.pro.core.theme.FormulaPalette
import com.stuckpipe.pro.core.units.UnitConverter
import com.stuckpipe.pro.core.units.UnitSystem
import com.stuckpipe.pro.domain.model.StringWeightSummary

/**
 * Displays Complete Drill String Air Weight, Buoyed Weight (Vertical & Axial),
 * Expected Static / Pickup / Slack-Off Hookloads, and Rig Weight Indicator Calibration Check.
 */
@Composable
fun WeightIndicatorVerificationCard(
    summary: StringWeightSummary,
    language: AppLanguage,
    unitSystem: UnitSystem,
    showEquations: Boolean = false,
    onObservedHookloadChanged: (Double?) -> Unit
) {
    SectionCard(
        title = AppStrings.t(
            language,
            "الوزن الكلي لعمود الحفر والتحقق من مؤشر الوزن (Weight Indicator Check)",
            "Full Drill String Weight & Weight Indicator Check"
        ),
        subtitle = AppStrings.t(
            language,
            "قارن حمل الخطاف النظري المتوقع مع قراءة مؤشر الوزن على البريمة للتأكد من دقته قبل أي حساب",
            "Compare theoretical full-string Hookload against rig Weight Indicator gauge to verify calibration"
        )
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiTile(
                label = AppStrings.t(language, "وزن العمود في الهواء", "Total Air Weight"),
                value = UnitConverter.fmtForce(summary.totalAirWeightKlb, unitSystem),
                accent = FormulaPalette.VarBlue,
                modifier = Modifier.weight(1f)
            )
            KpiTile(
                label = AppStrings.t(language, "المغمور (رأسي / محوري)", "Buoyed (Vert / Axial)"),
                value = "${UnitConverter.fmt(UnitConverter.forceFromUs(summary.totalBuoyedVerticalKlb, unitSystem), 1)} / ${UnitConverter.fmtForce(summary.totalBuoyedAxialKlb, unitSystem)}",
                accent = FormulaPalette.VarTeal,
                modifier = Modifier.weight(1f)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiTile(
                label = AppStrings.t(language, "الهوك لود النظري (دوران حر)", "Expected Static HL"),
                value = UnitConverter.fmtForce(summary.expectedStaticHookloadKlb, unitSystem),
                accent = FormulaPalette.SafeGreen,
                modifier = Modifier.weight(1f)
            )
            KpiTile(
                label = AppStrings.t(language, "المتوقع (سحب PU / إنزال SO)", "Expected PU / SO"),
                value = "${UnitConverter.fmt(UnitConverter.forceFromUs(summary.expectedPickupHookloadKlb, unitSystem), 0)} / ${UnitConverter.fmt(UnitConverter.forceFromUs(summary.expectedSlackOffHookloadKlb, unitSystem), 0)} ${UnitConverter.forceUnit(unitSystem)}",
                accent = FormulaPalette.VarPurple,
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            text = AppStrings.t(
                language,
                "تفصيل الوزن الجاف: BHA = ${UnitConverter.fmtForce(summary.bhaAirWeightKlb, unitSystem)}  +  Drill Pipe = ${UnitConverter.fmtForce(summary.dpAirWeightKlb, unitSystem)}  |  الكتلة المتحركة = ${UnitConverter.fmtForce(summary.travelingBlockKlb, unitSystem)}",
                "Air Breakdown: BHA = ${UnitConverter.fmtForce(summary.bhaAirWeightKlb, unitSystem)}  +  Drill Pipe = ${UnitConverter.fmtForce(summary.dpAirWeightKlb, unitSystem)}  |  Block = ${UnitConverter.fmtForce(summary.travelingBlockKlb, unitSystem)}"
            ),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        NumericField(
            label = AppStrings.t(
                language,
                "قراءة مؤشر الوزن الفعلية (دوران حر Rotating Off-Bottom)",
                "Actual Rig Weight Indicator (Rotating Off-Bottom HL)"
            ),
            value = UnitConverter.forceFromUs(summary.observedRotatingHookloadKlb ?: 0.0, unitSystem),
            unit = UnitConverter.forceUnit(unitSystem),
            decimals = 1,
            modifier = Modifier.fillMaxWidth()
        ) { entered ->
            val klb = UnitConverter.forceToUs(entered, unitSystem)
            onObservedHookloadChanged(if (klb > 0.0) klb else null)
        }

        SafetyStatusBanner(
            status = summary.indicatorStatus,
            title = if (summary.indicatorErrorKlb != null) {
                AppStrings.t(
                    language,
                    "فارق مؤشر الوزن: ${UnitConverter.fmtForce(summary.indicatorErrorKlb, unitSystem)} (${UnitConverter.fmt(summary.indicatorErrorPercent ?: 0.0, 1)}%)",
                    "Weight Indicator Offset: ${UnitConverter.fmtForce(summary.indicatorErrorKlb, unitSystem)} (${UnitConverter.fmt(summary.indicatorErrorPercent ?: 0.0, 1)}%)"
                )
            } else {
                AppStrings.t(language, "فحص معايرة مؤشر الوزن", "Weight Indicator Calibration Check")
            },
            detail = summary.indicatorMessage.get(language)
        )

        if (showEquations) {
            LiveEquationPanel(sheet = summary.equationSheet, language = language, initiallyExpanded = false)
        }
    }
}
