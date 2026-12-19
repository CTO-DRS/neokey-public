package com.hark.neokey;

/**
 * W125 emoji float timing contract: the rise, fade, pop and disc color the tapped
 * emoji rides on. Pure Motion math pinned exactly as the draw path uses it; the
 * effect is drawing-only and never blocks typing (structural, KeyboardView draws
 * it after the keys with no input path).
 */
public class FloatFxTest {

    static int pass, fail;

    static void check(String name, boolean ok) {
        if (ok) { pass++; System.out.println("PASS " + name); }
        else { fail++; System.out.println("FAIL " + name); }
    }

    public static void main(String[] args) {
        run();
        System.out.println("RESULT " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    static void run() {
        System.out.println("== float rise ==");
        check("rise starts at the key", Motion.floatRise(0) == 0f);
        check("rise finishes within the effect", Motion.floatRise(Motion.EFLOAT_MS) == 1f && Motion.floatRise(Motion.EFLOAT_MS + 500) == 1f);
        boolean mono = true;
        for (long t = 1; t < Motion.EFLOAT_MS; t++) if (Motion.floatRise(t) < Motion.floatRise(t - 1)) mono = false;
        check("rise is monotonic", mono);
        check("rise eases out (ahead of linear at halfway)", Motion.floatRise(Motion.EFLOAT_MS / 2) > 0.5f);
        check("rise distance is bounded", Motion.EFLOAT_DP > 0 && Motion.EFLOAT_DP <= 200);

        System.out.println("== float alpha ==");
        check("full alpha at birth", Motion.floatAlpha(0) == 1f);
        check("still full at 55%", Motion.floatAlpha((long) (Motion.EFLOAT_MS * 0.54)) == 1f);
        check("gone at the end", Motion.floatAlpha(Motion.EFLOAT_MS) == 0f && Motion.floatAlpha(Motion.EFLOAT_MS + 500) == 0f);
        float mid = Motion.floatAlpha((long) (Motion.EFLOAT_MS * 0.775f));
        check("fading mid-way out", mid > 0.3f && mid < 0.7f);

        System.out.println("== float scale ==");
        check("starts small", Motion.floatScale(0) == 0.6f);
        check("settles at the pop target", Motion.floatScale((long) (Motion.EFLOAT_MS * 0.3f)) == 1.12f && Motion.floatScale(Motion.EFLOAT_MS) == 1.12f);
        boolean overshoot = false, bounded = true;
        for (long t = 0; t <= Motion.EFLOAT_MS * 0.3f; t += 10) {
            float s = Motion.floatScale(t);
            if (s > 1.12f) overshoot = true;
            if (s < 0.6f || s > 1.25f) bounded = false;
        }
        check("spring overshoots during the pop", overshoot);
        check("scale stays in a sane band", bounded);

        System.out.println("== disc palette ==");
        check("same seed, same disc", Motion.floatDisc(7) == Motion.floatDisc(7));
        check("negative seeds wrap safely", Motion.floatDisc(-1) == Motion.floatDisc(6));
        boolean varied = Motion.floatDisc(1) != Motion.floatDisc(2) && Motion.floatDisc(2) != Motion.floatDisc(3);
        check("consecutive spawns get varied discs", varied);
        check("palette is opaque rgb", (Motion.floatDisc(4) & 0xFF000000) == 0);

        System.out.println("== top-edge clamp ==");
        check("clear of the inset: position untouched", Motion.floatClampY(500f, 48f, 60f) == 500f);
        check("disc pinned fully below the inset", Motion.floatClampY(20f, 48f, 60f) == 108f);
        check("edge case: exactly at the bound stays", Motion.floatClampY(108f, 48f, 60f) == 108f);
    }
}
