package com.hark.neokey

/** Smart text tools: wrong-layout fixer, inline calculator, Hijri date. */
object TextTools {

    private const val EN = "qwertyuiop[]asdfghjkl;'zxcvnm,./`QWERTYUIOPASDFGHJKLZXCVNM?"
    private const val AR = "ضصثقفغعهخحجدشسيبلاتنمكطئءؤرىةوزظذضصثقفغعهخحشسيبلاتنمئءؤرىة؟"
    private val EN2AR = HashMap<Char, String>()
    private val AR2EN = HashMap<Char, Char>()

    init {
        for (i in EN.indices) EN2AR[EN[i]] = AR[i].toString()
        EN2AR['b'] = "لا"
        EN2AR['B'] = "لا"
        // reverse: lowercase only
        val en = "qwertyuiop[]asdfghjkl;'zxcvnm,./`"
        val ar = "ضصثقفغعهخحجدشسيبلاتنمكطئءؤرىةوزظذ"
        for (i in en.indices) AR2EN[ar[i]] = en[i]
        AR2EN['؟'] = '?'
        AR2EN['أ'] = 'h'
        AR2EN['إ'] = 'h'
        AR2EN['آ'] = 'h'
        AR2EN['،'] = ','
    }

    @JvmStatic
    fun isMostlyLatin(s: String): Boolean {
        var lat = 0
        var ar = 0
        for (i in s.indices) {
            val c = s[i]
            if (c.code in 0x0600..0x06FF) ar++
            else if ((c in 'a'..'z') || (c in 'A'..'Z') || "[];',./`".indexOf(c) >= 0) lat++
        }
        return lat > ar
    }

    /** Converts text typed on the wrong layout to the other language. */
    @JvmStatic
    fun fixLayout(s: String): String {
        val b = StringBuilder()
        if (isMostlyLatin(s)) {
            for (i in s.indices) {
                val m = EN2AR[s[i]]
                b.append(m ?: s[i].toString())
            }
        } else {
            val t = s.replace("لا", "b").replace("لأ", "b").replace("لإ", "b").replace("لآ", "b")
            for (i in t.indices) {
                val m = AR2EN[t[i]]
                b.append(m ?: t[i])
            }
        }
        return b.toString()
    }

    // ------------------------------------------------------------ calculator

    /** Trailing math expression in s, or null. */
    @JvmStatic
    fun trailingExpr(s: String): String? {
        var i = s.length
        while (i > 0 && " ".indexOf(s[i - 1]) >= 0) i--
        if (i > 0 && s[i - 1] == '=') i--
        val end = i
        while (i > 0 && "0123456789٠١٢٣٤٥٦٧٨٩.,٫+-*/×÷()%^ ".indexOf(s[i - 1]) >= 0) i--
        val e = s.substring(i, end).trim()
        var hasOp = false
        var hasDigit = false
        for (k in e.indices) {
            val c = e[k]
            if ("+-*/×÷%^".indexOf(c) >= 0 && k > 0) hasOp = true
            if (Character.isDigit(c)) hasDigit = true
        }
        return if (hasOp && hasDigit) e else null
    }

    @JvmStatic
    fun evaluate(expr: String, arabicDigits: Boolean): String? {
        val n = StringBuilder()
        for (i in expr.indices) {
            var c = expr[i]
            if (c >= '٠' && c <= '٩') c = '0' + (c - '٠')
            else if (c == '×') c = '*'
            else if (c == '÷') c = '/'
            else if (c == '٫') c = '.'
            else if (c == ',') continue
            if (c != ' ') n.append(c)
        }
        return try {
            val p = Parser(n.toString())
            val v = p.expr()
            if (p.pos != p.s.length || java.lang.Double.isNaN(v) || java.lang.Double.isInfinite(v)) null
            else {
                val out: String =
                    if (Math.abs(v - Math.rint(v)) < 1e-9 && Math.abs(v) < 1e15)
                        java.lang.Long.toString(Math.rint(v).toLong())
                    else String.format(java.util.Locale.US, "%.6f", v)
                        .replace(Regex("0+$"), "").replace(Regex("\\.$"), "")
                if (arabicDigits) toArabicDigits(out) else out
            }
        } catch (e: Exception) {
            null
        }
    }

    private class Parser(val s: String) {
        var pos = 0

        fun peek(): Char = if (pos < s.length) s[pos] else '\u0000'

        fun expr(): Double {
            var v = term()
            while (peek() == '+' || peek() == '-') {
                val o = s[pos++]
                val r = term()
                v = if (o == '+') v + r else v - r
            }
            return v
        }

        fun term(): Double {
            var v = power()
            while (peek() == '*' || peek() == '/' || peek() == '%') {
                val o = s[pos++]
                if (o == '%' && (peek() == '\u0000' || peek() == '+' || peek() == '-' || peek() == ')')) {
                    v = v / 100
                    continue
                }
                val r = power()
                v = if (o == '*') v * r else if (o == '/') v / r else v % r
            }
            return v
        }

        fun power(): Double {
            var v = unary()
            if (peek() == '^') {
                pos++
                v = Math.pow(v, power())
            }
            return v
        }

