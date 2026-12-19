package com.hark.neokey;

/**
 * W134 «القوائم والفواصل»: selected-text list tools and smart separators — pure
 * logic, previewed and applied by the service through its reversible replaceText.
 *
 * Contract (pinned in TextListTest):
 *   - Everything is line-based on the given text only; blank lines make any op
 *     ineligible (null), and an op that would change nothing returns null so the
 *     service can say so instead of pretending.
 *   - Sort is a stable, deterministic Unicode order; numbering is Arabic-Indic
 *     «١. »; strip removes the markers NUMBER writes plus «- » and «• ».
 *   - joinLines joins with the caller's separator and never invents content.
 */
final class TextList {

    private TextList() { }

    enum Op { SORT, NUMBER, STRIP }

    private static final String[] MARK_PREFIXES = {"• ", "- "};

    /** Two or more non-blank lines: the minimum any list op needs. */
    static boolean eligible(String text) {
        return lines(text) != null;
    }

    private static String[] lines(String text) {
        if (text == null) return null;
        String[] ls = text.trim().split("\\n", -1);
        if (ls.length < 2) return null;
        for (String l : ls) if (l.trim().isEmpty()) return null;
        return ls;
    }

    /** The transformed text, or null when ineligible or already in the target shape. */
    static String apply(String text, Op op) {
        String[] ls = lines(text);
        if (ls == null) return null;
        switch (op) {
            case SORT: {
                String[] sorted = ls.clone();
                java.util.Arrays.sort(sorted);   // stable, deterministic Unicode order
                if (java.util.Arrays.equals(sorted, ls)) return null;
                return String.join("\n", sorted);
            }
            case NUMBER: {
                for (String l : ls) if (markOf(l) != null) return null;   // already marked: strip first
                StringBuilder b = new StringBuilder();
                for (int i = 0; i < ls.length; i++) b.append(arabicNum(i + 1)).append(". ").append(ls[i]).append(i + 1 < ls.length ? "\n" : "");
                return b.toString();
            }
            case STRIP: {
                StringBuilder b = null;
                for (int i = 0; i < ls.length; i++) {
                    String m = markOf(ls[i]);
                    if (m == null) return null;
                    if (b == null) b = new StringBuilder();
                    b.append(ls[i].substring(m.length())).append(i + 1 < ls.length ? "\n" : "");
                }
                return b == null ? null : b.toString();
            }
        }
        return null;
    }

    /** Lines joined with sep, or null when ineligible. */
    static String joinLines(String text, String sep) {
        String[] ls = lines(text);
        if (ls == null || sep == null) return null;
        return String.join(sep, ls);
    }

    /** A capped single-value preview of the output for the confirm dialog. */
    static String previewOf(String out) {
        if (out == null) return "";
        String t = out.length() <= 120 ? out : out.substring(0, 119) + "…";
        return t;
    }

    private static String markOf(String l) {
        String t = l;
        if (t.length() > 2 && t.charAt(1) == '.' && t.charAt(2) == ' ' && isDigit(t.charAt(0))) return t.substring(0, 3);
        if (t.length() > 3 && t.charAt(2) == '.' && t.charAt(3) == ' ' && isDigit(t.charAt(0)) && isDigit(t.charAt(1))) return t.substring(0, 4);
        for (String m : MARK_PREFIXES) if (t.startsWith(m)) return m;
        return null;
    }

    private static boolean isDigit(char c) {
        return (c >= '0' && c <= '9') || (c >= '٠' && c <= '٩');
    }

    static String arabicNum(int n) {
        StringBuilder b = new StringBuilder();
        for (char c : String.valueOf(n).toCharArray()) b.append((char) ('٠' + (c - '0')));
        return b.toString();
    }
}
