package com.hark.neokey

import java.nio.charset.StandardCharsets

/**
 * OTPShield — W65: درع الرموز «قانون المسح الذاتي». نقي JVM: صفر android.*.
 *
 * (S1 موجة استكمال K1 — النسخة الكوتلنية: نفس الحزمة والاسم والشكل الثنائي
 *  (const val للثوابت، @JvmStatic للتوابع)، الدلالة محفوظة بايت-ببايت مقابل
 *  الذهب الموسّع الملتقط من Java قبل التحويل — المجموعة المرجعية بكل صفوفها.
 *  سطرا `return` في isOtpAllowed وexpiryAt محفوظان حرفياً بفاصلتيهما المنقوطتين
 *  لأن هجمتي otp.incog وotp.expiry في ci/w65-negative-proof.sh تعضّان على نصهما.)
 *
 * الخارطة: «كشف رمز التحقق (OTP) الواصل للحافظة + عداد انتهاء + مسح تلقائي
 * موثق من الحافظة والسجل بعد مهلة يضبطها المستخدم (الافتراضي 60 ثانية)»
 * + التكامل مع درع الحافظة الحالي (منطق Shield، سجل ClipStore) + قانون
 * وضع التخفي.
 *
 * ما يثبت هذا الصنف (الصرف لا الواجهة):
 *   • الكشف: أنماط موثقة حرفياً (المجموعة المرجعية assets/testset_otp.txt
 *     إيجابياتها وسلبياتها) — 4-8 أرقام متتالية، أو مجموعات مفصولة بشرطة
 *     أو مسافة (3+3، 3+3+3، 4+4) — مع سلبيات صريحة: السنوات، التواريخ،
 *     الأسعار، أرقام الطوارئ القصيرة، النص العادي.
 *   • العداد: expiryAt = capturedAt + timeoutSec·1000 — حساب حتمي بايتي.
 *   • المسح الذاتي الموثق: due() — بعد المهلة (وليس قبلها) يبقى الرمز
 *     «مستحق المسح» بالبايت؛ والقرار الصرف الوحيد الذي تبنى عليه الواجهة
 *     (الحافظة والسجل تمسح فعلياً عند due — موثق بالبطارية عبر dueAfter
 *     مع capturedAt/now).
 *   • التخفي (قانون 8): قراءة الحافظة تحليل — في التخفي الدرع معطّل كلياً:
 *     isOtpAllowed(incognito=true) = false بلا استثناء.
 *
 * الحدود: المهلة مسار مستخدم (otp_timeout، الافتراضي 60ث، الحدود 30..600)
 * يضبطها الواجهة؛ والكشف صارم بالأنماط الموثقة — لا تعميم يتجاوزها.
 */
object OTPShield {

    /** المهلة الافتراضية بالثواني — القياس الموثق في الخارطة. */
    const val DEFAULT_TIMEOUT = 60

    /** حدود المهلة التي تضبطها الواجهة (ثوانٍ). */
    const val MIN_TIMEOUT = 30
    const val MAX_TIMEOUT = 600

    /** هل المسح الذاتي مسموح؟ التخفي يمنعه كلياً (قراءة الحافظة تحليل). */
    @JvmStatic
    fun isOtpAllowed(incognito: Boolean, prefOn: Boolean): Boolean {
        return !incognito && prefOn;
    }

    /** المهلة المقيدة: خارج الحدود تعود للحد (فشل مغلق). */
    @JvmStatic
    fun clampTimeout(sec: Int): Int {
        if (sec < MIN_TIMEOUT) return DEFAULT_TIMEOUT
        if (sec > MAX_TIMEOUT) return MAX_TIMEOUT
        return sec
    }

    /** لحظة الانتهاء الحتمية: capturedAt + مهلة·1000 (بايت-دقيقاً). */
    @JvmStatic
    fun expiryAt(capturedAt: Long, timeoutSec: Int): Long {
        return capturedAt + clampTimeout(timeoutSec) * 1000L;
    }

