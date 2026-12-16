package com.hark.neokey

/**
 * Phase 1, item B (week 2): the user's never-correct list as a real data type —
 * «امتداد منطق "تراجع = لا تصحح مرة أخرى" الحالي إلى قوائم استثناء ذكية لكل مستخدم».
 *
 * The pref (nocorrect) stores the list \u0001-joined, newest last. Until now the
 * service inline-split it and Correction2 checked it — the semantics lived in two
 * heads. This class is the single source:
 *   • parse / serialize round-trip;
 *   • add keeps the newest occurrence, dedups by RAW-lowercase AND normalized key
 *     (so «مشكله» and «مشكلة» occupy one entry — a user exclusion can never be
 *     bypassed by the hamza spelling), caps at CAP keeping the latest;
 *   • remove understands either spelling (raw or normalized);
 *   • shouldSkip is the exact check Correction2 and the service apply.
 *
 * Pure logic, zero android.* — JVM-tested as shipped (and R8 strips it).
 */
// the Java original used the default-locale String.toLowerCase() — preserved
// call-for-call (the Kotlin invariant lowercase() would differ on non-invariant
// default-locale devices; the deprecation is suppressed, not re-interpreted)
@Suppress("DEPRECATION_ERROR")
object Exceptions {

    /** Maximum entries kept (oldest dropped first) — the pref must stay small. */
    const val CAP = 300

    /** The separator the pref has always used (join in NeoKeyService since v18.1). */
    const val SEP = "\u0001"

    /** Parse the pref value into an ordered list (empty/null safe, blanks dropped). */
    @JvmStatic
    fun parse(pref: String?): List<String> {
        val out = ArrayList<String>()
        if (pref == null || pref.isEmpty()) return out
        for (x in pref.split(SEP)) if (x.isNotEmpty() && !out.contains(x)) out.add(x)
        return out
    }

    /** Serialize back to the pref value (already capped by add). */
    @JvmStatic
    fun serialize(list: List<String>?): String {
        if (list == null || list.isEmpty()) return ""
        val b = StringBuilder()
        for (x in list) b.append(x).append(SEP)
        return b.substring(0, b.length - 1)
    }

    /** Add a word (dedup by raw-lowercase or normalized key; newest wins; cap keeps latest). */
    @JvmStatic
    fun add(list: List<String>?, word: String?): List<String>? {
        if (word == null || word.isEmpty()) return list
        val raw = word.toLowerCase()
        val norm = Dictionary.norm(word)
        val out = ArrayList<String>()
        for (x in list!!) {   // the Java shape: a null list with a valid word fails exactly the same
            if (x.equals(word, ignoreCase = true) || x.toLowerCase() == raw
                || Dictionary.norm(x) == norm) continue   // drop older/duplicate forms
            out.add(x)
        }
        out.add(raw)
        return if (out.size > CAP) ArrayList(out.subList(out.size - CAP, out.size)) else out
    }

    /** Remove a word (matches raw, raw-lowercase or normalized spelling). */
    @JvmStatic
    fun remove(list: List<String>?, word: String?): List<String>? {
        if (word == null || word.isEmpty() || list == null) return list
        val raw = word.toLowerCase()
        val norm = Dictionary.norm(word)
        val out = ArrayList<String>()
        for (x in list)
            if (x.toLowerCase() != raw && Dictionary.norm(x) != norm) out.add(x)
        return out
    }

    /** Skip-check against any collection (the set in the service, lists in tests). */
    @JvmStatic
    fun shouldSkip(word: String?, coll: Collection<String>?): Boolean {
        if (word == null || word.isEmpty() || coll == null || coll.isEmpty()) return false
        val raw = word.toLowerCase()
        val norm = Dictionary.norm(word)
        for (x in coll)
            if (x == raw || Dictionary.norm(x) == norm) return true
        return false
    }

    /** Count for the settings row label. */
    @JvmStatic
    fun count(pref: String?): Int = parse(pref).size
}
