package com.stuckpipe.pro.core.units

import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.abs

@Serializable
enum class UnitSystem {
    US_OILFIELD,
    METRIC_SI
}

object UnitConverter {
    const val FT_TO_M = 0.3048
    const val IN_TO_MM = 25.4
    const val KLB_TO_KN = 4.4482216153
    const val PPG_TO_SG = 0.1198264273 // 1 / 8.34540445
    const val BBL_TO_M3 = 0.1589872949
    const val PSI_TO_BAR = 0.0689475729
    const val FTLBS_TO_NM = 1.3558179483
    const val BBL_PER_FT_TO_M3_PER_M = BBL_TO_M3 / FT_TO_M
    const val IN_PER_KLB_TO_MM_PER_KN = IN_TO_MM / KLB_TO_KN
    const val PPF_TO_KG_PER_M = 1.4881639436

    fun depthFromUs(ft: Double, sys: UnitSystem): Double =
        if (sys == UnitSystem.US_OILFIELD) ft else ft * FT_TO_M

    fun depthToUs(value: Double, sys: UnitSystem): Double =
        if (sys == UnitSystem.US_OILFIELD) value else value / FT_TO_M

    fun smallLenFromUs(inch: Double, sys: UnitSystem): Double =
        if (sys == UnitSystem.US_OILFIELD) inch else inch * IN_TO_MM

    fun smallLenToUs(value: Double, sys: UnitSystem): Double =
        if (sys == UnitSystem.US_OILFIELD) value else value / IN_TO_MM

    fun forceFromUs(klb: Double, sys: UnitSystem): Double =
        if (sys == UnitSystem.US_OILFIELD) klb else klb * KLB_TO_KN

    fun forceToUs(value: Double, sys: UnitSystem): Double =
        if (sys == UnitSystem.US_OILFIELD) value else value / KLB_TO_KN

    fun mudWeightFromUs(ppg: Double, sys: UnitSystem): Double =
        if (sys == UnitSystem.US_OILFIELD) ppg else ppg * PPG_TO_SG

    fun mudWeightToUs(value: Double, sys: UnitSystem): Double =
        if (sys == UnitSystem.US_OILFIELD) value else value / PPG_TO_SG

    fun volumeFromUs(bbl: Double, sys: UnitSystem): Double =
        if (sys == UnitSystem.US_OILFIELD) bbl else bbl * BBL_TO_M3

    fun volumeToUs(value: Double, sys: UnitSystem): Double =
        if (sys == UnitSystem.US_OILFIELD) value else value / BBL_TO_M3

    fun pressureFromUs(psi: Double, sys: UnitSystem): Double =
        if (sys == UnitSystem.US_OILFIELD) psi else psi * PSI_TO_BAR

    fun pressureToUs(value: Double, sys: UnitSystem): Double =
        if (sys == UnitSystem.US_OILFIELD) value else value / PSI_TO_BAR

    fun torqueFromUs(ftLbs: Double, sys: UnitSystem): Double =
        if (sys == UnitSystem.US_OILFIELD) ftLbs else ftLbs * FTLBS_TO_NM

    fun torqueToUs(value: Double, sys: UnitSystem): Double =
        if (sys == UnitSystem.US_OILFIELD) value else value / FTLBS_TO_NM

    fun linearWeightFromUs(ppf: Double, sys: UnitSystem): Double =
        if (sys == UnitSystem.US_OILFIELD) ppf else ppf * PPF_TO_KG_PER_M

    fun stretchSlopeFromUs(inPerKlb: Double, sys: UnitSystem): Double =
        if (sys == UnitSystem.US_OILFIELD) inPerKlb else inPerKlb * IN_PER_KLB_TO_MM_PER_KN

    fun capacityFromUs(bblPerFt: Double, sys: UnitSystem): Double =
        if (sys == UnitSystem.US_OILFIELD) bblPerFt else bblPerFt * BBL_PER_FT_TO_M3_PER_M

    fun depthUnit(sys: UnitSystem) = if (sys == UnitSystem.US_OILFIELD) "ft" else "m"
    fun smallLenUnit(sys: UnitSystem) = if (sys == UnitSystem.US_OILFIELD) "in" else "mm"
    fun forceUnit(sys: UnitSystem) = if (sys == UnitSystem.US_OILFIELD) "klb" else "kN"
    fun mudUnit(sys: UnitSystem) = if (sys == UnitSystem.US_OILFIELD) "ppg" else "sg"
    fun volumeUnit(sys: UnitSystem) = if (sys == UnitSystem.US_OILFIELD) "bbl" else "m³"
    fun pressureUnit(sys: UnitSystem) = if (sys == UnitSystem.US_OILFIELD) "psi" else "bar"
    fun torqueUnit(sys: UnitSystem) = if (sys == UnitSystem.US_OILFIELD) "ft-lbs" else "N·m"
    fun linearWeightUnit(sys: UnitSystem) = if (sys == UnitSystem.US_OILFIELD) "ppf" else "kg/m"
    fun slopeUnit(sys: UnitSystem) = if (sys == UnitSystem.US_OILFIELD) "in/klb" else "mm/kN"
    fun capacityUnit(sys: UnitSystem) = if (sys == UnitSystem.US_OILFIELD) "bbl/ft" else "m³/m"

    fun fmt(value: Double, decimals: Int = 2): String {
        if (value.isNaN() || value.isInfinite()) return "—"
        val safe = if (abs(value) < 1e-12) 0.0 else value
        return String.format(Locale.US, "%.${decimals}f", safe)
    }

    fun fmtDepth(ft: Double, sys: UnitSystem, decimals: Int = 0): String =
        "${fmt(depthFromUs(ft, sys), decimals)} ${depthUnit(sys)}"

    fun fmtForce(klb: Double, sys: UnitSystem, decimals: Int = 1): String =
        "${fmt(forceFromUs(klb, sys), decimals)} ${forceUnit(sys)}"

    fun fmtVolume(bbl: Double, sys: UnitSystem, decimals: Int = 1): String =
        "${fmt(volumeFromUs(bbl, sys), decimals)} ${volumeUnit(sys)}"

    fun fmtPressure(psi: Double, sys: UnitSystem, decimals: Int = 0): String =
        "${fmt(pressureFromUs(psi, sys), decimals)} ${pressureUnit(sys)}"

    fun fmtTorque(ftLbs: Double, sys: UnitSystem, decimals: Int = 0): String =
        "${fmt(torqueFromUs(ftLbs, sys), decimals)} ${torqueUnit(sys)}"

    fun fmtMud(ppg: Double, sys: UnitSystem, decimals: Int = 2): String =
        "${fmt(mudWeightFromUs(ppg, sys), decimals)} ${mudUnit(sys)}"
}
