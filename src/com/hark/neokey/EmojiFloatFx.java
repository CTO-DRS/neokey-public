package com.hark.neokey;

import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.ArrayList;

/**
 * W125 «الإيموجي الطائر»: the tapped emoji floats up off its key on a vivid disc,
 * drifts a touch, fades — pure drawing over the keys; typing never waits for it.
 */
final class EmojiFloatFx {
    private static final class F { String emoji; float x, y, size; long t0; int seed; }

    private final ArrayList<F> live = new ArrayList<>();
    private final Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int seq;

    void spawn(String emoji, float x, float y, float size, long now) {
        if (emoji == null || emoji.isEmpty()) return;
        if (live.size() >= 8) live.remove(0);
        F f = new F();
        f.emoji = emoji; f.x = x; f.y = y; f.size = size; f.t0 = now; f.seed = ++seq;
        live.add(f);
    }

    boolean busy() { return !live.isEmpty(); }

    /** Draws the live floats; returns true while any is still running. */
    boolean draw(Canvas c, long now, float dp, float topInset) {
        for (int i = live.size() - 1; i >= 0; i--) {
            F f = live.get(i);
            long t = now - f.t0;
            if (t >= Motion.EFLOAT_MS) { live.remove(i); continue; }
            float rise = Motion.floatRise(t);
            float alpha = Motion.floatAlpha(t);
            float scale = Motion.floatScale(t);
            float x = f.x + (float) Math.sin((f.seed % 5) * 1.7f) * 8 * dp * rise;
            float y = Motion.floatClampY(f.y - rise * Motion.EFLOAT_DP * dp, topInset, f.size * 0.72f * scale);
            disc.setColor(Motion.floatDisc(f.seed));
            disc.setAlpha((int) (0xE6 * alpha));
            c.drawCircle(x, y, f.size * 0.72f * scale, disc);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(f.size * 0.62f * scale);
            text.setAlpha((int) (255 * alpha));
            c.drawText(f.emoji, x, y + f.size * 0.22f * scale, text);
        }
        return !live.isEmpty();
    }
}
