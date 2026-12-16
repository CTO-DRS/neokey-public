package com.hark.neokey

/**
 * Engine — the W55 unified contract for the deep-Arabic language engines
 * (ROADMAP-V2 W55): RootEngine (W56), TashkeelEngine (W57), GrammarNudge (W58)
 * and AdaptEngine (W60) all implement this ONE shape — integration, not fork
 * (law 9). Pure logic, zero android.* — JVM-tested exactly as shipped (the
 * Predictor/Integrity discipline).
 *
 * Converted Java→Kotlin in sprint S1 (migration wave K1, batch 1) — under the
 * golden-equivalence gate (tests/golden/K1.json, ci/equivalence_gate.sh): the
 * JVM-level shape (Engine.Ctx / Engine.Cand fields, `String[] run`, the
 * constructor's null-normalization, equals/hashCode/toString contracts) is
 * preserved for the remaining Java callers (the engines of wave K2 stay Java).
 *
 * The contract's laws:
 *   • ONE input shape: Ctx (prev2/prev1/composing) — no engine invents its own
 *     input; nulls never enter an engine (the Ctx constructor normalizes them).
 *   • SOURCE-LABELED output: every candidate carries the engine's id() — the
 *     W60 badge primitive (dict/net/personal/community/root/tashkeel/…).
 *   • FAIL-CLOSED (the project convention): run() may throw or return any
 *     illegal shape — the dispatcher (Engines) contains it to a counted
 *     failure; a broken engine costs its place, never the keyboard.
 *   • PURE + SYNCHRONOUS: in-memory over assets (law 6: knowledge lives in
 *     assets/, the dex carries thin interpreters) — no I/O, no threads, no
 *     blocking, no network inside run() (NetGate owns the network; law 10).
 *   • PRIVACY: the context is transient — nothing stored, nothing logged,
 *     nothing sent (law 8).
 */
interface Engine {

    /** The source label stamped on every candidate this engine emits. */
    fun id(): String

    /**
     * Candidates for the context, best first; may be empty; never null by
     * convention — null and any illegal shape are contained by the dispatcher,
     * never shipped to the strip.
     */
    fun run(ctx: Ctx): Array<String>?

    /** The unified input context — one shape for every engine, transient by law. */
    class Ctx(prev2: String?, prev1: String?, composing: String?) {
        /** Normalized exactly like the Java constructor: a null never enters an engine. */
        @JvmField val prev2: String = prev2 ?: ""
        @JvmField val prev1: String = prev1 ?: ""
        @JvmField val composing: String = composing ?: ""

        /** Lengths only — the words themselves are never stringified (privacy law). */
        override fun toString(): String =
            "ctx(" + prev2.length + "," + prev1.length + "," + composing.length + ")"
    }

    /** A source-labeled candidate (the W60 badge primitive). */
    class Cand(text: String?, source: String?) {
        @JvmField val text: String = text ?: ""
        @JvmField val source: String = source ?: ""

        override fun equals(other: Any?): Boolean =
            other is Cand && other.text == text && other.source == source

        override fun hashCode(): Int = text.hashCode() * 31 + source.hashCode()

        override fun toString(): String = text + "<-" + source
    }
}
