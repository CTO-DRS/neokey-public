package com.hark.neokey

/**
 * StripAccept — W61: قياس القبول المحلي للشريط الواعي. نقي JVM: صفر android.*.
 *
 * (S1 موجة استكمال K1 — النسخة الكوتلنية: نفس الحزمة والاسم والشكل الثنائي،
 *  الدلالة محفوظة بايت-ببايت مقابل الذهب الملتقط من Java قبل التحويل،
 *  وسطر قانون الصدق `if (!known) s = STRIP;` محفوظ حرفياً بفاصلته المنقوطة
 *  لأن هجمة acc.truth في ci/w61-negative-proof.sh تعض على نصه حرفياً.)
 *
 * الخارطة: «قياس قبول محلي (أي اقتراح قُبل) يغذي AdaptEngine ويظل في الجهاز».
 *
 * ما يُقاس: المصادر المعلَمة وقت الضغط فقط — لا تخمين ولا ادعاء:
 *   • personal  — رقاقة ★ (طبقة التكرار الشخصية، الشارة المرئية).
 *   • root      — عضو شجرة العائلة (الضغط الطويل ثم الاختيار).
 *   • clip      — رقاقة حافظة (CLIP_MARK / CLIP_SC_MARK).
 *   • strip     — رقاقة عامة من الشريط المعجمي (المصدر غير المعلَم وقت
 *                 الضغط يُحتسب هنا بصدق — لا يُنسب لقاموس بعينه ادعاءً).
 *
 * التغذية الموثقة لـ AdaptEngine: قبول رقاقة شخصية يعني الكلمة اجتازت
 * المقعد الشخصي — تعزيز +1 إضافي فوق تعلم الكتابة (وزن القبول المعلَم).
 * العدّادات تبقى في الجهاز (filesDir/strip_accept.txt — قانون 8).
 *
 * القوانين:
 *   • المصدر الفارغ/المجهول يُحتسب strip (الصدق في العدّ).
 *   • CAP للعدّادات ثابت بالعدّادات الست المعرفة (لا نمو).
 *   • المسح الكامل: wipe() → serialize() == "" (حالة مصنع بايتياً).
 *   • toString يطبع العدّادات فقط.
 *
 * الصيغة: source ␉ count لكل سطر (المصادر الست ثابتة الترتيب).
 */
class StripAccept {

    private val counts = LinkedHashMap<String, Long>()

    /** عدّ قبولاً واحداً — المصدر المجهول/الفارغ يُحتسب strip (الصدق). */
    fun accept(source: String?) {
        var s = if (source == null || source.isEmpty()) STRIP else source
        var known = false
        for (k in SOURCES) if (k == s) { known = true; break }
        if (!known) s = STRIP;
        val c = counts[s]
        counts[s] = (c ?: 0L) + 1L
    }

    /** عدّاد مصدر — 0 للمجهول. */
    fun count(source: String?): Long = if (source == null) 0L else (counts[source] ?: 0L)

    /** مجموع القبول الكلي. */
    fun total(): Long {
        var t = 0L
        for (c in counts.values) t += c
        return t
    }

    /** المسح الكامل — حالة مصنع بايتياً. */
    fun wipe() { counts.clear() }

    /** التسلسل — المصادر المعرفة فقط بترتيبها الثابت. */
    fun serialize(): String {
        val b = StringBuilder()
        for (k in SOURCES) {
            val c = counts[k]
            if (c != null) b.append(k).append('\t').append(c).append('\n')
        }
        return b.toString()
    }

    /**
     * التغذية الموثقة لـ AdaptEngine (W61): قبول رقاقة شخصية = تعزيز +1
     * إضافي فوق تعلم الكتابة — وزن القبول المعلَم، والكل في الجهاز.
     */
    fun feed(engine: AdaptEngine?, word: String?, day: Int) {
        if (engine != null && word != null && word.isNotEmpty()) engine.learn(word, day)
    }

    companion object {
        const val PERSONAL = "personal"
        const val ROOT = "root"
        const val CLIP = "clip"
        const val STRIP = "strip"

        @JvmField
        val SOURCES = arrayOf(PERSONAL, ROOT, CLIP, STRIP)

        /** التحليل من نص الملف — الأسطر الفاسدة/المجهولة تُتخطى ولا يُرمى استثناء. */
        @JvmStatic
        fun parse(text: String?): StripAccept {
            val a = StripAccept()
            if (text == null || text.isEmpty()) return a
            for (raw in text.split("\n")) {          // الأسطر الفارغة تُتخطى — مطابقة سلوك split الجافي بالنتيجة
                val line = raw.trim { it <= ' ' }    // دقة trim الجافية حرفياً (≤ ' ' لا isWhitespace)
                if (line.isEmpty() || line.startsWith("#")) continue
                val f = line.split("\t")
                if (f.size != 2) continue
                var known = false
                for (k in SOURCES) if (k == f[0]) { known = true; break }
                if (!known) continue
                val n: Long
                try {
                    n = f[1].trim { it <= ' ' }.toLong()
                } catch (e: NumberFormatException) {
                    continue
                }
                if (n < 0) continue
                a.counts[f[0]] = n
            }
            return a
        }
    }
}
