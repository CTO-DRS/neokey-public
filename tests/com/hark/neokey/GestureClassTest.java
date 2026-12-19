package com.hark.neokey;

import java.util.ArrayList;
import java.util.List;

/**
 * W132 «طبقات الكتابة» battery: glide-vs-swipe arbitration, thresholds, axis
 * dominance, per-language mapping, per-direction disable, and the ambiguity rule.
 */
public final class GestureClassTest {
    private static int passed = 0, failed = 0;
    private static final List<String> failures = new ArrayList<>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else { failed++; failures.add(name); }
    }

    private static void eq(String name, Object want, Object got) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (ok) passed++;
        else { failed++; failures.add(name + " — want <" + want + "> got <" + got + ">"); }
    }

    public static void main(String[] args) {
        GestureClass.Map def = GestureClass.Map.defaults();
        float keyW = 100, keyH = 120, dp = 2;   // thresholds: x = 50px, y = 60px

        // ---------- glide wins on a second letter key ----------
        eq("two letters is glide", GestureClass.Out.GLIDE, GestureClass.classify(2, 0, -200, keyW, keyH, dp, def));
        eq("glide beats strong vertical", GestureClass.Out.GLIDE, GestureClass.classify(3, 10, -300, keyW, keyH, dp, def));

        // ---------- a plain tap ----------
        eq("no movement is tap", GestureClass.Out.TAP, GestureClass.classify(1, 3, 4, keyW, keyH, dp, def));
        eq("under threshold is tap", GestureClass.Out.TAP, GestureClass.classify(1, 40, 30, keyW, keyH, dp, def));

        // ---------- directional swipes on a single key ----------
        eq("up swipe", GestureClass.Out.SWIPE_UP, GestureClass.classify(1, 0, -80, keyW, keyH, dp, def));
        eq("down swipe", GestureClass.Out.SWIPE_DOWN, GestureClass.classify(1, 0, 80, keyW, keyH, dp, def));
        eq("right swipe", GestureClass.Out.SWIPE_RIGHT, GestureClass.classify(1, 60, 0, keyW, keyH, dp, def));
        eq("left swipe", GestureClass.Out.SWIPE_LEFT, GestureClass.classify(1, -60, 0, keyW, keyH, dp, def));
        eq("up with slight drift", GestureClass.Out.SWIPE_UP, GestureClass.classify(1, 40, -100, keyW, keyH, dp, def));

        // ---------- dominance: an ambiguous diagonal is NONE, never a guess ----------
        eq("45-degree is ambiguous", GestureClass.Out.NONE, GestureClass.classify(1, 80, 80, keyW, keyH, dp, def));
        eq("ratio 1.39 under dominance", GestureClass.Out.NONE, GestureClass.classify(1, 55.6f, -77.3f, keyW, keyH, dp, def));
        eq("ratio just over dominance fires", GestureClass.Out.SWIPE_UP, GestureClass.classify(1, 55.4f, -78f, keyW, keyH, dp, def));

        // ---------- thresholds ride the key's own extent ----------
        eq("short vertical under half height is tap", GestureClass.Out.TAP, GestureClass.classify(1, 0, -50, keyW, keyH, dp, def));
        eq("half height fires", GestureClass.Out.SWIPE_UP, GestureClass.classify(1, 0, -61, keyW, keyH, dp, def));
        eq("MIN_DP floor on a tiny key", GestureClass.Out.TAP, GestureClass.classify(1, 0, -30, 40, 40, dp, def));
        eq("MIN_DP floor reached", GestureClass.Out.SWIPE_UP, GestureClass.classify(1, 0, -37, 40, 40, dp, def));

        // ---------- the mapping is data: per-language and per-direction disable ----------
        eq("up resolves alt", GestureClass.ACT_ALT, GestureClass.action(GestureClass.Out.SWIPE_UP, def));
        eq("down resolves mark", GestureClass.ACT_MARK, GestureClass.action(GestureClass.Out.SWIPE_DOWN, def));
        eq("right resolves repeat", GestureClass.ACT_REPEAT, GestureClass.action(GestureClass.Out.SWIPE_RIGHT, def));
        eq("left resolves previous", GestureClass.ACT_PREVIOUS, GestureClass.action(GestureClass.Out.SWIPE_LEFT, def));
        GestureClass.Map noLeft = new GestureClass.Map(GestureClass.ACT_ALT, GestureClass.ACT_MARK, null, GestureClass.ACT_REPEAT);
        eq("disabled direction is NONE", GestureClass.Out.NONE, GestureClass.classify(1, -60, 0, keyW, keyH, dp, noLeft));
        eq("other directions unaffected", GestureClass.Out.SWIPE_RIGHT, GestureClass.classify(1, 60, 0, keyW, keyH, dp, noLeft));
        GestureClass.Map custom = new GestureClass.Map(GestureClass.ACT_MARK, null, null, null);
        eq("a remapped up fires", GestureClass.Out.SWIPE_UP, GestureClass.classify(1, 0, -80, keyW, keyH, dp, custom));
        eq("a cleared direction is NONE", GestureClass.Out.NONE, GestureClass.classify(1, 60, 0, keyW, keyH, dp, custom));
        eq("action of NONE is null", null, GestureClass.action(GestureClass.Out.NONE, def));
        GestureClass.Map off = GestureClass.Map.disabled();
        eq("disabled map swallows up", GestureClass.Out.NONE, GestureClass.classify(1, 0, -80, keyW, keyH, dp, off));
        eq("disabled map swallows down", GestureClass.Out.NONE, GestureClass.classify(1, 0, 80, keyW, keyH, dp, off));
        eq("disabled map keeps taps taps", GestureClass.Out.TAP, GestureClass.classify(1, 3, 4, keyW, keyH, dp, off));
        eq("action of TAP is null", null, GestureClass.action(GestureClass.Out.TAP, def));

        System.out.println("GestureClassTest: " + passed + " passed, " + failed + " failed");
        if (!failures.isEmpty()) for (String f : failures) System.out.println("  FAIL: " + f);
        if (failed > 0) System.exit(1);
    }
}
