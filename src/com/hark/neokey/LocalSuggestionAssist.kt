package com.hark.neokey

import java.util.Collections
import java.util.Locale

/** Opt-in local suggestions. No editor, preference, network, or file writes.
 * The caller still previews a result and binds acceptance to the original editor span. */
internal object LocalSuggestionAssist {
    const val PREF_AR = "local_assist_ar"
    const val PREF_EN = "local_assist_en"
    private const val MAX_COMMON_RANK = 12_000
    private const val MAX_WORD = 24
    private const val MAX_VARIANTS = 16

    class Result(completions: List<String>, @JvmField val repeatedLetterCorrection: String?) {
        @JvmField val completions: List<String> = Collections.unmodifiableList(completions)
    }

    private val EMPTY = Result(emptyList(), null)

    @JvmStatic
    fun suggest(
        typed: String?, arabic: Boolean, arabicOptIn: Boolean, englishOptIn: Boolean,
        privacy: EditorPrivacy?, incognito: Boolean, guest: Boolean, dictionary: Dictionary?
    ): Result {
        if (!(if (arabic) arabicOptIn else englishOptIn) || privacy != EditorPrivacy.ORDINARY ||
            incognito || guest || dictionary == null || !dictionary.supportsLocalSuggestions(arabic) ||
            typed == null || typed.length < 3 || typed.length > MAX_WORD
        ) return EMPTY
        val canonical = if (arabic) typed else typed.lowercase(Locale.ROOT)
        if (!Dictionary.literalSuggestionWord(canonical, arabic)) return EMPTY
        val title = !arabic && typed[0] in 'A'..'Z'
        if (!arabic && typed != cased(canonical, title)) return EMPTY  // Preserve acronyms and mixed case.
        val completions = ArrayList<String>()
        for (word in dictionary.shippedCompletions(canonical, MAX_COMMON_RANK, 2)) {
            completions.add(cased(word, title))
        }
        return Result(completions, repeatedLetter(canonical, dictionary)?.let { cased(it, title) })
    }

    private fun repeatedLetter(word: String, dictionary: Dictionary): String? {
        var hasRepeat = false
        for (i in 1 until word.length) if (word[i] == word[i - 1]) {
            hasRepeat = true
            break
        }
        if (!hasRepeat || dictionary.knows(word)) return null
        val seen = LinkedHashSet<String>()
        var frontier: Set<String> = setOf(word)
        var unique: String? = null
        // Only remove adjacent repeats. Never substitute, transpose, insert, or strip marks.
        for (removed in 0 until 3) {
            val next = LinkedHashSet<String>()
            for (wordAtDepth in frontier) {
                if (wordAtDepth.length <= 3) continue
                for (i in 1 until wordAtDepth.length) {
                    if (wordAtDepth[i] != wordAtDepth[i - 1]) continue
                    val variant = wordAtDepth.substring(0, i) + wordAtDepth.substring(i + 1)
                    if (!seen.add(variant)) continue
                    if (seen.size > MAX_VARIANTS) return null
                    next.add(variant)
                    if (!dictionary.knows(variant)) continue
                    if (unique != null && unique != variant) return null
                    unique = variant
                }
            }
            if (next.isEmpty()) break
            frontier = next
        }
        val rank = if (unique == null) -1 else dictionary.shippedRank(unique)
        return if (rank in 0 until MAX_COMMON_RANK) unique else null
    }

    private fun cased(text: String, title: Boolean): String =
        if (title) Character.toUpperCase(text[0]) + text.substring(1) else text
}
