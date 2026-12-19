package com.hark.neokey;

/** Deliberately invoked, read-only comparison view model for selected amounts/measurements. */
final class NumberReadback {
    final String original, literal;
    final boolean ambiguousSeparator;

    private NumberReadback(String original, String literal, boolean ambiguousSeparator) {
        this.original = original;
        this.literal = literal;
        this.ambiguousSeparator = ambiguousSeparator;
    }

    static NumberReadback open(boolean explicitTap, boolean protectedEditor, String selection) {
        if (!explicitTap || protectedEditor || selection == null || selection.length() > 24) return null;
        for (int i = 0; i < selection.length(); i++) if (Character.isISOControl(selection.charAt(i))) return null;
        String value = selection.trim();
        if (!value.matches("[+\\-−]?[0-9٠-٩۰-۹]+([.,٫٬][0-9٠-٩۰-۹]+){1,3}")) return null;
        // Pure numbers can be verification codes or identifiers. Handle only short punctuated values.
        int digits = 0, run = 0, separators = 0;
        char last = 0;
        boolean ambiguous = false;
        StringBuilder tokens = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            int digit = Character.digit(c, 10);
            if (digit >= 0) { digits++; run++; }
            else if (i > 0) { separators++; run = 0; last = c; }
            if (i > 0) tokens.append(' ');
            if (digit >= 0) tokens.append((char) ('0' + digit));
            else if (c == '-') tokens.append('−');
            else tokens.append(c);
        }
        if (digits > 9) return null;
        // An ASCII single separator with three trailing digits is inherently ambiguous.
        ambiguous = separators == 1 && run == 3 && (last == ',' || last == '.');
        return new NumberReadback(selection, tokens.toString(), ambiguous);
    }
}
