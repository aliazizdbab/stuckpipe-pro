package com.stuckpipe.pro.domain.engine

import com.stuckpipe.pro.core.i18n.BiText
import com.stuckpipe.pro.core.units.UnitConverter
import com.stuckpipe.pro.domain.model.SafetyStatus
import com.stuckpipe.pro.domain.model.WellCaseState
import kotlin.math.abs

data class ValidationIssue(
    val id: String,
    val severity: SafetyStatus,
    val message: BiText,
    val autoFixable: Boolean = false
)

/**
 * Engineering Sanity Validator: Prevents costly rig-floor input mistakes
 * (ID >= OD, Casing Shoe > Bit Depth, Drill String length mismatch, Pore Pressure > Mud Weight)
 * and provides 1-tap safe auto-fix.
 */
object WellValidatorEngine {

    fun validate(well: WellCaseState): List<ValidationIssue> {
        val issues = mutableListOf<ValidationIssue>()
        val wb = well.wellbore

        if (wb.casingShoeMdFt > wb.bitDepthMdFt) {
            issues.add(
                ValidationIssue(
                    id = "shoe_gt_td",
                    severity = SafetyStatus.CRITICAL,
                    message = BiText(
                        "حذاء التغليف (${UnitConverter.fmt(wb.casingShoeMdFt, 0)} ft) أعمق من عمق الدقاق (${UnitConverter.fmt(wb.bitDepthMdFt, 0)} ft)!",
                        "Casing Shoe (${UnitConverter.fmt(wb.casingShoeMdFt, 0)} ft) exceeds Bit Depth (${UnitConverter.fmt(wb.bitDepthMdFt, 0)} ft)!"
                    ),
                    autoFixable = true
                )
            )
        }

        if (wb.kopOrWindowMdFt > wb.bitDepthMdFt) {
            issues.add(
                ValidationIssue(
                    id = "kop_gt_td",
                    severity = SafetyStatus.CAUTION,
                    message = BiText(
                        "عمق KOP (${UnitConverter.fmt(wb.kopOrWindowMdFt, 0)} ft) أكبر من عمق الدقاق.",
                        "KOP / Window MD (${UnitConverter.fmt(wb.kopOrWindowMdFt, 0)} ft) exceeds Bit Depth."
                    ),
                    autoFixable = true
                )
            )
        }

        if (wb.porePressurePpg > wb.mudWeightPpg) {
            issues.add(
                ValidationIssue(
                    id = "underbalanced",
                    severity = SafetyStatus.CRITICAL,
                    message = BiText(
                        "تحذير تحت الاتزان (Underbalanced): ضغط المسام (${UnitConverter.fmt(wb.porePressurePpg, 2)} ppg) أعلى من كثافة الطين (${UnitConverter.fmt(wb.mudWeightPpg, 2)} ppg)!",
                        "UNDERBALANCED ALERT: Pore Pressure (${UnitConverter.fmt(wb.porePressurePpg, 2)} ppg) exceeds Mud Weight (${UnitConverter.fmt(wb.mudWeightPpg, 2)} ppg)!"
                    ),
                    autoFixable = false
                )
            )
        }

        val totalStringLen = well.drillString.sumOf { it.lengthFt }
        val diff = totalStringLen - wb.bitDepthMdFt
        if (well.drillString.isNotEmpty() && abs(diff) > 15.0) {
            issues.add(
                ValidationIssue(
                    id = "string_len_mismatch",
                    severity = SafetyStatus.CAUTION,
                    message = BiText(
                        "مجموع أطوال عمود الحفر (${UnitConverter.fmt(totalStringLen, 0)} ft) لا يطابق عمق الدقاق (${UnitConverter.fmt(wb.bitDepthMdFt, 0)} ft) بفارق ${UnitConverter.fmt(diff, 0)} ft.",
                        "Total Drill String length (${UnitConverter.fmt(totalStringLen, 0)} ft) differs from Bit Depth (${UnitConverter.fmt(wb.bitDepthMdFt, 0)} ft) by ${UnitConverter.fmt(diff, 0)} ft."
                    ),
                    autoFixable = true
                )
            )
        }

        well.drillString.forEach { sec ->
            if (sec.idIn >= sec.odIn && sec.odIn > 0.0) {
                issues.add(
                    ValidationIssue(
                        id = "bad_id_od_${sec.id}",
                        severity = SafetyStatus.CRITICAL,
                        message = BiText(
                            "خطأ أبعاد في ${sec.name}: القطر الداخلي ID (${sec.idIn}\") ≥ القطر الخارجي OD (${sec.odIn}\")!",
                            "Geometry error in ${sec.name}: ID (${sec.idIn}\") ≥ OD (${sec.odIn}\")!"
                        ),
                        autoFixable = true
                    )
                )
            }
            if (sec.odIn > wb.openHoleSizeIn && sec.category != com.stuckpipe.pro.domain.model.PipeCategory.BIT_HOLE) {
                issues.add(
                    ValidationIssue(
                        id = "od_gt_oh_${sec.id}",
                        severity = SafetyStatus.CAUTION,
                        message = BiText(
                            "القطر الخارجي لـ ${sec.name} (${sec.odIn}\") أكبر من قطر الحفرة المفتوحة (${wb.openHoleSizeIn}\").",
                            "${sec.name} OD (${sec.odIn}\") exceeds Open Hole size (${wb.openHoleSizeIn}\")."
                        ),
                        autoFixable = false
                    )
                )
            }
        }

        return issues
    }

    /**
     * Safely fixes auto-fixable geometry mismatches (reconciles top drill pipe to match bit depth,
     * clamps shoe/KOP to bit depth, and corrects invalid ID >= OD).
     */
    fun autoFix(well: WellCaseState): WellCaseState {
        var wb = well.wellbore
        if (wb.casingShoeMdFt > wb.bitDepthMdFt) {
            wb = wb.copy(casingShoeMdFt = (wb.bitDepthMdFt * 0.75).coerceAtLeast(100.0))
        }
        if (wb.kopOrWindowMdFt > wb.bitDepthMdFt) {
            wb = wb.copy(kopOrWindowMdFt = (wb.bitDepthMdFt * 0.5).coerceAtLeast(0.0))
        }

        var fixedString = well.drillString.map { sec ->
            if (sec.idIn >= sec.odIn && sec.odIn > 0.5) {
                sec.copy(idIn = (sec.odIn - 0.75).coerceAtLeast(0.5))
            } else sec
        }.sortedBy { it.orderFromBit }

        if (fixedString.isNotEmpty()) {
            val lowerSum = fixedString.dropLast(1).sumOf { it.lengthFt }
            val topNeeded = (wb.bitDepthMdFt - lowerSum).coerceAtLeast(30.0)
            val top = fixedString.last().copy(lengthFt = topNeeded)
            fixedString = fixedString.dropLast(1) + top
        }

        return well.copy(wellbore = wb, drillString = fixedString)
    }
}
