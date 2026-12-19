package com.hark.neokey;

/** W127 glide-gather and space-ripple timing contract: pure Motion math pinned as the draw path uses it. */
public class GestureFxTest {
    static int pass, fail;
    static void check(String n, boolean ok) { if (ok) { pass++; System.out.println("PASS " + n); } else { fail++; System.out.println("FAIL " + n); } }

    public static void main(String[] a) {
        check("gather starts at 0", Motion.gatherT(0) == 0f && Motion.gatherT(-5) == 0f);
        check("gather ends at 1 and stays", Motion.gatherT(Motion.GATHER_MS) == 1f && Motion.gatherT(Motion.GATHER_MS + 900) == 1f);
        boolean mono = true, range = true;
        for (long t = 1; t <= Motion.GATHER_MS; t++) {
            float p = Motion.gatherT(t);
            if (p < Motion.gatherT(t - 1)) mono = false;
            if (p < 0f || p > 1f) range = false;
        }
        check("gather monotonic", mono);
        check("gather stays within 0..1 (dots never overshoot the target)", range);
        check("gather midpoint is half", Math.abs(Motion.gatherT(Motion.GATHER_MS / 2) - 0.5f) < 0.02f);
        check("gather alpha full early, zero at end", Motion.gatherAlpha(0) == 1f && Motion.gatherAlpha(Motion.GATHER_MS / 2) == 1f && Motion.gatherAlpha(Motion.GATHER_MS) == 0f);
        boolean inBox = true;
        float[] xs = {10, 200, 80}, ys = {40, 5, 90};
        for (int i = 0; i < 3; i++) for (long t = 0; t <= Motion.GATHER_MS; t += 5) {
            float p = Motion.gatherT(t), x = Motion.gatherLerp(xs[i], 150, p), y = Motion.gatherLerp(ys[i], 60, p);
            if (x < 10 || x > 200 || y < 5 || y > 90) inBox = false;
        }
        check("gathering dots stay inside the trail+target bounding box", inBox);
        check("lerp endpoints", Motion.gatherLerp(3f, 9f, 0f) == 3f && Motion.gatherLerp(3f, 9f, 1f) == 9f);
        check("ripple reach 0 at start, 1 at end", Motion.rippleReach(0, 0) == 0f && Motion.rippleReach(Motion.RIPPLE_MS, 0) == 1f);
        check("ring 1 trails ring 0", Motion.rippleReach(150, 1) < Motion.rippleReach(150, 0));
        check("ring 1 not started before 90ms", Motion.rippleAlpha(90, 1) == 0f && Motion.rippleAlpha(91, 1) > 0f);
        boolean al = true;
        for (long t = -10; t < Motion.RIPPLE_MS + 200; t++) for (int r = 0; r < 2; r++) {
            float v = Motion.rippleAlpha(t, r);
            if (v < 0f || v > 0.55f) al = false;
        }
        check("ripple alpha always within 0..0.55 (soft)", al);
        check("ripple alpha dies at ring end", Motion.rippleAlpha(Motion.RIPPLE_MS, 0) == 0f && Motion.rippleAlpha(Motion.RIPPLE_MS + 90, 1) == 0f);
        check("ripple done only after both rings", !Motion.rippleDone(Motion.RIPPLE_MS) && Motion.rippleDone(Motion.RIPPLE_MS + 90));
        check("effects short (<0.5s)", Motion.GATHER_MS < 500 && Motion.RIPPLE_MS + 90 < 600);
        System.out.println("RESULT " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
