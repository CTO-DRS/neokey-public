package com.hark.neokey;

import java.util.ArrayList;
import java.util.List;

/**
 * W137 «الأوامر السريعة»: the personal quick-command store — a trigger word maps to
 * an expansion the user saved. Pure JVM; the service owns dialogs and editor guards.
 *
 * Storage: one command per line, "trigger=text" — neither side holds a newline and the
 * trigger holds no whitespace or '='. The list is capped; adding past the cap drops the
 * oldest. Adding an existing trigger replaces its text in place.
 */
final class QuickCmd {

    private QuickCmd() { }

    static final int MAX_TRIGGER = 20;
    static final int MAX_TEXT = 200;
    static final int MAX_CMDS = 50;

    /** The stored commands in order, each {trigger, text}; malformed lines are skipped. */
    static List<String[]> list(String store) {
        List<String[]> out = new ArrayList<>();
        if (store == null || store.isEmpty()) return out;
        for (String line : store.split("\n")) {
            int eq = line.indexOf('=');
            if (eq <= 0 || eq == line.length() - 1) continue;
            String t = line.substring(0, eq), x = line.substring(eq + 1);
            if (validate(t, x) == null) out.add(new String[]{t, x});
        }
        return out;
    }

    /** Exact lookup on the typing path. Scan the stored text without materializing unrelated rows. */
    static String find(String store, String trigger) {
        if (store == null || store.isEmpty() || !validTrigger(trigger)) return null;
        int n = store.length(), size = trigger.length();
        for (int at = 0; at < n;) {
            int end = store.indexOf('\n', at);
            if (end < 0) end = n;
            if (size < end - at - 1 && end - at - size - 1 <= MAX_TEXT
                    && store.charAt(at + size) == '=' && store.regionMatches(at, trigger, 0, size)) {
                int eq = at + size;
                // A line may contain CR, but legacy parsing rejects it in the expansion.
                int cr = store.indexOf('\r', eq + 1);
                if (cr < 0 || cr >= end) return store.substring(eq + 1, end);
            }
            at = end + 1;
        }
        return null;
    }

    private static boolean validTrigger(String trigger) {
        if (trigger == null || trigger.isEmpty() || trigger.length() > MAX_TRIGGER) return false;
        for (int i = 0; i < trigger.length(); i++) {
            char c = trigger.charAt(i);
            if (Character.isWhitespace(c) || c == '=') return false;
        }
        return true;
    }

    /** An Arabic error string, or null when the pair is storable. */
    static String validate(String trigger, String text) {
        if (trigger == null || trigger.isEmpty()) return "الاختصار فارغ";
        if (trigger.length() > MAX_TRIGGER) return "الاختصار طويل";
        if (!validTrigger(trigger)) return "الاختصار بلا مسافات ولا =";
        if (text == null || text.isEmpty()) return "النص فارغ";
        if (text.length() > MAX_TEXT) return "النص طويل";
        if (text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0) return "النص سطر واحد";
        return null;
    }

    /** The store with this command added (or its trigger's text replaced), capped at MAX_CMDS. */
    static String add(String store, String trigger, String text) {
        List<String[]> cmds = list(store);
        boolean replaced = false;
        for (String[] c : cmds) if (c[0].equals(trigger)) { c[1] = text; replaced = true; }
        if (!replaced) cmds.add(new String[]{trigger, text});
        while (cmds.size() > MAX_CMDS) cmds.remove(0);
        StringBuilder b = new StringBuilder();
        for (String[] c : cmds) { if (b.length() > 0) b.append('\n'); b.append(c[0]).append('=').append(c[1]); }
        return b.toString();
    }

    /** Remove just the exact row the user saw. Missing, changed or duplicate rows are stale. */
    static String removeReviewed(String store, String trigger, String expansion) {
        if (trigger == null || expansion == null) return null;
        int count = 0;
        for (String[] row : list(store)) {
            if (!row[0].equals(trigger)) continue;
            if (!row[1].equals(expansion) || ++count > 1) return null;
        }
        if (count != 1) return null;
        String exact = trigger + '=' + expansion;
        for (int i = 0; i < store.length();) {
            int end = store.indexOf('\n', i);
            if (end < 0) end = store.length();
            if (end - i == exact.length() && store.regionMatches(i, exact, 0, exact.length())) {
                if (end < store.length()) return store.substring(0, i) + store.substring(end + 1);
                return store.substring(0, i == 0 ? 0 : i - 1);
            }
            i = end + 1;
        }
        return null;
    }

    /** The store without this trigger (unchanged when absent). */
    static String remove(String store, String trigger) {
        List<String[]> cmds = list(store);
        StringBuilder b = new StringBuilder();
        for (String[] c : cmds) {
            if (c[0].equals(trigger)) continue;
            if (b.length() > 0) b.append('\n');
            b.append(c[0]).append('=').append(c[1]);
        }
        return b.toString();
    }

    /** The word right before a trailing space in an editor tail, or null — the typed trigger candidate. */
    static String wordBeforeSpace(CharSequence before) {
        if (before == null || before.length() < 2 || before.charAt(before.length() - 1) != ' ') return null;
        int end = before.length() - 1, start = end;
        while (start > 0 && !Character.isWhitespace(before.charAt(start - 1))) start--;
        if (start == end || end - start > MAX_TRIGGER) return null;
        return before.subSequence(start, end).toString();
    }
}
