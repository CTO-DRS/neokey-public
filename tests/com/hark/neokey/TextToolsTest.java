package com.hark.neokey;

/**
 * TextTools contract tests: the inline calculator (trailingExpr + evaluate),
 * digit swap, case cycle, and the wrong-layout fixer — the tools row features
 * (TOOL_CALC / TOOL_DIGITS / TOOL_CASE / TOOL_FIXLANG) previously had no JVM
 * coverage at all. Only the pure functions are pinned here; the Hijri date
 * helpers need android.icu and stay covered by the on-device path.
 */
public class TextToolsTest {

    static int pass, fail;

    static void check(String name, boolean ok) {
        if (ok) { pass++; System.out.println("PASS " + name); }
        else { fail++; System.out.println("FAIL " + name); }
    }

    static boolean eq(Object a, Object b) { return a == null ? b == null : a.equals(b); }

    public static void main(String[] args) {
        run();
        System.out.println("RESULT " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    static void run() {
        System.out.println("== TextTools: trailingExpr ==");
        check("expression carved out of prose", eq(TextTools.trailingExpr("abc 2+3*4"), "2+3*4"));
        check("plain prose has no expression", TextTools.trailingExpr("no math") == null);
        check("digits alone are not an expression", TextTools.trailingExpr("42") == null);
        check("trailing equals is stripped", eq(TextTools.trailingExpr("2+3="), "2+3"));
        check("arabic-indic digits are expression chars", eq(TextTools.trailingExpr("مرحبا ٣+٤"), "٣+٤"));
        check("dangling operator reaches evaluate and fails there",
                eq(TextTools.trailingExpr("2+"), "2+") && TextTools.evaluate("2+", false) == null);

        System.out.println("== TextTools: evaluate ==");
        check("precedence", eq(TextTools.evaluate("2+3*4", false), "14"));
        check("parentheses", eq(TextTools.evaluate("(2+3)*4", false), "20"));
        check("power is right-associative", eq(TextTools.evaluate("2^3^2", false), "512"));
        check("unary minus", eq(TextTools.evaluate("-5+3", false), "-2"));
        check("float cleanup", eq(TextTools.evaluate("0.1+0.2", false), "0.3"));
        check("integer collapse", eq(TextTools.evaluate("2.5*4", false), "10"));
        check("division by zero yields no result", TextTools.evaluate("12/0", false) == null);
        check("postfix percent", eq(TextTools.evaluate("50%", false), "0.5"));
        check("percent of a value", eq(TextTools.evaluate("200*50%", false), "100"));
        check("trailing percent inside addition", eq(TextTools.evaluate("10%+5", false), "5.1"));
        check("comma is a thousands separator", eq(TextTools.evaluate("1,500+500", false), "2000"));
        check("third as decimal", eq(TextTools.evaluate("1/3", false), "0.333333"));
        check("arabic-indic input, western output", eq(TextTools.evaluate("٣+٤", false), "7"));
        check("arabic-indic output when asked", eq(TextTools.evaluate("٣+٤", true), "٧"));
        check("negative result converts digits only", eq(TextTools.evaluate("-5+3", true), "-٢"));
        check("garbage yields no result", TextTools.evaluate("abc", false) == null);

        System.out.println("== TextTools: swapDigits ==");
        check("western to eastern", eq(TextTools.swapDigits("abc123"), "abc١٢٣"));
        check("eastern to western", eq(TextTools.swapDigits("١٢٣"), "123"));
        check("tie converts western to eastern", eq(TextTools.swapDigits("رقم ٤٢ و 42"), "رقم ٤٢ و ٤٢"));

        System.out.println("== TextTools: cycleCase ==");
        check("lower to title", eq(TextTools.cycleCase("hello world"), "Hello World"));
        check("title to upper", eq(TextTools.cycleCase("Hello World"), "HELLO WORLD"));
        check("upper to lower", eq(TextTools.cycleCase("HELLO WORLD"), "hello world"));
        check("single word", eq(TextTools.cycleCase("hello"), "Hello"));

        System.out.println("== TextTools: cycleCase under a Turkish locale ==");
        java.util.Locale def = java.util.Locale.getDefault();
        try {
            java.util.Locale.setDefault(new java.util.Locale("tr", "TR"));
            check("sanity: the Turkish locale is active (default-locale i -> dotted capital)", "i".toUpperCase().equals("\u0130"));
            check("lower i still cycles to ASCII I", eq(TextTools.cycleCase("i"), "I"));
            check("ASCII I still cycles to ASCII i", eq(TextTools.cycleCase("I"), "i"));
            check("title with lowercase i cycles to ASCII upper, not dotted", eq(TextTools.cycleCase("Visible"), "VISIBLE"));
            check("dotted capital I in input is not produced", !TextTools.cycleCase("Visible").contains("\u0130"));
            check("upper cycles back to lower without dotless i", eq(TextTools.cycleCase("ISTANBUL"), "istanbul"));
            check("the full cycle stays closed under tr", eq(TextTools.cycleCase("istanbul"), "Istanbul"));
        } finally {
            java.util.Locale.setDefault(def);
        }

        System.out.println("== TextTools: fixLayout ==");
        check("latin key to arabic letter", eq(TextTools.fixLayout("q"), "ض"));
        check("arabic letter to latin key", eq(TextTools.fixLayout("ض"), "q"));
        check("lam-alef ligature key", eq(TextTools.fixLayout("b"), "لا"));
        check("lam-alef back to its key", eq(TextTools.fixLayout("لا"), "b"));
        check("unmapped chars pass through", eq(TextTools.fixLayout("123"), "123"));
        check("latin detection", TextTools.isMostlyLatin("hello"));
        check("arabic detection", !TextTools.isMostlyLatin("مرحبا"));
        check("digits alone are not latin", !TextTools.isMostlyLatin("123"));

        System.out.println("== TextTools: toArabicDigits ==");
        check("digits and decimal mark convert, sign kept", eq(TextTools.toArabicDigits("-12.5"), "-١٢٫٥"));
    }
}
