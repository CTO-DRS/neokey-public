package com.hark.neokey;

import java.util.ArrayList;
import java.util.List;

/**
 * W131 «كررها» battery: grapheme-unit detection, total-count semantics,
 * the editor span guard, and the refuse-on-uncertainty rule.
 */
public final class RepeatOfferTest {
    private static int passed = 0, failed = 0;
    private static final List<String> failures = new ArrayList<>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else { failed++; failures.add(name); }
    }

    private static void eq(String name, Object want, Object got) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (ok) passed++;
        else { failed++; failures.add(name + " — want <" + want + "> got <" + got + ">"); }
    }

    public static void main(String[] args) {
        // ---------- unit detection: one grapheme cluster, no whitespace ----------
        check("plain emoji unit", RepeatOffer.isUnit("😀"));
        check("arabic letter unit", RepeatOffer.isUnit("ه"));
        check("latin letter unit", RepeatOffer.isUnit("a"));
        check("harakah unit", RepeatOffer.isUnit("ّ"));
        check("symbol unit", RepeatOffer.isUnit("×"));
        check("skin-tone emoji unit", RepeatOffer.isUnit("👍🏽"));
        check("flag emoji unit", RepeatOffer.isUnit("🇸🇦"));
        check("zwj family emoji unit", RepeatOffer.isUnit("👨‍👩‍👧‍👦"));
        check("two emojis not a unit", !RepeatOffer.isUnit("😀😀"));
        check("word not a unit", !RepeatOffer.isUnit("abc"));
        check("space not a unit", !RepeatOffer.isUnit(" "));
        check("empty not a unit", !RepeatOffer.isUnit(""));
        check("null not a unit", !RepeatOffer.isUnit(null));

        // ---------- totals are totals ----------
        eq("append to reach 8 from 4", "😀😀😀😀", RepeatOffer.appendFor("😀", 4, 8));
        eq("append to reach 12 from 4", "هههههههه", RepeatOffer.appendFor("ه", 4, 12));
        check("append preserves zwj unit", RepeatOffer.appendFor("👨‍👩‍👧‍👦", 4, 8).split("👨‍👩‍👧‍👦", -1).length - 1 == 4);
        eq("total below run refused", null, RepeatOffer.appendFor("😀", 4, 2));
        eq("total equal run refused", null, RepeatOffer.appendFor("😀", 4, 4));
        eq("run below trigger refused", null, RepeatOffer.appendFor("😀", 3, 8));
        eq("over ceiling refused", null, RepeatOffer.appendFor("😀", 4, 40));
        eq("totals within ceiling", true, RepeatOffer.TOTALS[RepeatOffer.TOTALS.length - 1] <= RepeatOffer.MAX_TOTAL);

        // ---------- the editor span guard ----------
        check("guard accepts exact tail", RepeatOffer.endsWithRun("النص 😀😀😀😀", "😀", 4));
        check("guard accepts whole field", RepeatOffer.endsWithRun("هههه", "ه", 4));
        check("guard rejects shorter tail", !RepeatOffer.endsWithRun("😀😀😀", "😀", 4));
        check("guard rejects broken run", !RepeatOffer.endsWithRun("😀😀😁😀", "😀", 4));
        check("guard rejects null", !RepeatOffer.endsWithRun(null, "😀", 4));
        check("guard rejects zero run", !RepeatOffer.endsWithRun("😀😀😀😀", "😀", 0));
        check("guard reads zwj tail as clusters", RepeatOffer.endsWithRun("x👨‍👩‍👧‍👦👨‍👩‍👧‍👦👨‍👩‍👧‍👦👨‍👩‍👧‍👦", "👨‍👩‍👧‍👦", 4));

        // ---------- separators ----------
        eq("separator joins appended copies", " 😀 😀 😀 😀", RepeatOffer.appendFor("😀", 4, 8, " "));
        eq("separator touches the boundary too", " 😀", RepeatOffer.appendFor("😀", 7, 8, " "));
        eq("empty separator is the legacy join", "😀😀😀😀", RepeatOffer.appendFor("😀", 4, 8, ""));
        eq("null separator is the legacy join", "😀😀😀😀", RepeatOffer.appendFor("😀", 4, 8, null));

        // ---------- safe cap ----------
        check("small append passes the cap", RepeatOffer.appendFor("😀", 4, 20, " ") != null);
        eq("over char ceiling refused", null, RepeatOffer.appendFor("👨‍👩‍👧‍👦👨‍👩‍👧‍👦👨‍👩‍👧‍👦👨‍👩‍👧‍👦👨‍👩‍👧‍👦", 4, 20, ""));

        // ---------- preview ----------
        eq("preview three copies", "😀😀😀 (8)", RepeatOffer.previewFor("😀", 5, 8, ""));
        eq("preview collapses beyond three", "😀😀😀… (12)", RepeatOffer.previewFor("😀", 4, 12, ""));
        eq("preview with separator", "ه ه ه … (20)", RepeatOffer.previewFor("ه", 4, 20, " "));
        eq("preview null when refused", null, RepeatOffer.previewFor("😀", 4, 40, ""));

        // ---------- refuse on uncertainty ----------
        eq("mismatched tail means no apply", null,
                RepeatOffer.endsWithRun("😀😀😁😀", "😀", 4) ? RepeatOffer.appendFor("😀", 4, 8) : null);

        eq("four Arabic words", "لا ", RepeatOffer.offerUnit("لا لا لا لا ", " ", true));
        eq("four English words after boundary", "hi ", RepeatOffer.offerUnit("prefix hi hi hi hi ", " ", false));
        eq("unknown prefix refuses", null, RepeatOffer.offerUnit("hi hi hi hi ", " ", false));
        eq("not a complete first copy", null, RepeatOffer.offerUnit("thishi hi hi hi ", " ", true));
        eq("five words do not re-offer", null, RepeatOffer.offerUnit("hi hi hi hi hi ", " ", true));
        eq("extra space refuses", null, RepeatOffer.offerUnit("hi hi hi hi  ", " ", true));
        eq("same unit after word run", "a", RepeatOffer.offerUnit("hi hi hi hi aaaa", "a", true));
        eq("word length bounded", null, RepeatOffer.offerUnit("abcdefghijklmnopqrstuvwxyz ", " ", true));
        System.out.println("RepeatOfferTest: " + passed + " passed, " + failed + " failed");
        if (!failures.isEmpty()) for (String f : failures) System.out.println("  FAIL: " + f);
        if (failed > 0) System.exit(1);
    }
}
