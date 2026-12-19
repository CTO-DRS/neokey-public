package com.hark.neokey;

import java.util.Arrays;
import static com.hark.neokey.ContextTools.Action.*;

public final class ContextToolsTest {
    public static void main(String[] args) {
        check(null);
        check(" \n ");
        check("ب\nأ", LIST, SEPARATORS, REPEAT);
        check("ب\n\nأ", REPEAT);
        check("مرحبا ١٢", DIGITS, REPEAT);
        check("hello", CASE, REPEAT);
        check("Hello 12", DIGITS, CASE, REPEAT);
        check(fill(100), REPEAT);
        check(fill(101));
        check(fill(401) + "1");
        System.out.println("ContextToolsTest: 10 passed, 0 failed");
    }

    private static String fill(int len) {
        char[] chars = new char[len];
        Arrays.fill(chars, 'ب');
        return new String(chars);
    }

    private static void check(String selection, ContextTools.Action... expected) {
        if (!ContextTools.suggest(selection).equals(Arrays.asList(expected))) throw new AssertionError(Arrays.toString(expected));
    }
}
