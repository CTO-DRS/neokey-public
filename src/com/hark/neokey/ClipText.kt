package com.hark.neokey

/** Pure-Java find/replace and counting for the clip editor (works on 100k+ char texts). */
object ClipText {

    const val MAX_HITS = 100_000

    /** Finds every match; returns [start, end) spans in the original text. */
    @JvmStatic
    fun findAll(text: String?, q: String?, caseSensitive: Boolean, wholeWord: Boolean, ignoreMarks: Boolean): MutableList<IntArray> {
        val out = ArrayList<IntArray>()
        if (text == null || q == null || q.isEmpty()) return out
        if (ignoreMarks) {
            val nq = if (caseSensitive) stripMarks(q) else ClipNorm.of(q)
            if (nq.isEmpty()) return out
            val n = text.length
            var s = 0
            while (s < n && out.size < MAX_HITS) {
                if (ClipNorm.isMark(text[s])) {
                    s++
                    continue
                }
                var i = s
                var j = 0
                while (i < n && j < nq.length) {
                    val c = text[i]
                    if (ClipNorm.isMark(c)) {
                        i++
                        continue
                    }
                    val a = if (caseSensitive) c else ClipNorm.fold(c)
                    if (a != nq[j]) break
                    i++
                    j++
                }
                if (j == nq.length) {
                    while (i < n && ClipNorm.isMark(text[i])) i++
                    if (!wholeWord || isWord(text, s, i)) {
                        out.add(intArrayOf(s, i))
                        s = i - 1   // the loop step below lands on the match end, like the Java for-update
                    }
                }
                s++
            }
            return out
        }
        var hay = if (caseSensitive) text else text.lowercase(java.util.Locale.ROOT)
        var nd = if (caseSensitive) q else q.lowercase(java.util.Locale.ROOT)
        if (hay.length != text.length) {
            hay = text
            nd = q
        }   // rare case-mapping length change: fall back to exact
        var from = 0
        while (out.size < MAX_HITS) {
            val i = hay.indexOf(nd, from)
            if (i < 0) break
            val e = i + nd.length
            if (!wholeWord || isWord(text, i, e)) {
                out.add(intArrayOf(i, e))
                from = e
            } else from = i + 1
        }
        return out
    }

    @JvmStatic
    fun stripMarks(s: String): String {
        val b = StringBuilder(s.length)
        for (i in s.indices) if (!ClipNorm.isMark(s[i])) b.append(s[i])
        return b.toString()
    }

    /**
     * W48 text tool: whitespace tidy. Inside a line, every whitespace run becomes one space and
     * line edges are trimmed; N consecutive blank lines collapse to ONE blank line; leading and
     * trailing blank lines disappear. Words and paragraph structure are never touched.
     */
    @JvmStatic
    fun tidy(s: String?): String? {
        if (s == null || s.isEmpty()) return s ?: ""
        val b = StringBuilder(s.length)
        val n = s.length
        var i = 0
        var pendingBlank = false
        while (i < n) {
            val line = StringBuilder()
            var ws = false
            while (i < n && s[i] != '\n') {
                val c = s[i++]
                if (Character.isWhitespace(c)) ws = true
                else {
                    if (ws && line.length > 0) line.append(' ')
                    ws = false
                    line.append(c)
                }
            }
            i++   // the newline itself
            if (line.length == 0) pendingBlank = true
            else {
                if (pendingBlank && b.length > 0) b.append('\n')
                pendingBlank = false
                if (b.length > 0) b.append('\n')
                b.append(line)
            }
        }
        return b.toString()
    }

    private fun isWordChar(c: Char): Boolean = Character.isLetterOrDigit(c) || ClipNorm.isMark(c) || c == '_'

    @JvmStatic
    fun isWord(t: String, s: Int, e: Int): Boolean =
        (s == 0 || !isWordChar(t[s - 1])) && (e >= t.length || !isWordChar(t[e]))

    /** Replaces the given spans (from findAll) in one pass. */
    @JvmStatic
    fun replaceSpans(text: String, spans: List<IntArray>, with: String): String {
        val b = StringBuilder(text.length)
        var last = 0
        for (s in spans) {
            b.append(text, last, s[0]).append(with)
            last = s[1]
        }
        b.append(text, last, text.length)
        return b.toString()
    }

    /** {chars, words, lines} — chars counts code points, so an emoji is one. */
    @JvmStatic
    fun counts(t: String?): IntArray {
        if (t == null || t.isEmpty()) return intArrayOf(0, 0, 0)
        val chars = t.codePointCount(0, t.length)
        var words = 0
        var lines = 1
        var `in` = false
        for (i in t.indices) {
            val c = t[i]
            if (c == '\n') lines++
            val ws = Character.isWhitespace(c)
            if (!ws && !`in`) {
                words++
                `in` = true
            } else if (ws) `in` = false
        }
        return intArrayOf(chars, words, lines)
    }
}