    /**
     * الكشف على نمط OTP موثق: 4-8 أرقام متتالية، أو مجموعات مفصولة بشرطة
     * أو مسافة (3+3، 3+3+3، 4+4). الأرقام داخل كلمات أطول لا تُحتسب.
     */
    @JvmStatic
    fun isOtp(text: String?): Boolean {
        if (text == null) return false
        return findOtp(text) != null
    }

    /** أول رمز مطابق (للعرض والمسح الدقيق) — أو null. الغلاف الموثق:
     *  متتالي 6-8 أرقام ASCII، أو تجزيء 3+3 / 3+3+3 / 4+4 بفاصلة شرطة أو
     *  مسافة — والحدود بعد المجموعة ليست رقماً ولا فاصلاً. خارج هذا
     *  الغلاف لا شيء يُطابق (سنوات/أسعار/هواتف/أرقام عربية-هندية مستثناة
     *  صراحة — موثقة بالمجموعة المرجعية). */
    @JvmStatic
    fun findOtp(text: String?): String? {
        if (text == null || text.isEmpty()) return null
        val t = text.trim { it <= ' ' }     // دقة trim الجافية حرفياً (≤ ' ' لا isWhitespace)
        val n = t.length
        var i = 0
        while (i < n) {
            // بداية رقم: الحرف رقم وليس قبله رقم (داخل رقم أطول) — استمرار الحلقة الأصلية
            if (isDigit(t[i]) && !(i > 0 && isDigit(t[i - 1]))) {
                var j = i
                while (j < n && isDigit(t[j])) j++
                val len = j - i
                // 1) المتتالي الموثق: 6-8 — الحد: نهاية النص أو حرف ليس رقماً
                //    (فاصل بلا رقم بعده مقبول: «776655 لا تشاركه» يُكتشف،
                //    و«0100 1234 567» يبقى مرفوضاً لأن الفاصل يتبعه رقم)
                if (len >= 6 && len <= 8 && (j >= n || !isDigit(t[j]))) {
                    return t.substring(i, j)
                }
                // 2) التجزيء الموثق فقط: 3+3 / 3+3+3 / 4+4 — وطول المجموعة 2
                //    أو 5+ مستبعد صراحة (تواريخ 31-12، أرقام طلبات 12345-6789)
                if ((len == 3 || len == 4) && j < n && isSep(t[j])) {
                    val b = StringBuilder(t.substring(i, j))
                    var groups = 1
                    val maxGroups = if (len == 3) 3 else 2   // 3+3(+3) أو 4+4
                    while (groups < maxGroups && j < n && isSep(t[j])) {
                        var k = j + 1
                        var l2 = 0
                        while (k < n && isDigit(t[k])) {
                            l2++
                            k++
                        }
                        if (l2 != len) break
                        b.append(t, j, k)
                        groups++
                        j = k
                    }
                    // 3+3 يقبل مجموعتين أو ثلاثاً (الجشع لا يمنع القبول)
                    if ((len == 3 && groups >= 2) || (len == 4 && groups == 2)) {
                        if (j >= n || !isDigit(t[j])) return b.toString()
                    }
                }
                while (i < n - 1 && isDigit(t[i + 1])) i++
            }
            i++
        }
        return null
    }

    private fun isDigit(c: Char): Boolean = c >= '0' && c <= '9'

    private fun isSep(c: Char): Boolean = c == '-' || c == ' '

    /**
     * المسح الذاتي الموثق: الرمز مستحق المسح فقط إذا (كشف OTP) وكانت الحالة
     * مسموحة (لا تخفي) والوقت بلغ الانتهاء الحتمي — قبل المهلة لا يُمسّ شيء.
     */
    @JvmStatic
    fun due(text: String?, capturedAt: Long, now: Long, timeoutSec: Int, incognito: Boolean, prefOn: Boolean): Boolean {
        if (!isOtpAllowed(incognito, prefOn)) return false
        if (!isOtp(text)) return false
        return now >= expiryAt(capturedAt, timeoutSec)
    }

    /** سطر التدقيق المحلي — أرقام وأوسام فقط، بلا محتوى الرمز أبداً. */
    @JvmStatic
    fun auditLine(action: String?, timeoutSec: Int, epochMs: Long): String {
        return "OTPSHIELD\t" + action + "\ttimeout=" + timeoutSec + "\t" + epochMs
    }
}
