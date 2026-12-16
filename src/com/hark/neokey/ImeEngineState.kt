package com.hark.neokey

/**
 * ImeEngineState — S1 Day 9: the closed service state machine as a pure JVM
 * model (blueprint §3.3) — NO service wiring yet (S1 non-goal §17.2); it
 * merges into the IME wave (K5) with its laws intact:
 *
 *   • ONE closed path: Uninitialized → CoreReady → EnginesReady → NnetReady?
 *     — every transition is one pure event, and an out-of-order event is
 *     REFUSED by counting (fail-closed: the state announces itself; the
 *     keyboard keeps working — the load never blocks first key, blueprint
 *     §13.4.3).
 *   • The acceptance order is the documented load order of NeoKeyService
 *     (dictionaries first, contract engines second, the neural gap-filler
 *     last — optional by design, fail-open at load exactly as today).
 *   • PURE: no android.*, no threads, no I/O — JVM-tested as shipped, and
 *     the K5 wiring will drive it with the same events from onCreate.
 */
object ImeEngineState {

    /** الحالات المغلقة — الترتيب هو مسار القبول الموثق (قواميس ← محركات ← NN الاختياري). */
    enum class Phase {
        UNINITIALIZED, CORE_READY, ENGINES_READY, NNET_READY
    }

    /** بذرة الحالة: الطور الحالي + عدد المحركات المسجلة + الأحداث المرفوضة (رفض = عدّ لا استثناء). */
    class State(@JvmField val phase: Phase, @JvmField val engines: Int, @JvmField val refused: Int) {
        override fun toString(): String = phase.name + "(engines=" + engines + ",refused=" + refused + ")"
    }

    /** البداية المغلقة: لا شيء محمل، لا شيء مسجل، لا رفض. */
    @JvmField
    val INITIAL = State(Phase.UNINITIALIZED, 0, 0)

    /** coreLoaded: القواميس (ar/en) جاهزة — أول انتقال مسموح من UNINITIALIZED فقط. */
    @JvmStatic
    fun coreLoaded(s: State): State =
        if (s.phase == Phase.UNINITIALIZED) State(Phase.CORE_READY, s.engines, s.refused)
        else State(s.phase, s.engines, s.refused + 1)

    /** enginesRegistered(n): ‏n محركًا عبر العقد الصارم (Engines.set يرفض بنفسه) — بعد CoreReady فقط، n ≥ 1. */
    @JvmStatic
    fun enginesRegistered(s: State, n: Int): State =
        if (s.phase == Phase.CORE_READY && n > 0) State(Phase.ENGINES_READY, n, s.refused)
        else State(s.phase, s.engines, s.refused + 1)

    /** nnetReady: النموذج العصبي اختياري (fail-open بالحمل كما اليوم) — بعد EnginesReady فقط، مرة واحدة. */
    @JvmStatic
    fun nnetReady(s: State): State =
        if (s.phase == Phase.ENGINES_READY) State(Phase.NNET_READY, s.engines, s.refused)
        else State(s.phase, s.engines, s.refused + 1)

    /**
     * اللوحة صالحة للعمل من CoreReady فصاعداً — التحميل لا يمنع أول ضغطة
     * (القانون 13.4.3: حمل assets المتوازي لا يمنع أول ضغطة أبداً).
     */
    @JvmStatic
    fun keyboardUsable(s: State): Boolean = s.phase != Phase.UNINITIALIZED

    /** البذرة الكاملة: صفر رفض واللوحة صالحة — ما تُعلنه بوابة الحالة. */
    @JvmStatic
    fun ready(s: State): Boolean = keyboardUsable(s) && s.refused == 0
}
