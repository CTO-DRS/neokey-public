package com.hark.neokey

/**
 * SmartSwitch — المرحلة 1، البند C2 (الأسبوع 6): «تبديل ذكي بين الفصحى واللهجة
 * حسب السياق» مع احترام إعدادات المستخدم. نقي JVM: صفر android.*.
 *
 * Converted Java→Kotlin in sprint S1 (migration wave K1, batch 2) — under the
 * golden-equivalence gate (tests/golden/K1.json, ci/equivalence_gate.sh): the
 * Decision fields keep their public-final Java shape (@JvmField — the callers
 * read them as fields), the constructor stays callable with the same args, and
 * the deterministic no-state anti-flip law is preserved verbatim (Dialect,
 * wave K2, stays Java and keeps feeding this decision).
 *
 * المبدأ: القاموس الفصيح (ar) يبقى الأساس، وعندما يكشف Dialect لهجة خليجية
 * في نافذة الكتابة الأخيرة يُدمج قاموس اللهجة في الترشيح (كلمات اللهجة أولاً
 * ثم سدادة الفصحى) — «بديلاً عن الفصحى في التنبؤ عند الحاجة» كما في الخارطة.
 *
 * الأوضاع (pref dialect_mode، الافتراضي auto):
 *   off        → فصحى فقط، بلا كشف (مثل ما قبل هذا الأسبوع تماماً).
 *   msa        → فصحى صريح، الكشف يعمل لا شيء (احترام إعداد المستخدم حرفياً).
 *   auto       → الكشف من السياق: دليل خليجي قوي في النافذة ⇒ قاموس اللهجة.
 *   hijazi/najdi/gulf → لهجة مثبّتة بقرار المستخدم، بلا كشف.
 *
 * مانع التذبذب (حتمي، بلا حالة): التبديل للهجة يحتاج دليلين فأكثر في نافذة
 * الكشف (آخر 12 كلمة) — كلمة لهجة واحدة وسط فصحى لا تقلب القاموس؛ والعودة
 * للفصحى تلقائية لحظة أن يخلو السياق من دليل (كاشف بلا حالة أصلاً). هكذا
 * نفس المدخل = نفس القرار على أي جهاز، ولا شيء يُخزن عن المستخدم.
 *
 * المخرجات: Decision{dictId للقاموس المدمج، اللهجة، عدد الدليل، سبب مقروء}.
 * dictId يطابق أسماء الأصول assets/ar_*.txt التي أنتجها خط dictsrc في C1.
 */
object SmartSwitch {

    const val OFF = "off"
    const val AUTO = "auto"
    const val MSA = "msa"

    /** أدنى دليل (كلمات دالة) للتبديل للهجة في وضع auto — أقل من ذلك: فصحى. */
    const val MIN_EVIDENCE = 2

    /** قرار التبديل: أي قاموس يُدمج، ولماذا. */
    class Decision(
        @JvmField val dictId: String,     // "ar" | "ar_hijazi" | "ar_najdi" | "ar_gulf"
        @JvmField val dialect: String?,   // null للفصحى
        @JvmField val evidence: Int,      // كلمات الدليل في النافذة (−1 للوضع المثبّت)
        @JvmField val reason: String,     // off / msa-mode / fixed:<d> / auto:<d> / weak-evidence
    ) {
        /** صحيح إن كان القرار يفعّل قاموس لهجة (لا الفصحى). */
        fun dialectActive(): Boolean = dialect != null

        override fun equals(other: Any?): Boolean {
            if (other !is Decision) return false
            val d = other
            return dictId == d.dictId
                    && (if (dialect == null) d.dialect == null else dialect == d.dialect)
                    && evidence == d.evidence && reason == d.reason
        }

        override fun hashCode(): Int = dictId.hashCode() * 31 + evidence * 7 + reason.hashCode()

        override fun toString(): String = dictId + "(" + reason + ",e" + evidence + ")"
    }

    /** الأوضاع الصالحة للـ pref — أي قيمة أخرى ترتد إلى auto (لا يُرمى استثناء). */
    @JvmStatic
    fun validMode(m: String?): Boolean =
        OFF == m || AUTO == m || MSA == m
                || Dialect.HIJAZI == m || Dialect.NAJDI == m || Dialect.GULF == m

    /** معرّف القاموس للهجة — مطابق لأسماء الأصول. */
    @JvmStatic
    fun dictFor(dialect: String?): String = when (dialect) {
        Dialect.HIJAZI -> "ar_hijazi"
        Dialect.NAJDI -> "ar_najdi"
        Dialect.GULF -> "ar_gulf"
        else -> "ar"
    }

    /** قرار الوضع المثبّت: لهجة بقرار المستخدم بلا كشف. */
    private fun fixed(mode: String): Decision = Decision(dictFor(mode), mode, -1, "fixed:$mode")

    private fun msaDecision(reason: String, evidence: Int): Decision = Decision("ar", null, evidence, reason)

    /**
     * القرار لنافذة الكلمات الأخيرة (تُقطّع في Dialect.tokenize).
     * recentWords الفارغة أو null في وضع auto = فصحى (بداية الكتابة).
     */
    @JvmStatic
    fun decide(recentWords: List<String>?, mode: String?): Decision {
        val m = if (validMode(mode)) mode else AUTO
        if (OFF == m) return msaDecision("off", 0)
        if (MSA == m) return msaDecision("msa-mode", 0)
        if (AUTO != m) return fixed(m!!)
        val r = Dialect.detectWords(recentWords)
        if (Dialect.MSA == r.dialect) return msaDecision("auto-msa", 0)
        if (r.hits < MIN_EVIDENCE) return msaDecision("weak-evidence", r.hits)
        return Decision(dictFor(r.dialect), r.dialect, r.hits, "auto:" + r.dialect)
    }
}
