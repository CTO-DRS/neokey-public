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
        val width = q.length
        if (width > raw.length) return null
        if (width == 1) {
            for (i in raw.indices) {
                val c = raw[i]
                if (!isMark(c) && fold(c) == q[0]) return span(raw, i, i + 1)
            }
            return null
        }
        val prefix = IntArray(width)
        val positions = IntArray(width)
        var k = 0
        for (i in 1 until width) {
            val c = q[i]
            while (k > 0 && q[k] != c) k = prefix[k - 1]
            if (q[k] == c) k++
            prefix[i] = k
        }
        var cursor = 0
        var matched = 0
        for (i in raw.indices) {
            val c = raw[i]
            if (isMark(c)) continue
            val folded = fold(c)
            positions[cursor] = i
            cursor = if (cursor + 1 == width) 0 else cursor + 1
            while (matched > 0 && q[matched] != folded) matched = prefix[matched - 1]
            if (q[matched] == folded) matched++
            if (matched == width) return span(raw, positions[cursor], i + 1)
        }
        return null
    }

    private fun span(raw: String, start: Int, end: Int): IntArray {
        var boundary = end
        while (boundary < raw.length && isMark(raw[boundary])) boundary++
        return intArrayOf(start, boundary)
    }
}
