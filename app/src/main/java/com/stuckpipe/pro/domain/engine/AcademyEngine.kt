package com.stuckpipe.pro.domain.engine

import com.stuckpipe.pro.core.i18n.BiText
import com.stuckpipe.pro.domain.model.ConstantDerivation
import com.stuckpipe.pro.domain.model.FieldShortcut
import com.stuckpipe.pro.domain.model.FormulaStep
import com.stuckpipe.pro.domain.model.ManualPracticeProblem
import com.stuckpipe.pro.domain.model.PracticeSubStep
import com.stuckpipe.pro.domain.model.VarColorTag
import com.stuckpipe.pro.domain.model.VariableChip
import com.stuckpipe.pro.domain.model.WorkedExample
import kotlin.math.abs

object AcademyEngine {

    /**
     * Explains where every famous oilfield constant comes from mathematically so engineers
     * understand and remember how to calculate on the rig floor without relying on an app.
     */
    val constantDerivations: List<ConstantDerivation> = listOf(
        ConstantDerivation(
            id = "c_0052",
            constantValue = "0.052",
            name = BiText("ثابت الضغط الهيدروستاتيكي (Hydrostatic Gradient Factor)", "Hydrostatic Gradient Constant (0.052)"),
            formulaUsedIn = "P_h (psi) = 0.052 × MW (ppg) × TVD (ft)",
            derivationSteps = listOf(
                "1 US Gallon = 231 in³",
                "Consider a 1 in × 1 in column of height 1 ft (= 12 in): Volume = 12 in³",
                "Volume in gallons = 12 in³ ÷ 231 in³/gal = 0.051948 gal",
                "Weight of 1 ft of 1 ppg fluid on 1 in² area = 0.051948 psi ≈ 0.052 psi/(ppg·ft)"
            ),
            explanation = BiText(
                "الثابت 0.052 يحوّل كثافة الطين (رطل/جالون) والعمق الرأسي (قدم) مباشرة إلى ضغط (رطل/بوصة مربعة). تذكّر دائماً أنه يستخدم TVD وليس MD!",
                "The constant 0.052 converts Mud Weight (ppg) × True Vertical Depth (ft) directly to pressure (psi). Always use TVD, never MD!"
            ),
            rigFloorTip = BiText(
                "نصيحة البريمة: كل زيادة أو نقص بمقدار 1 ppg على ارتفاع 1,000 ft TVD تغيّر الضغط الهيدروستاتيكي بمقدار 52 psi بالضبط.",
                "Rig-Floor Rule: Every 1.0 ppg change over 1,000 ft TVD shifts bottomhole pressure by exactly 52 psi."
            )
        ),
        ConstantDerivation(
            id = "c_10294",
            constantValue = "1029.4",
            name = BiText("ثابت السعة الحجمية للأنابيب والفراغ الحلقي", "Pipe & Annular Capacity Constant (1029.4)"),
            formulaUsedIn = "C_int = ID² / 1029.4   |   C_ann = (D_h² − D_p²) / 1029.4  [bbl/ft]",
            derivationSteps = listOf(
                "1 Oilfield Barrel (bbl) = 42 gal × 231 in³/gal = 9,702 in³",
                "Volume of 1 ft (= 12 in) cylinder of diameter D (in): V = (π / 4) × D² × 12 = 3π × D² = 9.42478 × D² in³",
                "Volume in barrels per foot: C = (9.42478 × D²) / 9,702 = D² / (9,702 / 9.42478)",
                "9,702 ÷ 9.42478 = 1,029.41 ≈ 1029.4"
            ),
            explanation = BiText(
                "يمثل الرقم 1029.4 حاصل قسمة حجم البرميل بالبوصة المكعبة (9702) على (3π)، مما يتيح لك حساب السعة بـ bbl/ft مباشرة بتربيع القطر بالبوصة.",
                "1029.4 equals 1 barrel in cubic inches (9,702) divided by 3π, letting you compute bbl/ft directly from diameters in inches."
            ),
            rigFloorTip = BiText(
                "نصيحة البريمة: لحساب السعة لـ 1,000 قدم ذهنياً، اقسم D² على 1.03! مثال: لأنبوب ID=4.276 in ← 4.276² / 1.0294 ≈ 17.76 bbl لكل 1,000 قدم.",
                "Rig-Floor Tip: For barrels per 1,000 ft, divide D² by 1.0294 (roughly D²)! Example: 4.276² ÷ 1.0294 = 17.76 bbl per 1,000 ft."
            )
        ),
        ConstantDerivation(
            id = "c_655",
            constantValue = "65.5",
            name = BiText("ثابت معامل الطفو (كثافة الصلب بوحدة ppg)", "Buoyancy Factor Constant (Steel Density = 65.5 ppg)"),
            formulaUsedIn = "BF = 1 − (MW_ppg / 65.5)",
            derivationSteps = listOf(
                "Density of Oilfield Steel = 490 lb/ft³ (specific gravity = 7.85)",
                "1 ft³ = 7.48052 US gallons",
                "Steel density in ppg = 490 lb/ft³ ÷ 7.48052 gal/ft³ = 65.503 ppg ≈ 65.5 ppg",
                "By Archimedes' Principle: BF = (ρ_steel − ρ_mud) / ρ_steel = 1 − MW / 65.5"
            ),
            explanation = BiText(
                "كلما زادت كثافة الطين قلّ الوزن الظاهري للعمود في البئر بسبب قوة الطفو. عند طين 13.1 ppg يكون معامل الطفو بالضبط 1 − 13.1/65.5 = 0.80!",
                "Higher mud weight increases buoyancy and reduces submerged string weight. At 13.1 ppg mud, BF = 1 − 13.1/65.5 = 0.800 exactly!"
            ),
            rigFloorTip = BiText(
                "نصيحة البريمة: في الطين العادي (10–13 ppg) يكون معامل الطفو دائماً بين 0.85 و 0.80. إذا خرج رقمك بعيداً عن ذلك راجع حسابك فوراً!",
                "Rig-Floor Sanity Check: For typical 10–13 ppg mud, BF is always between 0.85 and 0.80. If your calculator gives anything else, recheck!"
            )
        ),
        ConstantDerivation(
            id = "c_735294",
            constantValue = "735,294",
            name = BiText("ثابت نقطة التحرر بالوزن الاسمي للأنبوب (Free Point Shortcut)", "Free Point Manual Weight Constant (735,294)"),
            formulaUsedIn = "L_free (ft) = (735,294 × W_dp × ΔL_in) / ΔF_lbs",
            derivationSteps = listOf(
                "Exact Hooke's Law: L = (E × A × ΔL_in) / (12 × ΔF_lbs),  with E = 30,000,000 psi",
                "Weight of 1 ft of steel with cross-sectional area A (in²): W_dp = A × (490 lb/ft³ ÷ 144 in²/ft²) = 3.4028 × A",
                "Therefore A ≈ W_dp / 3.40",
                "Substitute A into Hooke's Law: E / (12 × 3.40) = 30,000,000 / 40.8 = 735,294"
            ),
            explanation = BiText(
                "يغنيك هذا الثابت عن حفظ جداول المساحة المقطعية A للأنابيب على البريمة! يكفي أن تعرف وزن الأنبوب الاسمي (مثل 19.5 ppf)، وتذكر أن الأنابيب المستعملة Premium تكون مساحتها ~80–90% لذا يكون العمق الحقيقي أقل قليلاً.",
                "Eliminates looking up steel cross-sectional area A on the rig floor! Just plug in nominal weight (e.g., 19.5 ppf), remembering worn Premium pipe has 80–90% area so true free point is slightly shallower."
            ),
            rigFloorTip = BiText(
                "نصيحة البريمة: احفظ أن K_fp لأنبوب 5\" 19.5 ppf الجديد ≈ 14.3 مليون (735,294 × 19.5) وللبريميوم ≈ 10.75 مليون!",
                "Rig-Floor Tip: For 5\" 19.5 ppf DP, E·A/12 ≈ 13.2M (New) and 10.75M (Premium 80%). Multiply by ΔL_in / ΔF_lbs directly!"
            )
        ),
        ConstantDerivation(
            id = "c_0096167",
            constantValue = "0.096167",
            name = BiText("ثابت API RP 7G للشد والعزم المركب", "API RP 7G Combined Tension–Torque Factor (0.096167)"),
            formulaUsedIn = "Q_t = 0.096167 × (J / D) × √(Y_m² − (P / A)²)",
            derivationSteps = listOf(
                "Max torsional shear stress on outer surface: τ = (T_in·lbs × (D / 2)) / J",
                "Convert torque to ft-lbs (T_in·lbs = 12 × Q_t): τ = (6 × Q_t × D) / J",
                "By Von Mises Distortion Energy Theory: σ_axial² + 3τ² = Y_m²  →  τ_allow = (1 / √3) × √(Y_m² − (P/A)²)",
                "Solve for Q_t: Q_t = (1 / (6√3)) × (J / D) × √(...) = 0.096225 (API standard rounded: 0.096167)"
            ),
            explanation = BiText(
                "تثبت هذه المعادلة الهندسية لماذا ينكسر الأنبوب عند سحب أقل بكثير من حده الأقصى إذا طبّقت عليه عزماً (Torque) في نفس اللحظة!",
                "This API RP 7G equation proves mathematically why drill pipe fails at much lower tension whenever surface torque is applied simultaneously."
            ),
            rigFloorTip = BiText(
                "نصيحة البريمة: عند السحب فوق 80% من خضوع الشد، صفّر العزم (Zero Torque) أولاً لتحافظ على كامل قدرة الأنبوب.",
                "Rig-Floor Rule: Whenever pulling above 80% tensile yield, release rotary torque first to preserve full axial strength."
            )
        )
    )

