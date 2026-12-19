package com.hark.neokey;

/**
 * W126 EmojiPhrases prototype contract: phrase-level contextual emoji. Longest
 * match wins, single words stay with EmojiHints, no match is an honest null.
 */
public class EmojiPhrasesTest {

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
        System.out.println("== phrase matching ==");
        check("exact two-word phrase", eq(EmojiPhrases.forTail("صباح الخير"), "☀️"));
        check("three-word phrase", eq(EmojiPhrases.forTail("كل عام وانت بخير"), "🎉"));
        check("longest match wins", eq(EmojiPhrases.forTail("عيد ميلاد سعيد"), "🥳"));
        check("shorter key still matches its own tail", eq(EmojiPhrases.forTail("عيد ميلاد"), "🎂"));
        check("phrase at the end of a sentence", eq(EmojiPhrases.forTail("أقول لك كل عام وانت بخير"), "🎉"));
        check("middle of a longer sentence is still a tail match", eq(EmojiPhrases.forTail("والله يا طويل العمر تصبح على خير"), "😴"));

        System.out.println("== normalization ==");
        check("tashkeel ignored", eq(EmojiPhrases.forTail("صَبَاحُ الخَيْرِ"), "☀️"));
        check("alef forms folded", eq(EmojiPhrases.forTail("إن شاء الله"), "🤲"));
        check("taa marbuta and yaa folded", eq(EmojiPhrases.forTail("جمعه مباركه"), "🕌"));
        check("trailing punctuation ignored", eq(EmojiPhrases.forTail("صباح الخير!"), "☀️"));

        System.out.println("== honesty ==");
        check("single trailing word stays with EmojiHints", EmojiPhrases.forTail("صباح") == null);
        check("one word of a two-word key is not enough", EmojiPhrases.forTail("الخير") == null);
        check("reversed words do not match", EmojiPhrases.forTail("الخير صباح") == null);
        check("unknown phrase is null", EmojiPhrases.forTail("زقزقنة غير موجودة") == null);
        check("empty is null", EmojiPhrases.forTail("") == null);
        check("null is null", EmojiPhrases.forTail(null) == null);
        check("punctuation-only tail is null", EmojiPhrases.forTail("!!!") == null);
        check("deterministic", eq(EmojiPhrases.forTail("مساء الخير"), EmojiPhrases.forTail("مساء الخير")));
    }
}
