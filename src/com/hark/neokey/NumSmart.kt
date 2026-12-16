package com.hark.neokey

/**
 * W71 (roadmap v2): الأرقام الذكية NumSmart — «أرقامك بالعربية كما
 * تُقرأ». تبديل هندية/عربية للفواصل الرقمية، تنسيق عملة ونسبة مقاساً،
 * وتعميق أداة التاريخ الهجري — تحويل حسابي موثق أثناء الكتابة ضمن
 * شريط الأدوات. نقي JVM: لا شبكة، لا نموذج، لا حالة كائن — دالة نقية.
 *
 * Converted Java→Kotlin in sprint S1 (migration wave K1, batch 2) — under the
 * golden-equivalence gate (tests/golden/K1.json, ci/equivalence_gate.sh): the
 * static-call shape (@JvmStatic) and the documented constants keep their Java
 * names; the hijri arithmetic and every documented refusal are preserved
 * verbatim (round-trips proven on the full declared range by NumSmartTest).
 *
 * القوانين:
 *   1. الأرقام الهندية (٠-٩ U+0660–U+0669) والعربية (0-9) تتبادل
 *      بحتمية، والتجميع الثلاثي في الاتجاهين مقاس بالجدول المرجعي
 *      — لا تنسيق مبتكر خارج الجدول.
 *   2. العملة والنسبة بصيغ عربية موثقة حتمية («١٬٢٣٤٫٥٠ ر.س»،
 *      «٤٥٫٢٪») — الفاصلة العشرية «٫» وفاصل الآلاف «٬».
 *   3. العملات موثقة بالجدول (SAR/USD/EGP/AED/MAD/DZD) — خارجها
 *      رفض موثق (NUM_BAD_INPUT) لا تخمين.
 *   4. الهجري تحويل حسابي بالمواصفة القياسية (التقويم الجدولي:
 *      دورة 30 سنة × 354 يوماً + 11 كبيساً = 10631 يوماً، الكبيسة
 *      في مواضع 2,5,7,10,13,16,18,21,24,26,29، الشهور مفردة 30
 *      وزوجية 29 وذي الحجة 30 في الكبيسة) — والقلم المعياري
 *      1 محرم 1400هـ = 16 نوفمبر 1979م يُثبت في الاختبار.
 *   5. النطاق المعلن 1920–2100 ميلادي؛ خارجه رفض موثق
 *      (HIJRI_OUT_OF_RANGE) لا تخمين، والسنة الهجرية أعلى قيد
 *      بالمواصفة (عمر النمط الدوري) ترفض كذلك.
 *   6. كل تحويل يختبر ذهاباً وعودة على كامل النطاق — اليوم بميلاده
 *      يعود بنفسه بايتياً؛ أي انكسار يعض.
 *   7. المدخل التالف (رقم ناقص، شهر 13، يوم 30 في شهر 29) يرفض
 *      موثقاً — لا افتراض صامت.
 */
object NumSmart {

    const val OUT_OF_RANGE = "HIJRI_OUT_OF_RANGE"
    const val BAD_INPUT = "NUM_BAD_INPUT"

    /** النطاق المعلن للتحويل الهجري الحسابي (ميلادي) — خارجه رفض لا تخمين. */
    const val HIJRI_MIN_GREG = 1920
    const val HIJRI_MAX_GREG = 2100

    private val AR_DIGITS = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

    /** مواضع السنوات الكبيسة في الدورة الثلاثينية (المواصفة الجدولية القياسية). */
    private val LEAP_POS = intArrayOf(2, 5, 7, 10, 13, 16, 18, 21, 24, 26, 29)

    /** طول الدورة الثلاثينية بالأيام: 30×354 + 11 كبيساً = 10631. */
    private const val CYCLE_DAYS = 10631L

    // declaration order matters: the anchor constants call the functions below,
    // which read LEAP_POS/CYCLE_DAYS — exactly the Java static-init order
    /** القلم المعياري: 1 محرم 1400هـ = 16 نوفمبر 1979م (يُثبت في الاختبار). */
    private val H1400_ABS = hijriAbs(1400, 1, 1)
    private val G1979_11_16_ABS = gregAbs(1979, 11, 16)

    // ------------------------------------------------------------ الأرقام والتنسيق