    val workedExamples: List<WorkedExample> = listOf(
        WorkedExample(
            id = "ex_freepoint",
            title = BiText("مثال محلول 1: حساب نقطة التحرر (Free Point) بالاستطالة متعددة النقاط", "Worked Example 1: Multi-Point Stretch Free Point"),
            category = BiText("نقطة التحرر Free Point", "Free Point"),
            scenario = BiText(
                "عمود حفر 5\" 19.5 ppf S-135 (Premium A = 4.30 in²، New A = 5.275 in²) علق عند عمق 12,000 ft. أجرى الحفار اختبار شد: عند 200 klb كانت علامة الاستطالة 0 in، وعند 280 klb ارتفع الأنبوب بمقدار 65.0 in. أوجد عمق نقطة التحرر.",
                "A 5\" 19.5 ppf S-135 drill string (Premium A = 4.30 in², New A = 5.275 in²) stuck at 12,000 ft. Stretch test: at 200 klb mark = 0 in; at 280 klb pipe stretched 65.0 in. Find Free Point depth."
            ),
            givenData = listOf(
                BiText("ΔF = 280 − 200 = 80 klb = 80,000 lbs", "ΔF = 280 − 200 = 80 klb = 80,000 lbs"),
                BiText("ΔL = 65.0 in", "ΔL = 65.0 in"),
                BiText("E = 30 × 10⁶ psi  |  A_prem = 4.30 in²  |  A_new = 5.275 in²", "E = 30 × 10⁶ psi  |  A_prem = 4.30 in²  |  A_new = 5.275 in²")
            ),
            steps = listOf(
                FormulaStep(
                    stepTitle = BiText("الخطوة 1: حساب نقطة التحرر لمساحة البريميوم (80% جدار)", "Step 1: Free Point for Premium 80% Wall Area"),
                    symbolicFormula = "L_prem = (E × A_prem × ΔL) / (12 × ΔF_lbs)",
                    liveSubstitution = "L_prem = (30,000,000 × 4.30 × 65.0) / (12 × 80,000)",
                    intermediateCalculation = "= 8,385,000,000 / 960,000 = 8,734 ft",
                    unitCancellation = "[psi × in² × in] ÷ [in/ft × lbs] = [ft]",
                    resultLine = "L_prem = 8,734 ft",
                    variables = listOf(
                        VariableChip("ΔF", BiText("فرق الشد", "Overpull"), "80,000", "lbs", VarColorTag.AMBER),
                        VariableChip("ΔL", BiText("الاستطالة", "Stretch"), "65.0", "in", VarColorTag.BLUE),
                        VariableChip("A_prem", BiText("مساحة بريميوم", "Premium Area"), "4.30", "in²", VarColorTag.TEAL)
                    )
                ),
                FormulaStep(
                    stepTitle = BiText("الخطوة 2: حساب النطاق (Sensitivity Band) للأنبوب الجديد 100%", "Step 2: Sensitivity Band for New 100% Wall Area"),
                    symbolicFormula = "L_new = (E × A_new × ΔL) / (12 × ΔF_lbs)",
                    liveSubstitution = "L_new = (30,000,000 × 5.275 × 65.0) / (12 × 80,000)",
                    intermediateCalculation = "= 10,286,250,000 / 960,000 = 10,715 ft",
                    unitCancellation = "[ft]",
                    resultLine = "Sensitivity Band: 8,734 ft (Premium 80%) — 9,725 ft (Avg 90%) — 10,715 ft (New 100%)",
                    variables = listOf(
                        VariableChip("A_new", BiText("مساحة جديد", "New Area"), "5.275", "in²", VarColorTag.PURPLE)
                    )
                )
            ),
            fieldShortcut = FieldShortcut(
                title = BiText("التحقق السريع بالاختصار الحقلي", "Quick Verification with Field Shortcut"),
                shortcutFormula = "L ≈ (735,294 × 19.5 × 65.0) / 80,000",
                liveShortcutSubstitution = "= 931,985,145 / 80,000 = 11,650 ft (Nominal) × 0.80–0.90 wear ≈ 9,320–10,485 ft",
                shortcutResult = "Matches the exact Hooke's Law Sensitivity Band immediately!",
                constantExplanation = BiText(
                    "لماذا أعطى الاختصار 11,650 ft بدلاً من 10,715 ft؟ لأن الوزن الاسمي 19.5 ppf يشمل وزن الـ Tool Joints السميكة، بينما مساحة جسم الأنبوب الفعلي A_new = 5.275 in² تعادل وزن أنبوب عارٍ 17.93 ppf.",
                    "Why did the nominal shortcut give 11,650 ft vs 10,715 ft? Because nominal 19.5 ppf includes thick tool joints, whereas plain-end tube area 5.275 in² corresponds to 17.93 ppf."
                )
            ),
            keyTakeaway = BiText(
                "القاعدة الذهبية: لا تعتمد أبداً على رقم واحد فقط لـ Free Point — بل انظر للنطاق بين Premium 80% و New 100% وأكّد العمق الدقيق بـ Wireline FPIT قبل الـ Back-Off.",
                "Golden Rule: Never rely on a single Free Point number — always evaluate the Premium-to-New sensitivity band and confirm exact depth with Wireline FPIT before Back-Off."
            )
        ),
        WorkedExample(
            id = "ex_pill",
            title = BiText("مثال محلول 2: حجم سائل التحرير وفحص التحكم في البئر (Well Control)", "Worked Example 2: Spotting Pill & Well Control Hydrostatic Check"),
            category = BiText("السائل المحرر Pill", "Spotting Pill"),
            scenario = BiText(
                "بئر بعمق 10,000 ft TVD، حفرة مفتوحة 8.5\"، طين OBM بكثافة 12.0 ppg، وضغط مسام 10.8 ppg. نريد تغطية 1,000 ft من أنابيب 5\" OD (ID=4.276\") بـ Pill خفيف كثافته 9.0 ppg مع Washout 20% واحتياطي 10 bbl داخل الأنبوب. هل البئر آمن؟",
                "Well at 10,000 ft TVD, 8.5\" OH, 12.0 ppg OBM, 10.8 ppg pore pressure. Cover 1,000 ft of 5\" OD (ID 4.276\") pipe with 9.0 ppg pill, 20% washout, 10 bbl pipe reserve. Is Well Control safe?"
            ),
            givenData = listOf(
                BiText("D_h = 8.5 in  |  D_p = 5.0 in  |  L_pill = 1,000 ft TVD", "D_h = 8.5 in  |  D_p = 5.0 in  |  L_pill = 1,000 ft TVD"),
                BiText("MW_mud = 12.0 ppg  |  MW_pill = 9.0 ppg  |  PP = 10.8 ppg", "MW_mud = 12.0 ppg  |  MW_pill = 9.0 ppg  |  PP = 10.8 ppg")
            ),
            steps = listOf(
                FormulaStep(
                    stepTitle = BiText("الخطوة 1: السعة الحلقية وحجم الـ Pill الكلي", "Step 1: Annular Capacity & Total Pill Volume"),
                    symbolicFormula = "C_ann = (D_h² − D_p²) / 1029.4   |   V_pill = C_ann × L × (1 + WO%) + V_res",
                    liveSubstitution = "C_ann = (8.5² − 5.0²) / 1029.4 = (72.25 − 25.0) / 1029.4 = 0.04590 bbl/ft",
                    intermediateCalculation = "V_ann = 0.04590 × 1,000 × 1.20 = 55.1 bbl  →  V_pill = 55.1 + 10 = 65.1 bbl",
                    unitCancellation = "[in² ÷ (in²·ft/bbl)] × [ft] = [bbl]",
                    resultLine = "Total Pill Volume = 65.1 bbl",
                    variables = listOf(
                        VariableChip("C_ann", BiText("السعة الحلقية", "Annular Cap"), "0.04590", "bbl/ft", VarColorTag.BLUE),
                        VariableChip("V_pill", BiText("حجم السائل", "Pill Vol"), "65.1", "bbl", VarColorTag.TEAL)
                    )
                ),
                FormulaStep(
                    stepTitle = BiText("الخطوة 2: انخفاض الضغط الهيدروستاتيكي (Well Control)", "Step 2: Hydrostatic Pressure Drop Check"),
                    symbolicFormula = "ΔP_h = 0.052 × (MW_mud − MW_pill) × ΔTVD",
                    liveSubstitution = "ΔP_h = 0.052 × (12.0 − 9.0) × 1,000 = 156 psi",
                    intermediateCalculation = "Original BHP = 0.052 × 12.0 × 10,000 = 6,240 psi  |  Pore P = 0.052 × 10.8 × 10,000 = 5,616 psi  |  BHP after pill = 6,240 − 156 = 6,084 psi",
                    unitCancellation = "[psi/(ppg·ft)] × [ppg] × [ft] = [psi]",
                    resultLine = "Overbalance after Pill = 6,084 − 5,616 = +468 psi (SAFE > 150 psi)",
                    variables = listOf(
                        VariableChip("ΔP_h", BiText("نقص الضغط", "Pressure Drop"), "156", "psi", VarColorTag.CRIMSON),
                        VariableChip("OB", BiText("هامش الأمان", "Overbalance"), "+468", "psi", VarColorTag.GREEN)
                    )
                )
            ),
            fieldShortcut = FieldShortcut(
                title = BiText("فحص سريع ذهنياً على الحفارة", "Mental Check on the Rig Floor"),
                shortcutFormula = "ΔP_h = 52 × ΔMW × (ΔTVD / 1,000)",
                liveShortcutSubstitution = "ΔP_h = 52 × (12 − 9) × 1 = 52 × 3 = 156 psi",
                shortcutResult = "156 psi drop vs 624 psi original overbalance → 468 psi safety margin remains!",
                constantExplanation = BiText(
                    "بما أن هامش الأمان فوق ضغط المسام يظل +468 psi، فإن ضخ الـ Pill آمن من ناحية التحكم في البئر.",
                    "Because +468 psi positive overbalance remains above pore pressure, spotting this pill is well-control safe."
                )
            ),
            keyTakeaway = BiText(
                "احسب دائماً ΔP_h قبل خلط أي Pill خفيف — إذا انخفض Overbalance دون 150 psi يجب تثقيل الـ Pill بالباريت فوراً!",
                "Always check ΔP_h before mixing an unweighted pill — if overbalance drops below 150 psi, weight up the pill with barite!"
            )
        ),
        WorkedExample(
            id = "ex_backoff",
            title = BiText("مثال محلول 3: نقطة التعادل ولفات العزم اليساري للـ Back-Off", "Worked Example 3: Back-Off Neutral Point & Left-Hand Turns"),
            category = BiText("الفك العكسي Back-Off", "Back-Off"),
            scenario = BiText(
                "نرغب في إجراء Back-Off لوصلة عند عمق 8,000 ft (بئر رأسي)، أنبوب 5\" 19.5 ppf (J = 22.8 in⁴)، كثافة الطين 13.1 ppg، وزن الكتلة المتحركة 40 klb، العزم اليساري المطلوب T = 12,000 ft-lbs.",
                "Target Back-Off joint at 8,000 ft (vertical), 5\" 19.5 ppf DP (J = 22.8 in⁴), mud weight 13.1 ppg, block weight 40 klb, applied LHT = 12,000 ft-lbs."
            ),
            givenData = listOf(
                BiText("L = 8,000 ft  |  W_dp = 19.5 ppf  |  MW = 13.1 ppg  |  W_block = 40 klb", "L = 8,000 ft  |  W_dp = 19.5 ppf  |  MW = 13.1 ppg  |  W_block = 40 klb"),
                BiText("T = 12,000 ft-lbs  |  J = 22.8 in⁴  |  G = 11.5 × 10⁶ psi", "T = 12,000 ft-lbs  |  J = 22.8 in⁴  |  G = 11.5 × 10⁶ psi")
            ),
            steps = listOf(
                FormulaStep(
                    stepTitle = BiText("الخطوة 1: معامل الطفو وحمل الخطاف عند نقطة التعادل", "Step 1: Buoyancy Factor & Neutral Point Hookload"),
                    symbolicFormula = "BF = 1 − MW/65.5   |   HL_neutral = W_block + (L × W_dp × BF) / 1000",
                    liveSubstitution = "BF = 1 − 13.1/65.5 = 0.800  |  HL_neutral = 40 + (8,000 × 19.5 × 0.800) / 1000",
                    intermediateCalculation = "W_buoy = 124,800 lbs = 124.8 klb  →  HL_neutral = 40 + 124.8",
                    unitCancellation = "[klb] + [ft × lb/ft ÷ 1000] = [klb]",
                    resultLine = "Surface Neutral Hookload = 164.8 klb",
                    variables = listOf(
                        VariableChip("BF", BiText("معامل الطفو", "Buoyancy"), "0.800", "", VarColorTag.TEAL),
                        VariableChip("HL", BiText("حمل التعادل", "Neutral HL"), "164.8", "klb", VarColorTag.BLUE)
                    )
                ),
                FormulaStep(
                    stepTitle = BiText("الخطوة 2: حساب عدد لفات الالتواء اليساري (LHT Turns)", "Step 2: Left-Hand Torsional Twist Turns"),
                    symbolicFormula = "θ = (144 × T × L) / (J × G)   |   Turns = θ / (2π)",
                    liveSubstitution = "θ = (144 × 12,000 × 8,000) / (22.8 × 11,500,000)",
                    intermediateCalculation = "= 13,824,000,000 / 262,200,000 = 52.72 rad  →  Turns = 52.72 / 6.2832",
                    unitCancellation = "[rad] ÷ [rad/turn] = [turns]",
                    resultLine = "Theoretical Left-Hand Twist = 8.39 turns (≈ 8.4 turns at surface)",
                    variables = listOf(
                        VariableChip("θ", BiText("زاوية الالتواء", "Twist Angle"), "52.72", "rad", VarColorTag.PURPLE),
                        VariableChip("Turns", BiText("عدد اللفات", "Turns"), "8.39", "rev", VarColorTag.CRIMSON)
                    )
                )
            ),
            fieldShortcut = FieldShortcut(
                title = BiText("قاعدة الحقل السريعة للالتواء", "Quick Field Turn Formula"),
                shortcutFormula = "Turns = (T × L) / (501,700 × J)",
                liveShortcutSubstitution = "= (12,000 × 8,000) / (501,700 × 22.8) = 96,000,000 / 11,438,760 = 8.39 turns",
                shortcutResult = "Exact match: 8.39 left-hand turns!",
                constantExplanation = BiText(
                    "تذكر أن الاحتكاك في الآبار المائلة يستهلك جزءاً من اللفات؛ لذا اعمل اللفات تدريجياً مع هز العمود (Working the Torque) لنقل العزم إلى الوصلة المستهدفة.",
                    "In deviated wells, friction absorbs turns — always work the pipe up and down slightly while holding LHT to transmit torque down to the target joint."
                )
            ),
            keyTakeaway = BiText(
                "نجاح الـ Back-Off يعتمد على ثلاثة شروط مجتمعة: صفر شد (Neutral) عند الوصلة المستهدفة + عزم يساري آمن ≤80% MUT + تطابق عمق CCL.",
                "Back-Off success requires all three: exact Zero Tension at the target joint + safe LHT (≤80% MUT) + verified CCL collar depth."
            )
        )
    )

