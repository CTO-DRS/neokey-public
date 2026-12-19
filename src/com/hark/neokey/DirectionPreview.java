package com.hark.neokey;

import java.text.Bidi;

/** Read-only one-paragraph model. No editor, network, or persistence dependency. */
final class DirectionPreview {
    static final int LIMIT = 240;
    final String selected;
    final boolean directionChangesLevels;

    private DirectionPreview(String selected, boolean directionChangesLevels) {
        this.selected = selected;
        this.directionChangesLevels = directionChangesLevels;
    }

    static DirectionPreview open(boolean protectedInput, String selection) {
        if (protectedInput || selection == null || selection.length() > LIMIT) return null;
        boolean arabic = false, latin = false;
        for (int i = 0; i < selection.length();) {
            int c = selection.codePointAt(i);
            if (isForbidden(c)) return null;
            if (Character.isLetter(c)) {
                Character.UnicodeBlock b = Character.UnicodeBlock.of(c);
                arabic |= b == Character.UnicodeBlock.ARABIC || b == Character.UnicodeBlock.ARABIC_SUPPLEMENT
                        || b == Character.UnicodeBlock.ARABIC_EXTENDED_A;
                latin |= Character.getDirectionality(c) == Character.DIRECTIONALITY_LEFT_TO_RIGHT
                        && (b == Character.UnicodeBlock.BASIC_LATIN || b == Character.UnicodeBlock.LATIN_1_SUPPLEMENT
                        || b == Character.UnicodeBlock.LATIN_EXTENDED_A || b == Character.UnicodeBlock.LATIN_EXTENDED_B);
            }
            i += Character.charCount(c);
        }
        if (!arabic || !latin) return null;
        Bidi ltr = new Bidi(selection, Bidi.DIRECTION_LEFT_TO_RIGHT);
        Bidi rtl = new Bidi(selection, Bidi.DIRECTION_RIGHT_TO_LEFT);
        for (int i = 0; i < selection.length(); i++) {
            if (ltr.getLevelAt(i) != rtl.getLevelAt(i)) return new DirectionPreview(selection, true);
        }
        return new DirectionPreview(selection, false);
    }

    private static boolean isForbidden(int c) {
        // Reject directional overrides, isolates and marks instead of silently stripping them.
        return c == 0x061c || c == 0x200e || c == 0x200f || (c >= 0x202a && c <= 0x202e)
                || (c >= 0x2066 && c <= 0x2069) || (c >= 0xd800 && c <= 0xdfff)
                || c == 0x2028 || c == 0x2029 || Character.isISOControl(c);
    }
}
