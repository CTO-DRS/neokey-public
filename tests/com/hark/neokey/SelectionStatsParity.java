package com.hark.neokey;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Exact UTF-8 parity for the W174 Java implementation at 1a24366. */
public final class SelectionStatsParity {
    public static void main(String[] args) throws Exception {
        String[] parts = {"", " ", "\u00a0", "\u200f", "\u200d", "Hello", "العَرَبِيَّة", "١٢٣", "2026",
                "don't", "John’s", "’", "'", "-", "—", "\u0301", "\u0651", "😀", "𝄞", "\uD83D",
                "\uDC00", "\n", "\r\n", "\t", "!", "مَ", "كَ", "界", " َا", "\u2028"};
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        int count = 0;
        update(digest, ++count, null);
        for (String a : parts) for (String b : parts) for (String c : parts) {
            update(digest, ++count, new StringBuilder().append(a).append(b).append(c));
        }
        for (int n : new int[]{7999, 8000, 8001}) update(digest, ++count, "ك".repeat(n));
        String actual = HexFormat.of().formatHex(digest.digest());
        if (count != 27004 || !"bda78cab3a259f70b3d096fcc9d9fe4cdc96f901064302f382b45157325820f5".equals(actual))
            throw new AssertionError("selection stats parity: " + count + " cases, SHA-256 " + actual);
        System.out.println("SelectionStatsParity: " + count + " passed, 0 failed");
    }

    private static void update(MessageDigest digest, int number, CharSequence input) {
        SelectionStats value = SelectionStats.count(input);
        String tuple = value == null ? "null" : value.codePoints + "/" + value.words + "/" + value.readingSeconds;
        digest.update((number + "\t" + tuple + "\n").getBytes(StandardCharsets.UTF_8));
    }
}
