package com.hark.neokey

import java.util.ArrayList
import java.util.HashSet
import java.util.concurrent.atomic.AtomicLong

/**
 * Engines — the ONE fail-closed dispatcher over the registered Engine
 * implementations (the W55 contract, ROADMAP-V2 W55). The keyboard's single
 * call site: Engines.run(ctx, limit) — every registered engine consulted in
 * registration order, its output sanitized and source-labeled, its failure
 * contained to a counter. The registry ships EMPTY: the keyboard is
 * fail-closed silent until W56+ registers the first real engine.
 *
 * Converted Java→Kotlin in sprint S1 (migration wave K1, batch 1) — under the
 * golden-equivalence gate (tests/golden/K1.json, ci/equivalence_gate.sh): the
 * static-call shape for the Java callers (@JvmStatic set/ids/failures/run and
 * the MAX_PER_ENGINE constant) and the exact containment semantics are
 * preserved; the Kotlin model reuses the same java.util structures so the
 * registry swap stays a volatile array read lock-free on the hot path.
 *
 * Failure containment (the exit-safe law — خروج آمن عند كل فشل):
 *   • an engine that throws (any Throwable) → contained, failures++, the rest flow;
 *   • an engine that returns null → a failure, the rest flow;
 *   • null/blank slots in an otherwise legal output → dropped, counted;
 *   • more than MAX_PER_ENGINE candidates → truncated (shape, not failure);
 *   • run() itself never throws and never returns null — the strip never starves,
 *     never breaks, whatever the engines do.
 *
 * Registration is the strict boundary (the NQF.read/Predictor discipline):
 * a null engine, a blank id or a duplicate id is REFUSED with the previous
 * registry untouched — never a half-built registry.
 */
object Engines {

    /** Output shape: no engine floods the strip — anything beyond this is dropped. */
    const val MAX_PER_ENGINE = 8

    private val NONE = emptyArray<Engine>()
    private val NONE_CAND = emptyArray<Engine.Cand>()
    @Volatile private var list: Array<Engine> = NONE
    private val failureCount = AtomicLong()

    /**
     * Strict registration: null engine / blank id / duplicate id refused with
     * the registry untouched. An empty call clears the registry (the harness
     * and the drills use this to reset). Synchronized: registration is rare,
     * run() is hot — run() reads the volatile array lock-free.
     */
    @Synchronized
    @JvmStatic
    fun set(vararg engines: Engine?) {
        // Java callers may pass a null vararg array (the harness resets with it):
        // a null call clears the registry, exactly like the Java vararg semantics.
        val arr: Array<out Engine?>? = engines
        if (arr == null) {
            list = NONE
            return
        }
        val ids = HashSet<String>()
        // build the immutable-by-convention registry only AFTER full validation:
        // any refusal below throws before the volatile swap (never a half registry)
        val next = Array(arr.size) { i ->
            val e = arr[i]
            if (e == null) throw IllegalArgumentException("engine.contract: null engine refused")
            val id = e.id()
            if (id == null || id.trim().isEmpty()) throw IllegalArgumentException("engine.contract: blank id refused")
            if (!ids.add(id)) throw IllegalArgumentException("engine.contract: duplicate id refused")
            e
        }
        list = next
    }

    /** Registered engine ids in registration order (a defensive copy — diagnostics only). */
    @JvmStatic
    fun ids(): Array<String> {
        val es = list
        return Array(es.size) { es[it].id() }
    }

    /** Contained failures since process start — a count only, never text (privacy law). */
    @JvmStatic
    fun failures(): Long = failureCount.get()

    /**
     * The ONE call site: merged candidates, best first (registration order,
     * each engine best-first), deduped across engines (first source wins),
     * capped at limit. Never throws, never returns null, never emits null or
     * blank text, never more than limit items.
     */
    @JvmStatic
    fun run(ctx: Engine.Ctx?, limit: Int): Array<Engine.Cand> {
        if (limit <= 0) return NONE_CAND
        val c = ctx ?: Engine.Ctx(null, null, null)
        val out = ArrayList<Engine.Cand>()
        val seen = HashSet<String>()
        for (e in list) {
            val r: Array<String>? = try {
                e.run(c)
            } catch (t: Throwable) {
                failureCount.incrementAndGet()
                continue
            }
            if (r == null) {
                failureCount.incrementAndGet()
                continue
            }
            val n = Math.min(r.size, MAX_PER_ENGINE)
            for (i in 0 until n) {
                var s = r[i]
                if (s == null || s.trim().isEmpty()) {
                    failureCount.incrementAndGet()
                    continue
                }
                s = s.trim()
                if (!seen.add(s)) continue   // dedupe: first source wins
                out.add(Engine.Cand(s, e.id()))
                if (out.size >= limit) return out.toTypedArray()
            }
        }
        return out.toTypedArray()
    }
}
