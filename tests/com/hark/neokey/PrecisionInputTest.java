package com.hark.neokey;

import java.util.Arrays;
import static com.hark.neokey.PrecisionInput.Item.*;

public final class PrecisionInputTest {
    public static void main(String[] args) {
        eq("()", PrecisionInput.render(PARENS, ""));
        eq("[س]", PrecisionInput.render(BRACKETS, "س"));
        eq("{🙂}", PrecisionInput.render(BRACES, "🙂"));
        eq("«نص»", PrecisionInput.render(QUOTES, "نص"));
        eq("**نص**", PrecisionInput.render(BOLD, "نص"));
        eq("`x`", PrecisionInput.render(CODE, "x"));
        eq("```\na\nb\n```", PrecisionInput.render(BLOCK, "a\nb"));
        eq("!=", PrecisionInput.render(NOT_EQUAL, ""));
        eq(null, PrecisionInput.render(ARROW, "selected"));
        char[] longText = new char[PrecisionInput.MAX_SELECTION + 1];
        Arrays.fill(longText, 'x');
        eq(null, PrecisionInput.render(PARENS, new String(longText)));
        eq(null, PrecisionInput.render(null, ""));
        eq("`` `x` ``", PrecisionInput.render(CODE, "`x`"));
        eq("````\n```\n````", PrecisionInput.render(BLOCK, "```"));
        eq(null, PrecisionInput.render(CODE, "one\ntwo"));
        System.out.println("PrecisionInputTest: 14 passed, 0 failed");
    }
    private static void eq(String expected, String actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }
}
