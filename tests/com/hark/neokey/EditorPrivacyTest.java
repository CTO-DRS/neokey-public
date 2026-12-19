package com.hark.neokey;

/** Android metadata fixtures only: no user text, storage, or real editor required. */
public final class EditorPrivacyTest {
    private static int passed;

    private static void check(String name, boolean condition) {
        if (!condition) throw new AssertionError(name);
        passed++;
        System.out.println("PASS " + name);
    }

    private static void policy(String name, int inputType, int imeOptions, EditorPrivacy expected,
                               boolean protectedText, boolean learn, boolean history) {
        EditorPrivacy actual = EditorPrivacy.forInput(inputType, imeOptions);
        check(name, actual == expected && actual.protectsText() == protectedText
                && actual.allowsLearning() == learn && actual.allowsAutomaticHistory() == history);
    }

    public static void main(String[] args) {
        final int noLearning = 0x01000000;
        policy("no editor", 0, 0, EditorPrivacy.NO_EDITOR, true, false, false);
        policy("ordinary text", 1, 6, EditorPrivacy.ORDINARY, false, true, true);
        policy("ordinary numeric", 2, 0, EditorPrivacy.ORDINARY, false, true, true);
        policy("ordinary signed decimal", 2 | 0x3000, 0, EditorPrivacy.ORDINARY, false, true, true);
        policy("ordinary phone", 3, 0, EditorPrivacy.ORDINARY, false, true, true);
        policy("numeric PIN", 2 | 0x10, 0, EditorPrivacy.PROTECTED, true, false, false);
        policy("numeric PIN with flags", 2 | 0x10 | 0x1000, noLearning, EditorPrivacy.PROTECTED, true, false, false);
        policy("masked text password", 1 | 0x80, 0, EditorPrivacy.PROTECTED, true, false, false);
        policy("visible text password", 1 | 0x90, 0, EditorPrivacy.PROTECTED, true, false, false);
        policy("web password", 1 | 0xe0, 0, EditorPrivacy.PROTECTED, true, false, false);
        policy("URL", 1 | 0x10, 0, EditorPrivacy.PROTECTED, true, false, false);
        policy("email", 1 | 0x20, 0, EditorPrivacy.PROTECTED, true, false, false);
        policy("web email", 1 | 0xd0, 0, EditorPrivacy.PROTECTED, true, false, false);
        policy("no suggestions", 1 | 0x80000, 0, EditorPrivacy.PROTECTED, true, false, false);
        policy("no learning with ordinary send action", 1, noLearning | 4, EditorPrivacy.NO_LEARNING, false, false, false);
        policy("numeric no learning", 2, noLearning, EditorPrivacy.NO_LEARNING, false, false, false);
        policy("return to ordinary text", 1, 0, EditorPrivacy.ORDINARY, false, true, true);
        EditorPrivacy.ClipboardReplay clip = new EditorPrivacy.ClipboardReplay();
        check("ordinary open can use existing clipboard", clip.mayReadOnOpen(true));
        clip.suppress();
        check("open in protected editor never reads clipboard", !clip.mayReadOnOpen(false));
        check("return to ordinary editor cannot replay clipboard", !clip.mayReadOnOpen(true));
        check("protected callback never reads clipboard", !clip.onChange(false));
        check("new ordinary clipboard event is captured", clip.onChange(true));
        check("new ordinary clipboard event clears suppression", clip.mayReadOnOpen(true));
        System.out.println("RESULT " + passed + " passed, 0 failed");
    }
}