    @JvmStatic
    fun isArabicIndic(c: Char): Boolean = c >= '\u0660' && c <= '\u0669'

    /** تحويل كل الأرقام الهندية في النص إلى عربية (0-9) — بلا مساس بغيرها. */
    @JvmStatic
    fun normalizeDigits(s: String?): String {
        if (s == null) return ""
        val b = StringBuilder()
        for (i in s.indices) {
            val c = s[i]
            if (isArabicIndic(c)) b.append('0' + (c - '\u0660'))
            else b.append(c)
        }
        return b.toString()
    }

    /** تحويل كل الأرقام العربية (0-9) في النص إلى هندية — بلا مساس بغيرها. */
    @JvmStatic
    fun toArabicIndic(s: String?): String {
        if (s == null) return ""
        val b = StringBuilder()
        for (i in s.indices) {
            val c = s[i]
            if (c >= '0' && c <= '9') b.append(AR_DIGITS[c - '0'])
            else b.append(c)
        }
        return b.toString()
    }

    /** عدد صحيح بالتجميع الثلاثي العربي — «١٬٢٣٤٬٥٧٧» (فاصل الآلاف «٬»). */
    @JvmStatic
    fun groupArabic(n: Long): String {
        val d = java.lang.Long.toString(Math.abs(n))
        val g = StringBuilder()
        for (i in d.indices) {
            if (i > 0 && (d.length - i) % 3 == 0) g.append('٬')
            g.append(d[i])
        }
        val out = toArabicIndic(g.toString())
        return if (n < 0) '−' + out else out
    }

    /** عدد عشري بالعربية — الفاصلة العشرية «٫» والتجميع الثلاثي للجزء الصحيح. */
    @JvmStatic
    fun decimalArabic(value: String?): String {
        val v = normalizeDigits(if (value == null) "" else value.trim())
        if (v.isEmpty()) return BAD_INPUT
        val dot = v.indexOf('.')
        val whole = if (dot < 0) v else v.substring(0, dot)
        val frac = if (dot < 0) "" else v.substring(dot + 1)
        if (whole.isEmpty() && frac.isEmpty()) return BAD_INPUT
        for (i in whole.indices)
            if (whole[i] < '0' || whole[i] > '9') return BAD_INPUT
        for (i in frac.indices)
            if (frac[i] < '0' || frac[i] > '9') return BAD_INPUT
        val b = StringBuilder(groupArabic(java.lang.Long.parseLong(if (whole.isEmpty()) "0" else whole)))
        if (dot >= 0) {
            b.append('٫')
            b.append(toArabicIndic(frac))
        }
        return b.toString()
    }

    /** العملات الموثقة — رمزها العربي الحتمي؛ خارجها null (الرفض لا تخمين). */
    @JvmStatic
    fun currencySymbol(code: String?): String? = when (code) {
        "SAR" -> "ر.س"
        "USD" -> "دولار"
        "EGP" -> "ج.م"
        "AED" -> "د.إ"
        "MAD" -> "د.م"
        "DZD" -> "د.ج"
        else -> null
    }

    /** عملة بالعربية: «١٬٢٣٤٫٥٠ ر.س» — رمز خارج الجدول = NUM_BAD_INPUT. */
    @JvmStatic
    fun formatCurrency(amount: String?, code: String?): String {
        val sym = currencySymbol(code) ?: return BAD_INPUT
        val a = decimalArabic(amount)
        if (a == BAD_INPUT) return BAD_INPUT
        return "$a $sym"
    }

    /** نسبة بالعربية: «٤٥٫٢٪» — مقاسة، الفاصلة العربية الحتمية. */
    @JvmStatic
    fun formatPercent(value: String?): String {
        val a = decimalArabic(value)
        if (a == BAD_INPUT) return BAD_INPUT
        return a + '٪'
    }

    // ------------------------------------------------------------ الهجري الحسابي

