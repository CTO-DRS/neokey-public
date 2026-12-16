package com.hark.neokey

/**
 * Search normalisation for the clipboard: lowercase, Arabic diacritics and tatweel removed,
 * alef/yaa/taa-marbuta forms unified, Arabic-Indic digits to ASCII. Used only for the
 * hidden search column; the stored text itself is never changed.
 */
object ClipNorm {

    @JvmStatic
    fun isMark(c: Char): Boolean =
        (c >= '\u064B' && c <= '\u065F') || c == '\u0670' || c == '\u0640'
                || (c >= '\u06D6' && c <= '\u06ED') || c == '\u200C' || c == '\u200D'
                || c == '\u200F' || c == '\u200E'

    @JvmStatic
    fun fold(c: Char): Char = when (c) {
        'أ', 'إ', 'آ', 'ٱ' -> 'ا'
        'ى' -> 'ي'
        'ة' -> 'ه'
        'ؤ' -> 'و'
        'ئ' -> 'ي'
        else -> when {
            c >= '\u0660' && c <= '\u0669' -> '0' + (c - '\u0660')
            c >= '\u06F0' && c <= '\u06F9' -> '0' + (c - '\u06F0')
            else -> Character.toLowerCase(c)
        }
    }

    @JvmStatic
    fun of(s: String?): String {
        if (s == null) return ""
        val b = StringBuilder(s.length)
        for (i in s.indices) {
            val c = s[i]
            if (isMark(c)) continue
            b.append(fold(c))
        }
        return b.toString()
    }

    /** Finds q (already normalised) inside raw text; returns {start, end} in raw indices or null. */
    @JvmStatic
    fun find(raw: String?, q: String?): IntArray? {
        if (raw == null || q == null || q.isEmpty()) return null
        val n = raw.length
        for (start in 0 until n) {
            if (isMark(raw[start])) continue
            var i = start
            var j = 0
            while (i < n && j < q.length) {
                val c = raw[i]
                if (isMark(c)) {
                    i++
                    continue
                }
                if (fold(c) != q[j]) break
                i++
                j++
            }
            if (j == q.length) {
                while (i < n && isMark(raw[i])) i++   // keep trailing tashkeel with the match
                return intArrayOf(start, i)
            }
        }
        return null
    }
}
