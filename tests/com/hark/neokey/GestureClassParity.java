package com.hark.neokey;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Compares complete classification and action tuples to the W174 Java reference at eefc610. */
public final class GestureClassParity {
    public static void main(String[] args) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        float[] coords = {Float.NaN, Float.NEGATIVE_INFINITY, -60f, -28f, -18.1f, -18f, -17.9f, -0f,
                0f, 17.9f, 18f, 18.1f, 28f, 60f, Float.POSITIVE_INFINITY};
        float[][] sizes = {{36f, 36f, 1f}, {52f, 36f, 1f}, {80f, 106f, 2.75f}, {0f, 0f, 1f}};
        GestureClass.Map[] maps = {GestureClass.Map.defaults(), GestureClass.Map.disabled(),
                new GestureClass.Map(null, "mark", null, "repeat"),
                new GestureClass.Map("previous", null, "alt", null)};
        int n = 0;
        for (int keys : new int[]{0, 1, 2, 9}) for (float dx : coords) for (float dy : coords)
            for (float[] size : sizes) for (GestureClass.Map map : maps) {
                GestureClass.Out out = GestureClass.classify(keys, dx, dy, size[0], size[1], size[2], map);
                String act = GestureClass.action(out, map);
                digest.update(((++n) + "\t" + out.name() + "\t" + act + "\n").getBytes(StandardCharsets.UTF_8));
            }
        String actual = HexFormat.of().formatHex(digest.digest());
        if (n != 14400 || !"3586e7abf3318f5c14ea696d8fb78ec85e66b49afd081d564b49a139ea31044e".equals(actual))
            throw new AssertionError("gesture parity: " + n + " cases, SHA-256 " + actual);
        System.out.println("GestureClassParity: " + n + " passed, 0 failed");
    }
}
