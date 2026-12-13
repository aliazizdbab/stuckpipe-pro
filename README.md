# StuckPipe Pro — Drilling Stuck Pipe, Free Point & Back-Off Suite

Production-grade, **100% offline-first native Android application** (Kotlin + Jetpack Compose + Material 3 + Hilt + Room) built for drillers, toolpushers, company men, and drilling engineers — with an integrated **Live Equation Substitution & Manual Calculation Academy** so engineers master rig-floor math with or without the app.

## Key Engineering Modules
1. **Wellbore Profile & Composite Drill String Builder**: Unlimited Bit→Surface sections, Minimum Curvature directional surveys (`MD / Inc / Azm → TVD / DLS`), Buoyancy Factor, and Soft-String friction factor ($\mu$) drag modeling.
2. **Free Point Calculator & API RP 7G Safety Guardrails**: Multi-point stretch OLS linear regression (`Slope`, `$R^2$`, drag-offset detection), Composite Hooke's Law solver with Sensitivity Band (`New 100% / Avg 90% / Premium 80%`), MOP `85%/90%`, and exact API RP 7G Combined Tension–Torque envelope.
3. **Stuck Pipe Diagnostics, Spotting Pill & Drilling Jar Advisor**: Ranked Differential / Mechanical-Keyseat / Pack-Off diagnosis, annular/internal capacities, washout & pump strokes, Well Control hydrostatic drop ($\Delta P_h$), mud compatibility alerts, and Jar UP/DOWN firing & cocking hookloads.
4. **Back-Off & Severing Calculator**: Zero-Tension Neutral Point hookload, Left-Hand Torque cap (`≤80%` weakest MUT), composite torsional twist turns ($\theta = T L / J G$), and String Shot checklist.
5. **Educational System & Manual Calculation Academy**: Color-coded live variable-to-value substitution inside every calculator, unit cancellation trace, oilfield constant derivations (`0.052`, `1029.4`, `65.5`, `735,294`, `0.096167`), full worked examples, and interactive **"Test Yourself"** manual practice mode.
6. **300 DPI Reports & Offline Backup**: Native RTL/LTR/Bilingual **PDF** (`PdfDocument`) and pure-Kotlin **Microsoft Word (`.docx`)** export with 300 DPI diagrams + JSON Backup/Restore.
7. **GitHub Releases In-App Auto-Updater**: Checks `https://api.github.com/repos/aliazizdbab/stuckpipe-pro/releases/latest` when online, displays release notes, downloads the latest `.apk`, and launches Android's PackageInstaller.

---

## طريقة إصدار تحديث جديد ليستقبله التطبيق تلقائياً (Publishing Updates)
عند إجراء أي تحسين أو تعديل جديد على التطبيق:
1. ارفع رقم الإصدار في `app/build.gradle.kts` (`versionCode` و `versionName`، مثلاً إلى `"1.0.1"`).
2. ارفع التعديلات وأنشئ Tag جديد بالإصدار:
   ```bash
   git add .
   git commit -m "Release v1.0.1"
   git tag v1.0.1
   git push origin main --tags
   ```
3. سيقوم **GitHub Actions** تلقائياً ببناء ملف `StuckPipePro-v1.0.1.apk` ونشره في **GitHub Releases** — وفور فتح التطبيق (أو الضغط على **التحقق من التحديثات**) سيظهر للمستخدم إشعار بالتحديث الجديد مع زر **تحميل وتثبيت APK** مباشرة!
