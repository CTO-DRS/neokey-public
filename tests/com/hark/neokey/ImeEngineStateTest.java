package com.hark.neokey;

/**
 * بطارية S1 اليوم 9 — ImeEngineStateTest: آلة حالة خدمة IME المغلقة كنموذج
 * JVM نقي (المخطط §3.3) — كل انتقال حدث واحد قابل للاختبار، والانتقال خارج
 * الترتيب رفضٌ يُعدّ لا استثناء (fail-closed: الحالة تُعلن نفسها واللوحة تكمل).
 * نقي JVM — يجري داخل tests/run.sh (لا ربط بالخدمة بعد — هدف غير-S1 §17.2).
 */
public class ImeEngineStateTest {
    static int pass, fail;

    static void check(String name, boolean ok) {
        if (ok) pass++;
        else fail++;
        System.out.println((ok ? "PASS " : "FAIL ") + name);
    }

    public static void main(String[] args) {
        run();
        System.out.println("RESULT " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    public static void run() {
        // ---- البذرة المغلقة
        ImeEngineState.State s0 = ImeEngineState.INITIAL;
        check("initial: UNINITIALIZED بلا محركات ولا رفض",
                s0.phase == ImeEngineState.Phase.UNINITIALIZED && s0.engines == 0 && s0.refused == 0);
        check("initial: اللوحة غير صالحة قبل أي حمل", !ImeEngineState.keyboardUsable(s0));
        check("initial: البذرة غير مكتملة", !ImeEngineState.ready(s0));

        // ---- المسار المغلق السعيد: قواميس ← محركات ← NN (الترتيب الموثق للتحميل)
        ImeEngineState.State s1 = ImeEngineState.coreLoaded(s0);
        check("coreLoaded: UNINITIALIZED → CORE_READY",
                s1.phase == ImeEngineState.Phase.CORE_READY && s1.refused == 0);
        check("coreLoaded: اللوحة صالحة للحمل جزئي (لا يمنع أول ضغطة)",
                ImeEngineState.keyboardUsable(s1) && s1.refused == 0);
        ImeEngineState.State s2 = ImeEngineState.enginesRegistered(s1, 4);
        check("enginesRegistered: CORE_READY → ENGINES_READY مع العدد",
                s2.phase == ImeEngineState.Phase.ENGINES_READY && s2.engines == 4 && s2.refused == 0);
        ImeEngineState.State s3 = ImeEngineState.nnetReady(s2);
        check("nnetReady: ENGINES_READY → NNET_READY (الاختياري الأخير)",
                s3.phase == ImeEngineState.Phase.NNET_READY && s3.refused == 0);
        check("المسار الكامل: ready صادق بصفر رفض", ImeEngineState.ready(s3));

        // ---- NN اختياري: اللوحة كاملة من ENGINES_READY بلا نموذج (fail-open بالحمل كما اليوم)
        check("NN اختياري: ENGINES_READY كافٍ للحالة الكاملة",
                ImeEngineState.ready(ImeEngineState.enginesRegistered(s1, 1)));

        // ---- الرفض المعدود: كل انتقال خارج الترتيب يزيد refused ولا يغيّر الطور
        ImeEngineState.State r1 = ImeEngineState.enginesRegistered(s0, 2);
        check("رفض: محركات قبل القواميس يُعدّ ولا يغيّر الطور",
                r1.phase == ImeEngineState.Phase.UNINITIALIZED && r1.refused == 1);
        ImeEngineState.State r2 = ImeEngineState.nnetReady(s0);
        check("رفض: NN قبل كل شيء يُعدّ", r2.phase == ImeEngineState.Phase.UNINITIALIZED && r2.refused == 1);
        ImeEngineState.State r3 = ImeEngineState.coreLoaded(s1);
        check("رفض: تكرار coreLoaded يُعدّ", r3.phase == ImeEngineState.Phase.CORE_READY && r3.refused == 1);
        ImeEngineState.State r4 = ImeEngineState.nnetReady(s1);
        check("رفض: NN قبل المحركات يُعدّ والطور ثابت",
                r4.phase == ImeEngineState.Phase.CORE_READY && r4.refused == 1);
        ImeEngineState.State r5 = ImeEngineState.nnetReady(ImeEngineState.nnetReady(s2));
        check("رفض: NN مرة واحدة — التكرار يُعدّ",
                r5.phase == ImeEngineState.Phase.NNET_READY && r5.refused == 1);
        ImeEngineState.State r6 = ImeEngineState.enginesRegistered(s2, 5);
        check("رفض: إعادة تسجيل محركات بعد اكتمالها يُعدّ",
                r6.phase == ImeEngineState.Phase.ENGINES_READY && r6.engines == 4 && r6.refused == 1);

        // ---- المدخل التالف: صفر محركات يرفض (العقد الصارم لا يُهزم من آلة الحالة)
        ImeEngineState.State r7 = ImeEngineState.enginesRegistered(s1, 0);
        check("رفض: صفر محركات ليس انتقالاً", r7.phase == ImeEngineState.Phase.CORE_READY && r7.refused == 1);
        ImeEngineState.State r8 = ImeEngineState.enginesRegistered(s1, -3);
        check("رفض: عدد سالب يُرفض", r8.refused == 1 && r8.phase == ImeEngineState.Phase.CORE_READY);

        // ---- الحتمية والخصوصية: نفس المدخل = نفس الحالة، ولا نص مستخدم في العرض
        ImeEngineState.State a = ImeEngineState.enginesRegistered(ImeEngineState.coreLoaded(ImeEngineState.INITIAL), 3);
        ImeEngineState.State b = ImeEngineState.enginesRegistered(ImeEngineState.coreLoaded(ImeEngineState.INITIAL), 3);
        check("حتمية: نفس الأحداث = نفس الحالة كاملة",
                a.phase == b.phase && a.engines == b.engines && a.refused == b.refused);
        check("privacy: العرض أسماء أطوار وأرقام فقط — لا نص مستخدم",
                !a.toString().contains("كلمة") && a.toString().startsWith("ENGINES_READY"));
        // ---- رفض مبكر ثم استكمال: الرفض لا يسدّ المسار (الطور يكمل والعدّ يبقى)
        ImeEngineState.State refusedEarly = ImeEngineState.coreLoaded(
                ImeEngineState.enginesRegistered(ImeEngineState.INITIAL, 2)); // التسجيل المبكر رُفض أولاً
        ImeEngineState.State completed = ImeEngineState.nnetReady(
                ImeEngineState.enginesRegistered(refusedEarly, 2));
        check("الرفض المبكر لا يمنع استكمال المسار (الطور يكتمل والرفض يبقى معدوداً)",
                completed.phase == ImeEngineState.Phase.NNET_READY && completed.refused == 1
                        && completed.engines == 2 && !ImeEngineState.ready(completed));
    }
}
