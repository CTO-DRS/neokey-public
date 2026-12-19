package com.hark.neokey;

/**
 * W131 «كررها» ✨: after the same emoji, letter, mark or symbol is committed four
 * times in a row, a popup offers TOTAL counts (12 means twelve in all, never
 * twelve extra). The logic here is pure JVM; the service owns the dialog and
 * the editor guards.
 *
 * Contract (pinned in RepeatOfferTest):
 *   - A unit is exactly one grapheme cluster (BreakIterator): a ZWJ emoji, a
 *     flag, a skin-tone emoji, an Arabic letter, or a harakah each count as one;
 *     no unit is ever split, and whitespace or multi-cluster text never triggers.
 *   - Offered totals are totals: applying N after a run of k APPENDS N - k
 *     copies, and only when the editor tail verifiably still ends with those k
 *     copies (endsWithRun). On any mismatch the apply is null — no replacement,
 *     no partial action, on uncertainty nothing happens.
 *   - Totals are fixed and capped (MAX_TOTAL) so a runaway count can't flood a field.
 */
final class RepeatOffer {

    private RepeatOffer() { }

    /** The run length that raises the offer. */
    static final int TRIGGER = 4;
    /** The offered TOTAL counts. */
    static final int[] TOTALS = {8, 12, 20};
    /** Hard ceiling for any total. */
    static final int MAX_TOTAL = 20;

    /** True when s is a single grapheme cluster with no whitespace — a repeatable unit. */
    static boolean isUnit(String s) {
        if (s == null || s.isEmpty() || s.length() > 24) return false;
        for (int i = 0; i < s.length(); i++) if (Character.isWhitespace(s.charAt(i))) return false;
        java.text.BreakIterator bi = java.text.BreakIterator.getCharacterInstance(java.util.Locale.ROOT);
        bi.setText(s);
        return bi.first() == 0 && bi.next() == s.length();
    }

    /** W136: a repeatable word unit — one word plus its trailing space; the word itself holds no whitespace. */
    static boolean isWordUnit(String s) {
        if (s == null || s.length() < 2 || s.length() > 25 || !s.endsWith(" ")) return false;
        String w = s.substring(0, s.length() - 1);
        if (w.isEmpty()) return false;
        for (int i = 0; i < w.length(); i++) if (isSpace(w.charAt(i))) return false;
        return true;
    }

    static final int MAX_TAIL = 25 * (TRIGGER + 1) + 1;

    /** Detect the fourth copy at the actual committed tail, without buffering a word or reading the whole field. */
    static String offerUnit(CharSequence tail, String committed, boolean startsAtFieldStart) {
        if (tail == null || committed == null) return null;
        boolean word = " ".equals(committed);
        String unit = committed;
        if (word) {
            if (tail.length() < 2 || tail.charAt(tail.length() - 1) != ' ') return null;
            int start = tail.length() - 1;
            while (start > 0 && !isSpace(tail.charAt(start - 1))) start--;
            if (tail.length() - start > 25) return null;
            unit = tail.subSequence(start, tail.length()).toString();
            if (!isWordUnit(unit)) return null;
        } else if (!isUnit(unit)) return null;
        if (!endsWithRun(tail, unit, TRIGGER) || endsWithRun(tail, unit, TRIGGER + 1)) return null;
        int start = tail.length() - unit.length() * TRIGGER;
        if (word && (start == 0 ? !startsAtFieldStart : !isSpace(tail.charAt(start - 1)))) return null;
        return unit;
    }

    private static boolean isSpace(char c) {
        return Character.isWhitespace(c) || Character.isSpaceChar(c);
    }

    /** True when the editor tail before the cursor is exactly run copies of unit. */
    static boolean endsWithRun(CharSequence before, String unit, int run) {
        if (before == null || unit == null || unit.isEmpty() || run <= 0) return false;
        int need = unit.length() * run;
        if (before.length() < need) return false;
        int off = before.length() - need;
        for (int r = 0; r < run; r++)
            for (int i = 0; i < unit.length(); i++)
                if (before.charAt(off + r * unit.length() + i) != unit.charAt(i)) return false;
        return true;
    }

    /** Hard ceiling for the appended text, in chars (separator included). */
    static final int MAX_APPEND_CHARS = 400;

    /** The text to append so the field holds total copies in all, or null when the offer can't apply. */
    static String appendFor(String unit, int run, int total) {
        return appendFor(unit, run, total, "");
    }

    /** The text to append so the field holds total copies in all, copies joined by separator — and the first
     *  appended copy separated from the existing run. null when the offer can't apply or the append is too large. */
    static String appendFor(String unit, int run, int total, String separator) {
        if (unit == null || unit.isEmpty() || run < TRIGGER || total <= run || total > MAX_TOTAL) return null;
        String sep = separator == null ? "" : separator;
        int n = total - run;
        if ((long) n * (unit.length() + sep.length()) > MAX_APPEND_CHARS) return null;
        StringBuilder b = new StringBuilder(n * (unit.length() + sep.length()));
        for (int i = 0; i < n; i++) {
            if (i > 0 || !sep.isEmpty()) b.append(sep);
            b.append(unit);
        }
        return b.toString();
    }

    /** A short display of what applying would add: up to three copies, then the total — or null when it can't apply. */
    static String previewFor(String unit, int run, int total, String separator) {
        String add = appendFor(unit, run, total, separator);
        if (add == null) return null;
        String sep = separator == null ? "" : separator;
        int n = total - run;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.min(3, n); i++) { if (i > 0) b.append(sep); b.append(unit); }
        if (n > 3) b.append(sep).append('…');
        return b.append(" (").append(total).append(')').toString();
    }
}
