package com.hark.neokey;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/**
 * W127 gesture effects, drawing only (never touch input, layout or the text):
 *  - glide gather: when a glide ends, the trail's dots flow into the last letter;
 *  - space ripple: a tap on the space bar sends two soft rings across the bar.
 * Both are spawned only when the keyboard's master motion switch is on.
 */
final class GestureFx {
    static final int MAXP = 24;
    private final float[] gx = new float[MAXP], gy = new float[MAXP];
    private int gn;
    private float tx, ty;
    private long gt0 = -1;

    private final RectF bar = new RectF();
    private float rx;
    private long rt0 = -1;

    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** Samples up to MAXP points evenly from the raw trail (xs/ys, n points). */
    void spawnGather(float[] xs, float[] ys, int n, float targetX, float targetY, long now) {
        if (n < 2) return;
        int m = Math.min(n, MAXP);
        for (int i = 0; i < m; i++) {
            int s = m == 1 ? 0 : (int) ((long) i * (n - 1) / (m - 1));
            gx[i] = xs[s]; gy[i] = ys[s];
        }
        gn = m; tx = targetX; ty = targetY; gt0 = now;
    }

    void spawnRipple(RectF key, float x, long now) {
        bar.set(key); rx = Math.max(key.left, Math.min(key.right, x)); rt0 = now;
    }

    boolean busy() { return gt0 >= 0 || rt0 >= 0; }

    /** accent = theme color; returns true while any effect is still running. */
    boolean draw(Canvas c, long now, float dp, int accent) {
        if (gt0 >= 0) {
            long t = now - gt0;
            if (t >= Motion.GATHER_MS) gt0 = -1;
            else {
                float p = Motion.gatherT(t), a = Motion.gatherAlpha(t);
                dot.setColor(accent);
                for (int i = 0; i < gn; i++) {
                    float f = (i + 1f) / gn;   // later dots (nearer the end) are bigger
                    dot.setAlpha((int) (0xD0 * a * (0.4f + 0.6f * f)));
                    c.drawCircle(Motion.gatherLerp(gx[i], tx, p), Motion.gatherLerp(gy[i], ty, p),
                            (1.5f + 2.5f * f) * dp * (1f - 0.5f * p), dot);
                }
                dot.setAlpha((int) (0x60 * a * p));
                c.drawCircle(tx, ty, 10 * dp * p, dot);
            }
        }
        if (rt0 >= 0) {
            long t = now - rt0;
            if (Motion.rippleDone(t)) rt0 = -1;
            else {
                int sv = c.save();
                c.clipRect(bar);
                ring.setStyle(Paint.Style.STROKE);
                ring.setStrokeWidth(2f * dp);
                ring.setColor(accent);
                float cy = bar.centerY(), hh = bar.height() * 0.5f;
                float reachL = rx - bar.left, reachR = bar.right - rx;
                float full = Math.max(reachL, reachR);
                for (int r = 0; r < 2; r++) {
                    float al = Motion.rippleAlpha(t, r);
                    if (al <= 0f) continue;
                    float w = Motion.rippleReach(t, r) * full;
                    ring.setAlpha((int) (255 * al));
                    c.drawOval(new RectF(rx - w, cy - hh * (0.35f + 0.65f * w / full), rx + w, cy + hh * (0.35f + 0.65f * w / full)), ring);
                }
                c.restoreToCount(sv);
            }
        }
        return busy();
    }

    void clear() { gt0 = -1; rt0 = -1; }
}
