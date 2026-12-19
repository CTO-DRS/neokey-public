package com.hark.neokey;

/** Per-editor privacy policy. Android SDK bit values are kept here for plain JVM tests. */
enum EditorPrivacy {
    NO_EDITOR, PROTECTED, NO_LEARNING, ORDINARY;

    static EditorPrivacy forInput(int inputType, int imeOptions) {
        int cls = inputType & 0x0f;       // TYPE_MASK_CLASS
        int variation = inputType & 0xff0; // TYPE_MASK_VARIATION
        if (cls == 0) return NO_EDITOR; // TYPE_NULL or missing editor metadata
        if ((cls == 2 && variation == 0x10) // TYPE_NUMBER_VARIATION_PASSWORD
                || (cls == 1 && (variation == 0x80 || variation == 0x90 || variation == 0xe0
                || variation == 0x10 || variation == 0x20 || variation == 0xd0
                || (inputType & 0x80000) != 0))) { // existing text restrictions incl. NO_SUGGESTIONS
            return PROTECTED;
        }
        return (imeOptions & 0x01000000) != 0 ? NO_LEARNING : ORDINARY;
    }

    boolean protectsText() { return this == PROTECTED || this == NO_EDITOR; }
    boolean allowsLearning() { return this == ORDINARY; }
    boolean allowsAutomaticHistory() { return this == ORDINARY; }

    /** Never re-read a clipboard that could have changed while protected. */
    static final class ClipboardReplay {
        private boolean suppressed;

        void suppress() { suppressed = true; }

        boolean onChange(boolean allowed) {
            suppressed = !allowed;
            return allowed;
        }

        boolean mayReadOnOpen(boolean allowed) { return allowed && !suppressed; }
    }
}
