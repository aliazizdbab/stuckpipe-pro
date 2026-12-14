package com.stuckpipe.pro.core.i18n

import kotlinx.serialization.Serializable

@Serializable
enum class AppLanguage {
    AR,
    EN
}

@Serializable
enum class ReportLanguageMode {
    ARABIC,
    ENGLISH,
    BILINGUAL
}

@Serializable
data class BiText(
    val ar: String,
    val en: String
) {
    fun get(lang: AppLanguage): String = if (lang == AppLanguage.AR) ar else en
    fun forReport(mode: ReportLanguageMode): String = when (mode) {
        ReportLanguageMode.ARABIC -> ar
        ReportLanguageMode.ENGLISH -> en
        ReportLanguageMode.BILINGUAL -> "$en | $ar"
    }
}

object AppStrings {
    fun t(lang: AppLanguage, ar: String, en: String): String =
        if (lang == AppLanguage.AR) ar else en

    val appTitle = BiText("StuckPipe Pro — هندسة الاستعصاء", "StuckPipe Pro")
    val navField = BiText("الميدان", "Field")
    val navWell = BiText("البئر والـ BHA", "Well & BHA")
    val navCalculators = BiText("الحاسبات", "Calculators")
    val navDiagnostics = BiText("التشخيص والتقرير", "Diag & Report")
    val navCatalog = BiText("الكتالوج", "API Catalog")
    val navAcademy = BiText("الأكاديمية", "Academy")
    val navTools = BiText("الكتالوج والتعلم", "Catalog & Learn")

    val save = BiText("حفظ", "Save")
    val saved = BiText("محفوظ", "Saved")
    val undo = BiText("تراجع", "Undo")
    val redo = BiText("إعادة", "Redo")

    val calcFreePoint = BiText("نقطة التحرر Free Point", "Free Point & MOP")
    val calcPillJar = BiText("السائل المحرر والـ Jar", "Spotting Pill & Jar")
    val calcBackOff = BiText("الفك العكسي Back-Off", "Back-Off & Twist")

    val liveFormulaTitle = BiText("شرح المعادلة والتعويض الحي", "Live Equation & Substitution")
    val fieldShortcutTitle = BiText("الاختصار الحقلي اليدوي بالآلة الحاسبة", "Rig-Floor Manual Shortcut")
    val unitCancellationTitle = BiText("تتبع إلغاء الوحدات", "Unit Cancellation Trace")
    val manualPracticeTitle = BiText("وضع اختبر نفسك — الحساب اليدوي", "Test Yourself — Manual Practice")
}
