package com.hark.neokey;

/** Fixed contracts for local keyboard skills. No plug-in loading, Android grants or network capability. */
final class TextSkills {
    enum Selection { CARET, OPTIONAL, REQUIRED }
    enum Skill {
        LIST(Selection.OPTIONAL, 400),
        SEPARATORS(Selection.OPTIONAL, 400),
        REPEAT(Selection.REQUIRED, 100),
        COMMAND(Selection.CARET, 0),
        CONTEXT(Selection.REQUIRED, ContextTools.MAX_SELECTION),
        PRECISION(Selection.OPTIONAL, PrecisionInput.MAX_SELECTION);

        final Selection selection;
        final int maxChars;
        Skill(Selection selection, int maxChars) { this.selection = selection; this.maxChars = maxChars; }
    }

    enum Decision { ALLOW, PROTECTED, NEED_SELECTION, NEED_CARET, TOO_LONG }

    static Decision authorize(Skill skill, boolean editorAllowed, int selectedChars) {
        if (skill == null || !editorAllowed || selectedChars < 0) return Decision.PROTECTED;
        if (skill.selection == Selection.CARET && selectedChars != 0) return Decision.NEED_CARET;
        if (skill.selection == Selection.REQUIRED && selectedChars == 0) return Decision.NEED_SELECTION;
        if (selectedChars > skill.maxChars) return Decision.TOO_LONG;
        return Decision.ALLOW;
    }
    private TextSkills() { }
}
