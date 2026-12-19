package com.hark.neokey;

public final class SelectionStatsTest {
    private static int pass;
    private static void ok(boolean b, String msg) { if (!b) throw new AssertionError(msg); pass++; }
    public static void main(String[] args) {
        SelectionStats s = SelectionStats.count("مرحبا، بالعالم!\nHello ١٢٣");
        ok(s.words == 4 && s.readingSeconds == 2 && s.codePoints == 25, "mixed script, punctuation and estimate");
        s = SelectionStats.count("كِتَابٌ 😀");
        ok(s.codePoints == 9 && s.words == 1, "marks and supplementary emoji counted by code point");
        s = SelectionStats.count("don't John’s سطر\r\nثانٍ");
        ok(s.words == 4, "attached apostrophes and line breaks");
        s = SelectionStats.count("😀!");
        ok(s.words == 0 && s.readingSeconds == 0 && s.codePoints == 2, "symbol-only selection");
        ok(SelectionStats.count("\u200f \u00a0\r\n") == null, "blank selection not reported");
        ok(SelectionStats.count("\uD83D") == null, "malformed Unicode not counted");
        ok(SelectionStats.count(null) == null && SelectionStats.count("") == null, "no selection");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 4_000; i++) b.append("ك ");
        s = SelectionStats.count(b);
        ok(s.words == 4000 && s.readingSeconds == 1200 && s.codePoints == 8000, "bounded worst case");
        ok(SelectionStats.count(b.append('ك')) == null, "oversized selection refused rather than truncated");
        System.out.println("SelectionStatsTest: " + pass + " passed, 0 failed");
    }
}