    val practiceProblems: List<ManualPracticeProblem> = listOf(
        ManualPracticeProblem(
            id = "prac_1",
            title = BiText("تمرين 1: حساب نقطة التحرر وأقصى سحب آمن (MOP)", "Practice 1: Free Point & Safe MOP Calculation"),
            difficulty = BiText("أساسي — Fundamental", "Fundamental"),
            scenario = BiText(
                "علق أنبوب 5\" 19.5 ppf G-105 (مساحة Premium A = 4.30 in²، خضوع شد Premium = 451.5 klb، وزن الكتلة المتحركة = 35 klb). عند زيادة السحب بمقدار ΔF = 80 klb زادت الاستطالة بمقدار ΔL = 42.0 in. احسب بيدك خطوة بخطوة:",
                "5\" 19.5 ppf G-105 pipe stuck (Premium A = 4.30 in², Premium Tensile Yield = 451.5 klb, Block Weight = 35 klb). Overpull ΔF = 80 klb produces stretch ΔL = 42.0 in. Solve manually step-by-step:"
            ),
            givenData = listOf(
                BiText("E = 30,000,000 psi | A_prem = 4.30 in²", "E = 30,000,000 psi | A_prem = 4.30 in²"),
                BiText("ΔF = 80 klb (80,000 lbs) | ΔL = 42.0 in", "ΔF = 80 klb (80,000 lbs) | ΔL = 42.0 in"),
                BiText("P_t,prem = 451.5 klb | W_block = 35 klb", "P_t,prem = 451.5 klb | W_block = 35 klb")
            ),
            subSteps = listOf(
                PracticeSubStep(
                    id = "p1_s1",
                    prompt = BiText("أ) احسب ميل الاستطالة (ΔL / ΔF) بوحدة in/klb:", "a) Calculate Stretch Slope (ΔL / ΔF) in in/klb:"),
                    hintFormula = "Slope = ΔL / ΔF = 42.0 / 80",
                    expectedValue = 0.525,
                    unit = "in/klb",
                    tolerancePercent = 2.0,
                    solutionExplanation = BiText("42.0 ÷ 80 = 0.525 in/klb", "42.0 ÷ 80 = 0.525 in/klb")
                ),
                PracticeSubStep(
                    id = "p1_s2",
                    prompt = BiText("ب) احسب عمق نقطة التحرر (Free Point) باستخدام قانون هوك (بريميوم) بوحدة ft:", "b) Calculate Free Point depth via Hooke's Law (Premium) in ft:"),
                    hintFormula = "L = (30,000,000 × 4.30 × 42.0) / (12 × 80,000)",
                    expectedValue = 5643.75,
                    unit = "ft",
                    tolerancePercent = 2.5,
                    solutionExplanation = BiText("(30×10⁶ × 4.30 × 42) / 960,000 = 5,643.75 ft", "(30×10⁶ × 4.30 × 42) / 960,000 = 5,643.75 ft")
                ),
                PracticeSubStep(
                    id = "p1_s3",
                    prompt = BiText("ج) احسب أقصى وزن خطاف آمن عند 85% من خضوع البريميوم (شاملاً وزن الكتلة المتحركة) بوحدة klb:", "c) Calculate Max Safe Hookload at 85% Premium Yield (including block weight) in klb:"),
                    hintFormula = "HL_85% = (0.85 × 451.5) + 35",
                    expectedValue = 418.775,
                    unit = "klb",
                    tolerancePercent = 2.0,
                    solutionExplanation = BiText("0.85 × 451.5 = 383.775 klb + 35 klb block = 418.8 klb", "0.85 × 451.5 = 383.775 klb + 35 klb block = 418.8 klb")
                )
            )
        ),
        ManualPracticeProblem(
            id = "prac_2",
            title = BiText("تمرين 2: سائل التحرير وفحص التحكم في البئر", "Practice 2: Spotting Pill & Well Control"),
            difficulty = BiText("متوسط — Intermediate", "Intermediate"),
            scenario = BiText(
                "حفرة مفتوحة 8.5\" وأنبوب 5\" OD على طول 800 ft (عمق رأسي ΔTVD = 800 ft). كثافة الطين 12.5 ppg وكثافة السائل المحرر 9.5 ppg. بدون Washout وبدون احتياطي أنبوب:",
                "8.5\" Open Hole with 5.0\" OD pipe over 800 ft vertical interval (ΔTVD = 800 ft). Mud = 12.5 ppg, Pill = 9.5 ppg. Ignore washout & reserve:"
            ),
            givenData = listOf(
                BiText("D_h = 8.5 in | D_p = 5.0 in | L = 800 ft", "D_h = 8.5 in | D_p = 5.0 in | L = 800 ft"),
                BiText("MW_mud = 12.5 ppg | MW_pill = 9.5 ppg", "MW_mud = 12.5 ppg | MW_pill = 9.5 ppg")
            ),
            subSteps = listOf(
                PracticeSubStep(
                    id = "p2_s1",
                    prompt = BiText("أ) احسب السعة الحلقية C_ann بوحدة bbl/ft (لأربع خانات عشرية):", "a) Calculate Annular Capacity C_ann in bbl/ft:"),
                    hintFormula = "C_ann = (8.5² − 5.0²) / 1029.4",
                    expectedValue = 0.0459,
                    unit = "bbl/ft",
                    tolerancePercent = 2.5,
                    solutionExplanation = BiText("(72.25 − 25) / 1029.4 = 47.25 / 1029.4 = 0.0459 bbl/ft", "(72.25 − 25) / 1029.4 = 47.25 / 1029.4 = 0.0459 bbl/ft")
                ),
                PracticeSubStep(
                    id = "p2_s2",
                    prompt = BiText("ب) احسب حجم السائل المحرر اللازم لتغطية 800 ft بوحدة bbl:", "b) Calculate Pill Volume for 800 ft in bbl:"),
                    hintFormula = "V = C_ann × 800",
                    expectedValue = 36.72,
                    unit = "bbl",
                    tolerancePercent = 2.5,
                    solutionExplanation = BiText("0.0459 × 800 = 36.72 bbl", "0.0459 × 800 = 36.72 bbl")
                ),
                PracticeSubStep(
                    id = "p2_s3",
                    prompt = BiText("ج) احسب انخفاض الضغط الهيدروستاتيكي ΔP_h بوحدة psi:", "c) Calculate Hydrostatic Pressure Drop ΔP_h in psi:"),
                    hintFormula = "ΔP_h = 0.052 × (12.5 − 9.5) × 800",
                    expectedValue = 124.8,
                    unit = "psi",
                    tolerancePercent = 2.0,
                    solutionExplanation = BiText("0.052 × 3.0 × 800 = 124.8 psi", "0.052 × 3.0 × 800 = 124.8 psi")
                )
            )
        ),
        ManualPracticeProblem(
            id = "prac_3",
            title = BiText("تمرين 3: حمل نقطة التعادل للـ Back-Off والطفو", "Practice 3: Back-Off Neutral Point & Buoyancy"),
            difficulty = BiText("متقدم — Rig Engineer", "Rig Engineer"),
            scenario = BiText(
                "بئر رأسي بطين 13.1 ppg، عمق وصلة الـ Back-Off المستهدفة 9,000 ft من أنبوب 5\" 19.5 ppf، ووزن الكتلة المتحركة 45 klb:",
                "Vertical well with 13.1 ppg mud, target Back-Off joint at 9,000 ft of 5\" 19.5 ppf DP, traveling block weight = 45 klb:"
            ),
            givenData = listOf(
                BiText("MW = 13.1 ppg | L = 9,000 ft | W_dp = 19.5 ppf | W_block = 45 klb", "MW = 13.1 ppg | L = 9,000 ft | W_dp = 19.5 ppf | W_block = 45 klb")
            ),
            subSteps = listOf(
                PracticeSubStep(
                    id = "p3_s1",
                    prompt = BiText("أ) احسب معامل الطفو BF:", "a) Calculate Buoyancy Factor BF:"),
                    hintFormula = "BF = 1 − (13.1 / 65.5)",
                    expectedValue = 0.80,
                    unit = "",
                    tolerancePercent = 1.5,
                    solutionExplanation = BiText("1 − 0.20 = 0.800", "1 − 0.20 = 0.800")
                ),
                PracticeSubStep(
                    id = "p3_s2",
                    prompt = BiText("ب) احسب حمل الخطاف السطحي لنقطة التعادل (Neutral Point Hookload) بوحدة klb:", "b) Calculate Neutral Point Surface Hookload in klb:"),
                    hintFormula = "HL = 45 + (9,000 × 19.5 × 0.80) / 1000",
                    expectedValue = 185.4,
                    unit = "klb",
                    tolerancePercent = 2.0,
                    solutionExplanation = BiText("W_buoy = 140.4 klb + 45 klb block = 185.4 klb", "W_buoy = 140.4 klb + 45 klb block = 185.4 klb")
                )
            )
        )
    )

    data class VerificationResult(
        val isCorrect: Boolean,
        val percentError: Double,
        val feedback: BiText
    )

    fun verifyUserAnswer(step: PracticeSubStep, userValue: Double): VerificationResult {
        val denom = abs(step.expectedValue).coerceAtLeast(1e-6)
        val errPct = (abs(userValue - step.expectedValue) / denom) * 100.0
        val ok = errPct <= step.tolerancePercent
        val fb = if (ok) {
            BiText(
                "إجابة ممتازة وصحيحة! نسبة الفرق ${"%.2f".format(errPct)}% فقط. (${step.solutionExplanation.ar})",
                "Correct! Error is only ${"%.2f".format(errPct)}%. (${step.solutionExplanation.en})"
            )
        } else {
            BiText(
                "قريبة ولكن تحتاج مراجعة (الخطأ ${"%.1f".format(errPct)}%). استخدم القانون: ${step.hintFormula}",
                "Not quite yet (${"%.1f".format(errPct)}% off). Check formula: ${step.hintFormula}"
            )
        }
        return VerificationResult(ok, errPct, fb)
    }
}
