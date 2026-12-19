package com.hark.neokey;

import java.util.List;

/**
 * ClipNorm + ClipText contract tests: clipboard search normalisation (fold/strip/raw-index
 * mapping) and the clip editor's find/replace/tidy/count tools had no JVM coverage. Only the
 * pure functions are pinned; expectations follow docs in the classes (search column never
 * changes stored text; tidy keeps words and paragraph structure).
 */
public class ClipTextTest {

    static int pass, fail;

    static void check(String name, boolean ok) {
        if (ok) { pass++; System.out.println("PASS " + name); }
        else { fail++; System.out.println("FAIL " + name); }
    }

    static boolean eq(Object a, Object b) { return a == null ? b == null : a.equals(b); }

    static boolean span(int[] s, int a, int b) { return s != null && s.length == 2 && s[0] == a && s[1] == b; }

    public static void main(String[] args) {
        run();
        System.out.println("RESULT " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    static void run() {
        System.out.println("== ClipNorm: isMark / fold ==");
        check("tashkeel is a mark", ClipNorm.isMark('ِ') && ClipNorm.isMark('ً'));
        check("tatweel is a mark", ClipNorm.isMark('ـ'));
        check("zwj and zwnj are marks", ClipNorm.isMark('‍') && ClipNorm.isMark('‌'));
        check("bidi controls are marks", ClipNorm.isMark('‏') && ClipNorm.isMark('‎'));
        check("quranic annotation range is a mark", ClipNorm.isMark('ۖ') && ClipNorm.isMark('ۭ'));
        check("letters are not marks", !ClipNorm.isMark('ب') && !ClipNorm.isMark('a'));
        check("alef forms fold to bare alef", ClipNorm.fold('أ') == 'ا' && ClipNorm.fold('إ') == 'ا'
                && ClipNorm.fold('آ') == 'ا' && ClipNorm.fold('ٱ') == 'ا');
        check("weak forms fold", ClipNorm.fold('ى') == 'ي' && ClipNorm.fold('ئ') == 'ي'
                && ClipNorm.fold('ؤ') == 'و' && ClipNorm.fold('ة') == 'ه');
        check("arabic-indic digits fold to ascii", ClipNorm.fold('٥') == '5' && ClipNorm.fold('۳') == '3');
        check("latin folds to lower case", ClipNorm.fold('A') == 'a' && ClipNorm.fold('ب') == 'ب');

        System.out.println("== ClipNorm: of ==");
        check("null normalises to empty", eq(ClipNorm.of(null), ""));
        check("diacritics stripped, forms folded", eq(ClipNorm.of("بِسْمِ"), "بسم"));
        check("taa marbuta and tanwin normalise", eq(ClipNorm.of("مَدْرَسَةٌ"), "مدرسه"));
        check("digits and case fold together", eq(ClipNorm.of("A٣٤٥"), "a345"));
        check("stored text characters survive normalisation", eq(ClipNorm.of("clip ١٢"), "clip 12"));

        System.out.println("== ClipNorm: find (raw-index mapping) ==");
        check("match skips interior marks", span(ClipNorm.find("بِسْمِ اللَّهِ", "بسم"), 0, 6));
        check("latin match indices", span(ClipNorm.find("hello", "ll"), 2, 4));
        check("no match returns null", ClipNorm.find("abc", "x") == null);
        check("empty query returns null", ClipNorm.find("abc", "") == null);
        check("null text returns null", ClipNorm.find(null, "a") == null);
        check("leading mark is not a candidate start", span(ClipNorm.find("َabc", "a"), 1, 2));
        check("query longer than text returns null", ClipNorm.find("ab", "abc") == null);

        System.out.println("== ClipText: findAll exact ==");
        check("case-insensitive default finds all cases", ClipText.findAll("Hello hello HELLO", "hello", false, false, false).size() == 3);
        check("case-sensitive finds only exact", ClipText.findAll("Hello hello HELLO", "hello", true, false, false).size() == 1);
        check("whole word skips interior hits", ClipText.findAll("cat scatter cat", "cat", false, true, false).size() == 2);
        check("underscore is a word char", ClipText.findAll("a_cat cat", "cat", false, true, false).size() == 1);
        check("matches do not overlap", ClipText.findAll("aaaa", "aa", false, false, false).size() == 2);
        check("failed whole-word retries from next char", ClipText.findAll("abcat cat", "cat", false, true, false).size() == 1);
        check("empty query finds nothing", ClipText.findAll("abc", "", false, false, false).isEmpty());
        check("null text finds nothing", ClipText.findAll(null, "a", false, false, false).isEmpty());

        System.out.println("== ClipText: findAll ignoreMarks ==");
        check("marks inside the raw text are skipped", ClipText.findAll("بِسْمِ اللَّهِ", "بسم", false, false, true).size() == 1);
        List<int[]> m = ClipText.findAll("بِسْمِ اللَّهِ", "بسم", false, false, true);
        check("span keeps trailing tashkeel and maps raw indices", span(m.get(0), 0, 6));
        check("case-sensitive ignoreMarks matches stripped forms", ClipText.findAll("بِسْمِ", "بسم", true, false, true).size() == 1);
        check("case-sensitive ignoreMarks refuses case drift", ClipText.findAll("Hello", "hello", true, false, true).isEmpty());
        check("whole word honoured with marks", ClipText.findAll("قال بسم الله", "بسم", false, true, true).size() == 1);
        check("whole word refuses glued match", ClipText.findAll("بسملك", "بسم", false, true, true).isEmpty());
        check("multiple hits both found", ClipText.findAll("بسم x بسم", "بسم", false, false, true).size() == 2);

        System.out.println("== ClipText: stripMarks / replaceSpans ==");
        check("stripMarks removes only marks", eq(ClipText.stripMarks("بِسْمِ"), "بسم"));
        check("replaceSpans rewrites every span", eq(ClipText.replaceSpans("hello world",
                ClipText.findAll("hello world", "o", false, false, false), "0"), "hell0 w0rld"));
        check("replaceSpans with no spans keeps text", eq(ClipText.replaceSpans("abc",
                ClipText.findAll("abc", "x", false, false, false), "y"), "abc"));

        System.out.println("== ClipText: tidy ==");
        check("null tidies to empty", eq(ClipText.tidy(null), ""));
        check("empty stays empty", eq(ClipText.tidy(""), ""));
        check("inner whitespace runs collapse", eq(ClipText.tidy("a  b"), "a b"));
        check("line edges trim", eq(ClipText.tidy("  a"), "a") && eq(ClipText.tidy("a "), "a"));
        check("blank runs collapse to one blank line", eq(ClipText.tidy("a\n\n\nb"), "a\n\nb"));
        check("edge blank lines disappear", eq(ClipText.tidy("a\n"), "a") && eq(ClipText.tidy("\na"), "a") && eq(ClipText.tidy("\n\n"), ""));
        check("whitespace-only line counts as blank", eq(ClipText.tidy("a\n \n b"), "a\n\nb"));
        check("arabic words untouched", eq(ClipText.tidy("أب  ت"), "أب ت"));

        System.out.println("== ClipText: counts ==");
        check("null counts zero", java.util.Arrays.equals(ClipText.counts(null), new int[]{0, 0, 0}));
        check("empty counts zero", java.util.Arrays.equals(ClipText.counts(""), new int[]{0, 0, 0}));
        check("chars words lines", java.util.Arrays.equals(ClipText.counts("a b"), new int[]{3, 2, 1}));
        check("emoji is one char", java.util.Arrays.equals(ClipText.counts("😀"), new int[]{1, 1, 1}));
        check("newline adds a line", java.util.Arrays.equals(ClipText.counts("a\nb"), new int[]{3, 2, 2}));
        check("trailing newline keeps its line", java.util.Arrays.equals(ClipText.counts("a\n"), new int[]{2, 1, 2}));
        check("whitespace has no words", java.util.Arrays.equals(ClipText.counts("  "), new int[]{2, 0, 1}));
    }
}
