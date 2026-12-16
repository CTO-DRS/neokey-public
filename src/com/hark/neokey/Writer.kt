package com.hark.neokey

import java.nio.charset.StandardCharsets

/**
 * Offline professional message templates (Arabic + English). Every result is a draft the user edits.
 *
 *  W54 capacity trim (law 6 — knowledge out of the dex): the template text lives in
 *  assets/writer_templates.txt, extracted byte-exactly from this file's history by
 *  scripts/trim_w54.py (the ONE derivation). This class is the thin strict interpreter:
 *  init(byte[]) refuses anything but the exact documented shape — 7 categories,
 *  3/3/3/3/8/3/3 variants per language, sequential variant ids, no empty text — so a
 *  truncated or tampered asset is a loud failure, never a half-loaded template bank.
 *
 *  (S1 موجة استكمال K1 — النسخة الكوتلنية: نفس الحزمة والاسم والشكل الثنائي
 *  (@JvmField لثوابت المصفوفات، const val لSHORT، @JvmStatic للتوابع)، والدلالة
 *  محفوظة بايت-ببايت مقابل الذهب الموسّع الملتقط من Java قبل التحويل: أوسام
 *  الرفض التسعة حرفية، وsplit بحد 4 يحفظ النص كما هو (الأعمدة الزائدة تبقى
 *  داخل النص لا عموداً خامساً).)
 */
object Writer {
    @JvmField
    val CATS = arrayOf("رسمية", "خدمة العملاء", "عمل", "توظيف", "ردود مختصرة", "اعتذار", "شكر")
    @JvmField
    val TONES = arrayOf("رسمي", "مهني ودّي", "مختصر")
    @JvmField
    val LANGS = arrayOf("عربي", "English")
    const val SHORT = 4

    /** Variants per category — the shape the asset must reproduce exactly. */
    private val PER_CAT = intArrayOf(3, 3, 3, 3, 8, 3, 3)

    @Volatile
    private var AR: Array<Array<String?>?>? = null
    @Volatile
    private var EN: Array<Array<String?>?>? = null

    /** Strict load (fail-closed): any drift in shape refuses the whole bank. */
    @JvmStatic
    fun init(raw: ByteArray) {
        val a = arrayOfNulls<Array<String?>>(7)
        val e = arrayOfNulls<Array<String?>>(7)
        val ac = IntArray(7)
        val ec = IntArray(7)
        for (line in String(raw, StandardCharsets.UTF_8).split("\n")) {
            if (line.isEmpty() || line[0] == '#') continue
            val p = line.split("\t", limit = 4)
            if (p.size != 4) throw IllegalArgumentException("writer.templates.columns")
            val lang: Int = when (p[0]) {
                "A" -> 0
                "E" -> 1
                else -> throw IllegalArgumentException("writer.templates.lang")
            }
            val cat: Int
            val v: Int
            try {
                cat = p[1].toInt()
                v = p[2].toInt()
            } catch (ex: NumberFormatException) {
                throw IllegalArgumentException("writer.templates.index")
            }
            if (cat < 0 || cat > 6 || p[3].isEmpty()) throw IllegalArgumentException("writer.templates.shape")
            val cnt = if (lang == 0) ac else ec
            if (v != cnt[cat] || ++cnt[cat] > PER_CAT[cat]) throw IllegalArgumentException("writer.templates.order")
            val tgt = if (lang == 0) a else e
            if (tgt[cat] == null) tgt[cat] = arrayOfNulls(PER_CAT[cat])
            tgt[cat]!![v] = p[3]
        }
        for (c in 0..6) {
            if (ac[c] != PER_CAT[c] || ec[c] != PER_CAT[c]) throw IllegalArgumentException("writer.templates.count")
            for (v in 0 until PER_CAT[c])
                if (a[c]!![v] == null || e[c]!![v] == null) throw IllegalArgumentException("writer.templates.hole")
        }
        AR = a
        EN = e
    }

    private fun set(lang: Int): Array<Array<String?>?> {
        val s = if (lang == 1) EN else AR
        return s ?: throw IllegalStateException("writer.templates.not_loaded")
    }

    @JvmStatic
    fun variants(cat: Int, lang: Int): Int = set(lang)[cat]!!.size

    @JvmStatic
    fun shortReplies(lang: Int): Array<String?> = set(lang)[SHORT]!!

    /** Builds a draft. Empty fields become [brackets] so the user sees what to fill in. */
    @JvmStatic
    fun compose(cat: Int, tone: Int, lang: Int, to: String?, from: String?, topic: String?, variant: Int): String {
        val en = lang == 1
        val set = set(lang)[cat]!!
        var body: String = set[((variant % set.size) + set.size) % set.size]!!
        if (cat == SHORT) return body
        val t = if (topic == null || topic.trim { it <= ' ' }.isEmpty()) (if (en) "[subject]" else "[الموضوع]") else topic.trim { it <= ' ' }
        body = body.replace("{t}", t)
        if (tone == 2) body = firstSentence(body, en)
        val toName = to?.trim { it <= ' ' } ?: ""
        val fromName = from?.trim { it <= ' ' } ?: ""
        val b = StringBuilder()
        if ((cat == 0 || cat == 2 || cat == 3) && tone != 2) b.append(if (en) "Subject: " else "الموضوع: ").append(subject(cat, t, en)).append("\n\n")
        b.append(greeting(tone, en, toName, cat)).append("\n\n").append(body).append("\n\n").append(closing(tone, en, fromName, cat))
        return b.toString()
    }

    private fun subject(cat: Int, t: String, en: Boolean): String {
        if (cat == 3) return if (en) "Application for $t" else "طلب توظيف - $t"
        return t
    }

    private fun greeting(tone: Int, en: Boolean, to: String, cat: Int): String {
        if (en) {
            if (tone == 0) return if (to.isEmpty()) "Dear Sir or Madam," else "Dear $to,"
            if (tone == 1) return (if (to.isEmpty()) "Hello," else "Hi $to,") + (if (cat == 1) "" else "\nI hope you are well.")
            return if (to.isEmpty()) "Hi," else "Hi $to,"
        }
        if (tone == 0) return (if (to.isEmpty()) "" else "سعادة/ $to المحترم\n") + "السلام عليكم ورحمة الله وبركاته، وبعد:"
        if (tone == 1) return (if (to.isEmpty()) "مرحباً،" else "مرحباً $to،") + (if (cat == 1) "" else "\nأتمنى أن تكون بخير.")
        return if (to.isEmpty()) "أهلاً،" else "أهلاً $to،"
    }

    private fun closing(tone: Int, en: Boolean, from: String, cat: Int): String {
        var sign = if (from.isEmpty()) (if (en) "[Your name]" else "[اسمك]") else from
        if (cat == 1) sign = if (from.isEmpty()) (if (en) "Customer Care Team" else "فريق خدمة العملاء") else from
        if (en) return (if (tone == 0) "Yours faithfully," else if (tone == 1) "Kind regards," else "Thanks,") + "\n" + sign
        return (if (tone == 0) "وتفضلوا بقبول فائق الاحترام والتقدير،" else if (tone == 1) "مع خالص التحية،" else "شكراً لك،") + "\n" + sign
    }

    private fun firstSentence(s: String, en: Boolean): String {
        var i = s.indexOf(". ")
        if (i < 0) i = s.indexOf(".")
        return if (i > 0) s.substring(0, i + 1) else s
    }
}
