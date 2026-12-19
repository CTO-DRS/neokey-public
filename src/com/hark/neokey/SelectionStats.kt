package com.hark.neokey

/** Local, read-only selection summary. The source itself is never retained. */
internal class SelectionStats private constructor(
    @JvmField val codePoints: Int,
    @JvmField val words: Int
) {
    @JvmField val readingSeconds = (words * 60 + WORDS_PER_MINUTE - 1) / WORDS_PER_MINUTE

    companion object {
        const val MAX_SELECTION_UNITS = 8_000
        const val WORDS_PER_MINUTE = 200

        /** Count Unicode code points and word runs; reading time is an estimate. */
        @JvmStatic
        fun count(selected: CharSequence?): SelectionStats? {
            if (selected == null || selected.isEmpty() || selected.length > MAX_SELECTION_UNITS) return null
            var chars = 0
            var words = 0
            var word = false
            var visible = false
            var i = 0
            while (i < selected.length) {
                val cp = Character.codePointAt(selected, i)
                if (cp in Character.MIN_SURROGATE.code..Character.MAX_SURROGATE.code) return null
                i += Character.charCount(cp)
                chars++
                val type = Character.getType(cp)
                if (!Character.isWhitespace(cp) && !Character.isSpaceChar(cp) && type != Character.FORMAT.toInt()) {
                    visible = true
                }
                if (Character.isLetterOrDigit(cp)) {
                    if (!word) words++
                    word = true
                } else if (!(word && (isMark(type) || isInternalQuote(cp, selected, i)))) {
                    word = false
                }
            }
            return if (visible) SelectionStats(chars, words) else null
        }

        private fun isMark(type: Int) = type == Character.NON_SPACING_MARK.toInt() ||
            type == Character.COMBINING_SPACING_MARK.toInt() || type == Character.ENCLOSING_MARK.toInt()

        private fun isInternalQuote(cp: Int, text: CharSequence, next: Int) =
            (cp == '\''.code || cp == '\u2019'.code) && next < text.length &&
                Character.isLetterOrDigit(Character.codePointAt(text, next))
    }
}
