package com.stuckpipe.pro.domain.engine

import com.stuckpipe.pro.core.i18n.BiText
import com.stuckpipe.pro.domain.model.CirculationStatus
import com.stuckpipe.pro.domain.model.DiagnosticInput
import com.stuckpipe.pro.domain.model.DiagnosticResult
import com.stuckpipe.pro.domain.model.FormationType
import com.stuckpipe.pro.domain.model.LastOperation
import com.stuckpipe.pro.domain.model.MechanismScore
import com.stuckpipe.pro.domain.model.MudType
import com.stuckpipe.pro.domain.model.RotationStatus
import com.stuckpipe.pro.domain.model.WellboreGeometry
import kotlin.math.roundToInt

object DiagnosticsEngine {

    fun diagnose(
        input: DiagnosticInput,
        wellbore: WellboreGeometry,
        maxDlsDegPer100Ft: Double
    ): DiagnosticResult {
        var diffScore = 10.0
        var mechScore = 10.0
        var packScore = 10.0

        // 1. Circulation status — strongest discriminator (Industry Stuck Pipe Matrix)
        when (input.circulation) {
            CirculationStatus.FREE -> {
                diffScore += 40.0
                mechScore += 28.0
                packScore -= 5.0
            }
            CirculationStatus.RESTRICTED -> {
                packScore += 35.0
                mechScore += 15.0
                diffScore += 5.0
            }
            CirculationStatus.IMPOSSIBLE -> {
                packScore += 55.0
                mechScore += 10.0
                diffScore -= 8.0
            }
        }

        // 2. Rotation / Torque status
        when (input.rotation) {
            RotationStatus.IMPOSSIBLE -> {
                diffScore += 25.0
                packScore += 22.0
                mechScore += 15.0
            }
            RotationStatus.RESTRICTED -> {
                mechScore += 25.0
                packScore += 20.0
                diffScore += 8.0
            }
            RotationStatus.FREE -> {
                mechScore += 30.0 // e.g., Keyseat or Ledge while POOH can often rotate freely down/in-place
                diffScore -= 5.0
            }
        }

        // 3. Last operation before sticking
        when (input.lastOperation) {
            LastOperation.STATIC -> {
                diffScore += 35.0
                packScore += 12.0
            }
            LastOperation.POOH -> {
                mechScore += 35.0 // Keyseat / Ledge / Swabbed pack-off
                packScore += 18.0
            }
            LastOperation.RIH -> {
                mechScore += 30.0 // Undergauge hole / Ledge / Junk
                packScore += 15.0
            }
            LastOperation.DRILLING -> {
                packScore += 25.0
                mechScore += 20.0
            }
        }

        // 4. Formation type
        when (input.formation) {
            FormationType.SANDSTONE -> {
                diffScore += 22.0
            }
            FormationType.CARBONATE -> {
                diffScore += 14.0
                mechScore += 14.0
            }
            FormationType.SALT -> {
                mechScore += 25.0 // Mobile salt closure / undergauge
                packScore += 15.0
            }
            FormationType.SHALE -> {
                packScore += 28.0 // Cavings / sloughing shale
                if (wellbore.mudType == MudType.WBM) packScore += 10.0
            }
        }

        // 5. Overbalance, Dogleg & Cuttings indicators
        if (input.highOverbalance) diffScore += 18.0
        if (input.highDoglegPresent || maxDlsDegPer100Ft >= 3.0) mechScore += 22.0
        if (input.cuttingsIncreaseObserved) packScore += 22.0

        diffScore = diffScore.coerceAtLeast(2.0)
        mechScore = mechScore.coerceAtLeast(2.0)
        packScore = packScore.coerceAtLeast(2.0)

        val total = diffScore + mechScore + packScore
        val diffPct = ((diffScore / total) * 100.0).roundToInt()
        val mechPct = ((mechScore / total) * 100.0).roundToInt()
        val packPct = (100 - diffPct - mechPct).coerceAtLeast(1)

        val differential = MechanismScore(
            mechanismKey = "DIFFERENTIAL",
            title = BiText("الاستعصاء التفاضلي (Differential Sticking)", "Differential Sticking"),
            probabilityPercent = diffPct,
            rationale = BiText(
                "الدوران المفتوح للسائل + التوقف الثابت + وجود تكوين نفاذ (${input.formation.labelAr}) مع فرق ضغط موجب يثبت العمود داخل كعكة الطين (Filter Cake).",
                "Full circulation combined with static pipe across permeable formation (${input.formation.labelEn}) and high overbalance pins the BHA/string into filter cake."
            ),
            immediateActions = listOf(
                BiText("1. حافظ على دوران الطين بمعدل آمن وأوقف الزيادة العشوائية في السحب.", "1. Maintain safe circulation; avoid excessive overpull that embeds pipe deeper."),
                BiText("2. جهّز وضخ سائل تحرير (Spotting Pill) متوافق مع ${wellbore.mudType.name} لتفكيك كعكة الطين مع فحص التحكم في البئر.", "2. Spot an engineered ${wellbore.mudType.name}-compatible release pill across the stuck interval after verifying Well Control."),
                BiText("3. طبّق الضرب لأسفل (Jar DOWN) مع عزم يميني محسوب وتخفيف تدريجي للضغط الهيدروستاتيكي (U-Tube إن كان مسموحاً).", "3. Jar DOWN with controlled torque while soaking the pill; work pipe gently without exceeding API RP 7G combined limits."),
                BiText("4. نفّذ اختبار الاستطالة (Multi-Point Stretch) وحدد Free Point للتخطيط للـ Back-Off إذا لم يتحرر خلال 12–24 ساعة.", "4. Run Multi-Point Stretch / Wireline FPIT to plan Back-Off if pipe does not free within 12–24 hrs.")
            ),
            doNotDo = listOf(
                BiText("لا تسحب بأقصى شد مع عزم مرتفع في نفس الوقت (خطر كسر الأنبوب تحت الإجهاد المركب).", "Do NOT combine maximum overpull with high torque (combined yield failure risk)."),
                BiText("لا تضخ سائل تحرير خفيف قبل التحقق من أن ΔP_h لا يهبط تحت ضغط المسام (Kick Risk).", "Do NOT spot an unweighted pill without checking hydrostatic overbalance against pore pressure.")
            )
        )

        val mechanical = MechanismScore(
            mechanismKey = "MECHANICAL",
            title = BiText("الاستعصاء الميكانيكي / الكي سيت / الحواف (Mechanical / Keyseat / Ledge)", "Mechanical / Keyseat / Ledge Sticking"),
            probabilityPercent = mechPct,
            rationale = BiText(
                "حدوث الاستعصاء أثناء الحركة (${input.lastOperation.labelAr}) مع احتمال وجود حافة صخرية أو أخدود Keyseat (أعلى DLS = ${"%.1f".format(maxDlsDegPer100Ft)}°/100ft) أو تضيق حفرة.",
                "Sticking while moving (${input.lastOperation.labelEn}) with wellbore geometry/doglegs (Max DLS = ${"%.1f".format(maxDlsDegPer100Ft)}°/100ft) points to keyseating, ledges, or undergauge hole."
            ),
            immediateActions = listOf(
                BiText("1. طبّق القوة والضرب بالـ Jar في الاتجاه المعاكس لآخر حركة قبل الاستعصاء فوراً (إذا علق أثناء POOH ← اضرب لأسفل Jar DOWN؛ إذا علق أثناء RIH ← اضرب لأعلى Jar UP).", "1. Apply force and Jar OPPOSITE to the direction of travel prior to sticking (stuck POOH → Jar DOWN; stuck RIH → Jar UP)."),
                BiText("2. في حال Keyseat أثناء POOH: أوقف السحب لأعلى فوراً، خفف الحمل واضرب لأسفل بعزم منخفض جداً.", "2. For Keyseat while POOH: STOP pulling up immediately; slack off and Jar DOWN with zero/minimal torque."),
                BiText("3. حافظ على الدوران (Circulation) لمنع ترسب الفتات وتراكم Pack-Off ثانوي.", "3. Keep circulating to prevent secondary cuttings settling and pack-off."),
                BiText("4. في التكوينات الملحية (Salt) أو الكربوناتية: فكر في ضخ سائل ماء عذب/حمض HCl فقط إذا كان طين البئر WBM متوافقاً.", "4. In Salt/Carbonate formations: consider fresh-water or HCl acid pill ONLY if mud system is compatible.")
            ),
            doNotDo = listOf(
                BiText("لا تضرب بالـ Jar في نفس اتجاه الحركة التي سببت الاستعصاء (سيزيد تثبيت الأنبوب بقوة!).", "Do NOT jar in the same direction of motion that caused sticking (wedges the BHA tighter!).")
            )
        )

        val packOff = MechanismScore(
            mechanismKey = "PACK_OFF",
            title = BiText("انسداد الفراغ الحلقي / عدم استقرار الحفرة (Pack-Off / Wellbore Instability)", "Pack-Off / Bridge / Wellbore Instability"),
            probabilityPercent = packPct,
            rationale = BiText(
                "تقييد أو انعدام الدوران (${input.circulation.labelAr}) مع طبيعة الصخر (${input.formation.labelAr}) يشير لتراكم فتات الحفر أو انهيار طفل صخري (Cavings/Sloughing) حول الـ BHA.",
                "Restricted/lost circulation (${input.circulation.labelEn}) with ${input.formation.labelEn} indicates cuttings bed avalanche, cavings bridge, or reactive shale pack-off around the BHA."
            ),
            immediateActions = listOf(
                BiText("1. خفّض ضغط المضخة فوراً إلى 200–400 psi (محاولة استعادة الدوران ببطء دون تكسير التكوين Lost Circulation).", "1. Limit pump pressure to 200–400 psi; attempt to gently re-establish circulation without fracturing formation."),
                BiText("2. حاول العمل بالعمود لأسفل (Work Down / Jar DOWN) مع عزم منخفض لكسر الجسر الصخري.", "2. Work string downward and Jar DOWN with controlled low torque to break the bridge."),
                BiText("3. بمجرد عودة الدوران، نظّف الحفرة بدورات Hi-Vis Sweeps وزِد لزوجة/تثبيط الطين قبل سحب العمود.", "3. Once circulation returns, circulate hole clean with engineered sweeps and treat mud inhibition before POOH."),
                BiText("4. إذا تعذر فتح الدوران نهائياً، حدد Free Point ونفّذ خطة الـ Back-Off أو القطع الكيميائي.", "4. If annulus stays completely plugged, confirm Free Point and prepare Back-Off / Chemical Cutter plan.")
            ),
            doNotDo = listOf(
                BiText("لا ترفع ضغط المضخة بشكل مفرط فوق حد كسر التكوين (FIT/LOT) لتجنب فقدان الدوران أو انفجار البئر.", "Do NOT over-pressure the annulus above LOT/FIT (causes lost circulation or underground blowout)."),
                BiText("لا تسحب لأعلى بقوة عالية أثناء انسداد الحفرة (قد يسبب Swabbing ودخول مائع طبقي Kick!).", "Do NOT pull high overpull into a tight pack-off (causes swabbing and well-control kick!).")
            )
        )

        val ranked = listOf(differential, mechanical, packOff).sortedByDescending { it.probabilityPercent }
        val top = ranked.first()
        val summary = BiText(
            "السبب الأكثر احتمالاً: ${top.title.ar} بنسبة ${top.probabilityPercent}%. يُرجى اتباع خطة الاستجابة الفورية أدناه ومراجعة حدود السلامة API RP 7G.",
            "Primary Suspected Mechanism: ${top.title.en} (${top.probabilityPercent}%). Follow the prioritized action plan below and verify API RP 7G & Well Control guardrails."
        )

        return DiagnosticResult(ranked, summary)
    }
}