        fun unary(): Double {
            if (peek() == '-') {
                pos++
                return -unary()
            }
            if (peek() == '+') {
                pos++
                return unary()
            }
            if (peek() == '(') {
                pos++
                val v = expr()
                if (peek() == ')') pos++
                return v
            }
            val st = pos
            while (Character.isDigit(peek()) || peek() == '.') pos++
            if (st == pos) throw IllegalArgumentException()
            return java.lang.Double.parseDouble(s.substring(st, pos))
        }
    }

    /** Western digits -> Arabic-Indic, or back if the text already uses Arabic-Indic. */
    @JvmStatic
    fun swapDigits(s: String): String {
        var west = 0
        var east = 0
        for (i in s.indices) {
            val c = s[i]
            if (c >= '0' && c <= '9') west++
            else if (c >= '٠' && c <= '٩') east++
        }
        val b = StringBuilder()
        for (i in s.indices) {
            val c = s[i]
            if (west >= east && c >= '0' && c <= '9') b.append('٠' + (c - '0'))
            else if (east > west && c >= '٠' && c <= '٩') b.append('0' + (c - '٠'))
            else b.append(c)
        }
        return b.toString()
    }

    /** lower -> Title -> UPPER -> lower */
    // the Java original used the default-locale toLowerCase/toUpperCase — preserved
    // call-for-call (the Kotlin invariant lowercase() would differ on non-invariant
    // default-locale devices; the deprecation is suppressed, not re-interpreted)
    @Suppress("DEPRECATION_ERROR")
    @JvmStatic
    fun cycleCase(s: String): String {
        if (s == s.toLowerCase()) {
            val b = StringBuilder()
            var start = true
            for (i in s.indices) {
                val c = s[i]
                b.append(if (start) Character.toUpperCase(c) else c)
                start = Character.isWhitespace(c)
            }
            val t = b.toString()
            return if (t == s) s.toUpperCase() else t
        }
        if (s == s.toUpperCase()) return s.toLowerCase()
        return s.toUpperCase()
    }

    @JvmStatic
    fun toArabicDigits(s: String): String {
        val b = StringBuilder()
        for (i in s.indices) {
            val c = s[i]
            if (c >= '0' && c <= '9') b.append('٠' + (c - '0'))
            else if (c == '.') b.append('٫')
            else b.append(c)
        }
        return b.toString()
    }

    // ------------------------------------------------------------ dates

    private val HIJRI_MONTHS = arrayOf("محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى",
            "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة")
    private val G_MONTHS = arrayOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو",
            "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")
    private val DAYS = arrayOf("الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")

    @JvmStatic
    fun todayArabic(arabicDigits: Boolean): String {
        val g = java.util.Calendar.getInstance()
        val day = DAYS[g.get(java.util.Calendar.DAY_OF_WEEK) - 1]
        val greg = g.get(java.util.Calendar.DAY_OF_MONTH).toString() + " " + G_MONTHS[g.get(java.util.Calendar.MONTH)] +
                " " + g.get(java.util.Calendar.YEAR) + "م"
        var hijri: String? = null
        if (android.os.Build.VERSION.SDK_INT >= 24) try {
            val h = android.icu.util.IslamicCalendar()
            h.setCalculationType(android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA)
            h.setTimeInMillis(System.currentTimeMillis())
            hijri = h.get(android.icu.util.Calendar.DAY_OF_MONTH).toString() + " " +
                    HIJRI_MONTHS[h.get(android.icu.util.Calendar.MONTH)] + " " +
                    h.get(android.icu.util.Calendar.YEAR) + "هـ"
        } catch (ignored: Throwable) {
        }
        val s = day + " " + (if (hijri != null) hijri + " الموافق " else "") + greg
        return if (arabicDigits) toArabicDigits(s) else s
    }

    /** W105: the other calendar for a typed date (Umm al-Qura, Android 7+), as «الموافق …»; null when unavailable. */
    @JvmStatic
    fun convertDate(ymdh: IntArray?, arabicDigits: Boolean): String? {
        if (ymdh == null || android.os.Build.VERSION.SDK_INT < 24) return null
        return try {
            val h = android.icu.util.IslamicCalendar()
            h.setCalculationType(android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA)
            val s: String
            if (ymdh[3] == 1) {
                h.clear()
                h.set(ymdh[0], ymdh[1] - 1, ymdh[2])
                val g = java.util.Calendar.getInstance()
                g.setTimeInMillis(h.getTimeInMillis())
                s = "الموافق " + DAYS[g.get(java.util.Calendar.DAY_OF_WEEK) - 1] + " " + g.get(java.util.Calendar.DAY_OF_MONTH) + " " +
                        G_MONTHS[g.get(java.util.Calendar.MONTH)] + " " + g.get(java.util.Calendar.YEAR) + "م"
            } else {
                val g = java.util.Calendar.getInstance()
                g.clear()
                g.set(ymdh[0], ymdh[1] - 1, ymdh[2], 12, 0)
                h.setTimeInMillis(g.getTimeInMillis())
                s = "الموافق " + DAYS[g.get(java.util.Calendar.DAY_OF_WEEK) - 1] + " " + h.get(android.icu.util.Calendar.DAY_OF_MONTH) + " " +
                        HIJRI_MONTHS[h.get(android.icu.util.Calendar.MONTH)] + " " + h.get(android.icu.util.Calendar.YEAR) + "هـ"
            }
            if (arabicDigits) toArabicDigits(s) else s
        } catch (e: Throwable) {
            null
        }
    }
}
