package com.hark.neokey;

import java.util.Map;
import java.util.HashMap;

/**
 * Engines/Engine contract tests: the W55 ONE dispatcher (fail-closed containment,
 * registration refusals, dedupe, caps) and the Ctx/Cand value shapes had no JVM
 * coverage while every language engine rides them. Fakes only; no assets.
 */
public class EnginesTest {

    static int pass, fail;

    static void check(String name, boolean ok) {
        if (ok) { pass++; System.out.println("PASS " + name); }
        else { fail++; System.out.println("FAIL " + name); }
    }

    static boolean eq(Object a, Object b) { return a == null ? b == null : a.equals(b); }

    /** A scripted fake: id + the exact output array (may throw/return null per script). */
    static final class Fake implements Engine {
        final String id; final String[] out; final boolean boom;
        Engine.Ctx seen;
        Fake(String id, String[] out) { this(id, out, false); }
        Fake(String id, String[] out, boolean boom) { this.id = id; this.out = out; this.boom = boom; }
        public String id() { return id; }
        public String[] run(Engine.Ctx ctx) { seen = ctx; if (boom) throw new RuntimeException("scripted"); return out; }
    }

    static boolean refused(Runnable r) {
        try { r.run(); return false; }
        catch (IllegalArgumentException e) { return true; }
    }

    public static void main(String[] args) {
        run();
        System.out.println("RESULT " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    static void run() {
        System.out.println("== Engine value shapes ==");
        Engine.Ctx c = new Engine.Ctx(null, "ب", null);
        check("ctx nulls normalize to empty", c.prev2.isEmpty() && c.composing.isEmpty() && c.prev1.equals("ب"));
        check("ctx toString carries lengths only", eq(c.toString(), "ctx(0,1,0)"));
        Engine.Ctx secret = new Engine.Ctx("كلمة", "سرية", "ت");
        check("ctx toString never leaks the words", !secret.toString().contains("كلمة") && !secret.toString().contains("سرية"));
        Engine.Cand a = new Engine.Cand("x", "src"), b = new Engine.Cand("x", "src"), d = new Engine.Cand("x", "other");
        check("cand equality is text+source", a.equals(b) && !a.equals(d) && a.hashCode() == b.hashCode());
        check("cand nulls normalize", new Engine.Cand(null, null).text.isEmpty() && new Engine.Cand(null, null).source.isEmpty());

        System.out.println("== Engines.set registration ==");
        check("null engine refused", refused(() -> Engines.set(new Fake("ok", new String[0]), null)));
        check("blank id refused", refused(() -> Engines.set(new Fake("  ", new String[0]))));
        check("duplicate id refused", refused(() -> Engines.set(new Fake("d", new String[0]), new Fake("d", new String[0]))));
        check("registry untouched after refusal", Engines.ids().length == 0);
        Fake first = new Fake("one", new String[]{"a"}), second = new Fake("two", new String[]{"b"});
        Engines.set(first, second);
        check("ids in registration order", java.util.Arrays.equals(Engines.ids(), new String[]{"one", "two"}));
        Engines.set();
        check("empty set clears the registry", Engines.ids().length == 0);

        System.out.println("== Engines.run containment ==");
        check("non-positive limit yields empty, never null", Engines.run(new Engine.Ctx(null, null, null), 0).length == 0);
        check("empty registry yields empty, never null", Engines.run(null, 4).length == 0);
        long f0 = Engines.failures();
        Fake bad = new Fake("bad", null, true), nullOut = new Fake("nil", null), good = new Fake("good", new String[]{"g"});
        Engines.set(bad, nullOut, good);
        Engine.Cand[] r = Engines.run(new Engine.Ctx(null, "p", "c"), 4);
        check("throwing and null engines contained, the rest flow", r.length == 1 && r[0].text.equals("g") && r[0].source.equals("good"));
        check("throw and null each count one failure", Engines.failures() - f0 == 2);
        check("ctx reaches the engine normalized", good.seen != null && good.seen.prev1.equals("p") && good.seen.prev2.isEmpty());

        System.out.println("== Engines.run output hygiene ==");
        f0 = Engines.failures();
        Fake messy = new Fake("m", new String[]{"  pad  ", "", null, "keep"});
        Engines.set(messy);
        r = Engines.run(new Engine.Ctx(null, null, null), 8);
        check("slots trim, blanks and nulls drop", r.length == 2 && r[0].text.equals("pad") && r[1].text.equals("keep"));
        check("dropped slots count as failures", Engines.failures() - f0 == 2);
        f0 = Engines.failures();
        Fake flood = new Fake("f", new String[]{"1", "2", "3", "4", "5", "6", "7", "8", "9", "10"});
        Engines.set(flood);
        r = Engines.run(new Engine.Ctx(null, null, null), 20);
        check("per-engine cap truncates at MAX_PER_ENGINE", r.length == Engines.MAX_PER_ENGINE);
        check("truncation is shape, not failure", Engines.failures() - f0 == 0);
        Fake e1 = new Fake("e1", new String[]{"same", "only1"}), e2 = new Fake("e2", new String[]{"same", "only2"});
        Engines.set(e1, e2);
        r = Engines.run(new Engine.Ctx(null, null, null), 8);
        check("dedupe across engines: first source wins", r.length == 3 && r[0].source.equals("e1") && r[2].source.equals("e2"));
        Engines.set(e1, e2);
        r = Engines.run(new Engine.Ctx(null, null, null), 2);
        check("limit caps the merged output", r.length == 2);
        Engines.set();
    }
}