    /** الأيام المطلقة منذ 0001-01-01 ميلادي (يوم 0) — بالحساب القياسي. */
    private fun gregAbs(y: Int, m: Int, d: Int): Long {
        var days = 365L * (y - 1) + (y - 1) / 4 - (y - 1) / 100 + (y - 1) / 400
        val len = intArrayOf(31, if (isLeapG(y)) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        if (m < 1 || m > 12 || d < 1 || d > len[m - 1]) return -1
        for (i in 1 until m) days += len[i - 1].toLong()
        return days + d - 1
    }

    @JvmStatic
    fun isLeapG(y: Int): Boolean = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0

    @JvmStatic
    fun isLeapH(hy: Int): Boolean {
        if (hy < 1) return false
        val pos = ((hy - 1) % 30) + 1
        for (l in LEAP_POS) if (l == pos) return true
        return false
    }

    /** طول الشهر الهجري: المفردة 30، الزوجية 29، وذي الحجة 30 في الكبيسة. */
    @JvmStatic
    fun lenMonthH(hy: Int, hm: Int): Int {
        if (hy < 1 || hm < 1 || hm > 12) return -1
        if (hm % 2 == 1) return 30
        return if (hm == 12 && isLeapH(hy)) 30 else 29
    }

    /** الأيام المطلقة منذ 0001-01-01 ليوم هجري (سنة/شهر/يوم) — بحساب مغلق. */
    private fun hijriAbs(hy: Int, hm: Int, hd: Int): Long {
        if (hy < 1 || lenMonthH(hy, hm) < 0 || hd < 1 || hd > lenMonthH(hy, hm)) return -1
        val years = hy - 1
        val cycles = years / 30
        val rem = years % 30
        var days = cycles * CYCLE_DAYS
        for (i in 1..rem) days += if (isLeapH(i)) 355L else 354L
        for (i in 1 until hm) days += lenMonthH(hy, i).toLong()
        return days + hd - 1
    }

    /** التاريخ الهجري: سنة/شهر/يوم معروفة الأعضاء. */
    class Hijri(@JvmField val hy: Int, @JvmField val hm: Int, @JvmField val hd: Int) {
        /** العرض الموثق: «١٤٤٧/٠٥/١٢ هـ» — حتمي بالأرقام الهندية. */
        fun display(): String =
            toArabicIndic(String.format("%04d", hy)) + "/" + toArabicIndic(String.format("%02d", hm)) +
                    "/" + toArabicIndic(String.format("%02d", hd)) + " هـ"
    }

    /** ميلادي → هجري بالحساب المغلق؛ خارج النطاق أو مدخل تالف = null (الرفض لا تخمين). */
    @JvmStatic
    fun toHijri(y: Int, m: Int, d: Int): Hijri? {
        val g = gregAbs(y, m, d)
        if (g < 0 || y < HIJRI_MIN_GREG || y > HIJRI_MAX_GREG) return null
        val h = g - G1979_11_16_ABS + H1400_ABS   // اليوم الهجري المطلق
        if (h < 0) return null
        var rem = h % CYCLE_DAYS
        var hy = (h / CYCLE_DAYS * 30 + 1).toInt()
        while (rem >= 354L + (if (isLeapH(hy)) 1L else 0L)) {
            rem -= 354L + (if (isLeapH(hy)) 1L else 0L)
            hy++
        }
        var hm = 1
        while (rem >= lenMonthH(hy, hm)) {
            rem -= lenMonthH(hy, hm).toLong()
            hm++
        }
        return Hijri(hy, hm, rem.toInt() + 1)
    }

    /** هجري → ميلادي (سنة/شهر/يوم) — بالمصفوفة {y,m,d}؛ رفض موثق بالـ null. */
    @JvmStatic
    fun hijriToGregorian(hy: Int, hm: Int, hd: Int): IntArray? {
        val h = hijriAbs(hy, hm, hd)
        if (h < 0) return null
        val g = h - H1400_ABS + G1979_11_16_ABS
        // أمشي بالسنوات الميلادية على الأيام المطلقة
        var y = (g / 366).toInt()
        while (gregAbs(y + 1, 1, 1) <= g) y++
        if (y < HIJRI_MIN_GREG - 1 || y > HIJRI_MAX_GREG) return null
        while (gregAbs(y, 1, 1) > g) y--
        val len = intArrayOf(31, if (isLeapG(y)) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var left = g - gregAbs(y, 1, 1)
        var m = 1
        while (left >= len[m - 1]) {
            left -= len[m - 1].toLong()
            m++
        }
        return intArrayOf(y, m, left.toInt() + 1)
    }
}
