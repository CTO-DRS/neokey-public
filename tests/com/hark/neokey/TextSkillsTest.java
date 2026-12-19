package com.hark.neokey;

import static com.hark.neokey.TextSkills.Skill.*;
import static com.hark.neokey.TextSkills.Decision.*;

public final class TextSkillsTest {
    public static void main(String[] args) {
        for (TextSkills.Skill skill : TextSkills.Skill.values()) eq(PROTECTED, TextSkills.authorize(skill, false, 0));
        eq(PROTECTED, TextSkills.authorize(null, true, 0));
        eq(PROTECTED, TextSkills.authorize(COMMAND, true, -1));
        eq(ALLOW, TextSkills.authorize(COMMAND, true, 0));
        eq(NEED_CARET, TextSkills.authorize(COMMAND, true, 2));
        eq(NEED_SELECTION, TextSkills.authorize(REPEAT, true, 0));
        eq(NEED_SELECTION, TextSkills.authorize(CONTEXT, true, 0));
        eq(ALLOW, TextSkills.authorize(REPEAT, true, 100));
        eq(TOO_LONG, TextSkills.authorize(REPEAT, true, 101));
        eq(ALLOW, TextSkills.authorize(PRECISION, true, 0));
        eq(TOO_LONG, TextSkills.authorize(LIST, true, 401));
        System.out.println("TextSkillsTest: 16 passed, 0 failed");
    }
    private static void eq(TextSkills.Decision expected, TextSkills.Decision actual) {
        if (expected != actual) throw new AssertionError(expected + " != " + actual);
    }
}
