# S1 SPRINT REPORT — سبرنت التحول التقني الأول (M0/S1 — المخطط §17)

بتاريخ 2026-12-16 — التزام المرجع: `b9e37f0` (وثيقة المخطط) — تقرير بأرقام حية لا أوصاف (قانون no-pretending).

## 1. ما نُفّذ وقياس حي

| اليوم (المخطط) | العمل | الدليل الحي |
|---|---|---|
| 6–8 | تحويل 10 ملفات Java→Kotlin وحذفها فعلاً | `find src -name '*.java'` = 79 (كانت 89 — موثق −10)؛ 11 ملف `.kt` (العشرة + ImeEngineState) |
| 3 | الذهب من الكود القديم | `tests/golden/K1.json` — 3,049 حالة عبر 10 أصناف، حتمي بايتياً (تشغيلان متطابقان) |
| 4 | بوابة المكافئة + الإثبات السلبي | `EQUIVALENCE_OK cases=3049 classes=10` + الإثبات `pass=4 fail=0` في `ci/equivalence-negative-proof.log` |
| 2 | KOTLINGATE + قياس dex | `KOTLINGATE_OK jvmTarget=21 mixed_dex=3217708 java_only_dex=892012 kotlin_cost=2325696` (D8 خام) |
| 5 | القياس الحاكم + الرافعة | R8 مختلط **607,424** مقابل Java-only **602,320** = **+5,104** تحت سقف 610,000 (هامش 2,576) → لا رافعة مطلوبة لK1؛ `CAPACITYGATE_OK checks=14 dex=607424/610000 margin=2576` |
| 1 | Gradle KTS + Catalog | `BUILD SUCCESSFUL in 8m 45s` (assembleDebug، AGP 9.5.1 + Kotlin مدمج، APK debug بهوية vc=3/vn=0.3.0) — بلا KGP (AGP 9 يرفضه فعلاً) |
| 9 | آلة الحالة | `ImeEngineState.kt` (JVM نقي) + بطارية 21 فحصاً أخضر داخل العدّاء |
| 10 | التوثيق | هذا التقرير + NOTES.md + CI.md (مرحلتا equivalence/kotlingate) + docs/R8.md |

## 2. البطارية

- قبل السبرنت (بازلين): **2,229/0** (36 ثانية).
- بعد السبرنت: **2,255/0** — الزيادة = بطارية آلة الحالة الجديدة؛ كل اختبارات المحوّلات العشرة تمر على Kotlin (EngineHarness/NumSmartTest/SmartSwitchTest/ClipRepoTest/CoreTests/ArabicFixes/Exceptions/DialectCorrGate…).
- مجموع الخط الكامل (قبل السبرنت، 41 مرحلة): 2,477/0 — REBUILDGATE_OK pins=7/7 stages=41/41 dex=602,320/610,000.

## 3. الأرقام البايتية (قانون 5 — بنفس الكوميت)

| القياس | Java-only | مختلط K1 | الثمن |
|---|---|---|---|
| D8 خام (بلا تقليم، أرضية S0 بوصفة kotlingate نفسها) | 892,012 | 3,217,708 | +2,325,696 |
| R8 Full Mode (المشحون فعلاً) | 602,320 | **607,424** | **+5,104** |

قرار اليوم 5 بالقياس: رافعة 900KB **غير مطلوبة للموجة K1** — القياس الحي تحت السقف؛ الطلب يبقى موثقاً كطوارئ K2/K3 (`ci/capacity_ledger.tsv` سطرا kotlin.s1.*) بنفس وصفة القياس.

## 4. اكتشافات مثبتة حياً (غيّرت الخطة المكتوبة — الموثق يتقدم على التقدير)

1. **AGP 9 يدمج Kotlin مبنياً** — إضافة `org.jetbrains.kotlin.android` على AGP 9.5.1 تُرفض فعلياً («no longer required for Kotlin support since AGP 9.0») → الـScaffold بلا KGP، و`kotlin.srcDirs` يجب أن يُصرَّح (بلا منه `compileDebugKotlin NO-SOURCE` — مثبت).
2. **D8 9.5.33 يقبل بايت-كود v65 (jvmTarget 21)** مع `--min-api 21` — مثبت بالتجربة.
3. **الشجرة أصبحت مختلطة بنيوياً**: كود Java المتبقي يستدعي أصناف Kotlin — لا «بناء Java-only» ممكن؛ المسار اليدوي يجمع Kotlin بلا شرط، والثمن المشحون مقاس وموثق بنفس الكوميت.
4. Kotlin 2.5 يجعل تقادم `toLowerCase/toUpperCase` **خطأ** (`DEPRECATION_ERROR`) — حُفظت دلالة Java الحرفية بـ`@Suppress` حيث اللغة الافتراضية، والبديل المطابق `lowercase(Locale.ROOT)` حيث مرّرت ROOT صراحة.
5. عامل `+` في بداية سطر متابعة يُفسَّر في Kotlin كـunaryPlus (اختلاف عن Java) — صُحّح في مواضع concatenate التواريخ.

## 5. حوكمة الحفر (لا بوابة قديمة معطلة)

- دبابيس الأدوات نمت **7→9**: `kotlin-compiler-2.5.0.zip` (sha256 eed3e0c9…) + `kotlin-stdlib.jar` المستخرجة من الحزمة نفسها (sha256 6163cdd7…) — فحص العدّ في `rebuild_gate.sh` و`RebuildGate.java` حُدّث (nine) والزواد يفكّ الـzip في النسخة النظيفة ويضع kotlinc على مسارها.
- ci.yml: خطوة تثبيت kotlinc في job gates (البطاريات تحتاجها بعد التحويل).
- الاختبار الطازج: `ci/rebuild_gate.sh` standalone أخضر على الشجرة قبل السبرنت (checks=24 negatives=12/12 pins=7/7 stages=41/41) — إعادة الجري على الشجرة الجديدة تتم بعد هذا الكوميت (النسخة = HEAD شرط الحفرية).

## 6. ما لم يُنفّذ بعد (بصدق)

- **الخط الكامل 43 مرحلة + الحفرية الداخلية على HEAD الجديد**: لم تجري بعد على كوميت S1 (وقت الجلسة انتهى قبلها؛ تشغيلها يأخذ ~20–40 دقيقة). الأمر: `JAVA_HOME=<jdk21> PATH=<jdk>/bin:<kotlinc>/bin:$PATH ANDROID_SDK=<sdk> ci/pipeline.sh` ثم فحص `PIPELINE_OK` وسطر الحفرية.
- فحص محتوى dex الـdebug من Gradle بفحص نصي لم يكن قاطعاً (الأداة المستخدمة لا تقرأ جدول strings في D8-APG بالمطلوب) — المهم المثبت: `compileDebugKotlin` جري أخضر، والسلسلة اليدوية/القياسات كلها خضراء.

## 7. الأدوات البيئية المستخدمة (كلها مطابقة دبابيس المستودع أو موثقة المصدر)

JDK 21 temurin (javac 21.0.13.1) — kotlinc 2.5.0 — kotlin-stdlib/annotations من حزمة المترجم — r8 9.5.33 — android.jar platform-36_r02 — apksig 9.5.1 — sqlite-jdbc 3.54.1.0 — slf4j-api 2.0.20 — ecj 3.46.100 — build-tools 36.0.0 (محلياً للتحقق فقط).
