package com.hark.neokey;

import java.util.ArrayList;
import java.util.List;

/** W134 «القوائم والفواصل» battery: eligibility, sort/number/strip, joins, previews. */
public final class TextListTest {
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
        // ---------- eligibility ----------
        check("two lines eligible", TextList.eligible("أ\nب"));
        check("one line not eligible", !TextList.eligible("سطر واحد"));
        check("null not eligible", !TextList.eligible(null));
        check("blank line not eligible", !TextList.eligible("أ\n\nب"));

        // ---------- sort ----------
        eq("sort reorders", "أحمد\nخالد\nمحمد", TextList.apply("خالد\nمحمد\nأحمد", TextList.Op.SORT));
        eq("already sorted is null", null, TextList.apply("أ\nب\nت", TextList.Op.SORT));
        eq("sort is stable on equal prefixes", "abc\nabd\nabe", TextList.apply("abd\nabc\nabe", TextList.Op.SORT));

        // ---------- number ----------
        eq("number adds arabic-indic markers", "١. أ\n٢. ب\n٣. ت", TextList.apply("أ\nب\nت", TextList.Op.NUMBER));
        eq("number refuses marked lines", null, TextList.apply("١. أ\n٢. ب", TextList.Op.NUMBER));
        eq("number refuses bullets", null, TextList.apply("• أ\n• ب", TextList.Op.NUMBER));

        // ---------- strip ----------
        eq("strip removes arabic numbers", "أ\nب", TextList.apply("١. أ\n٢. ب", TextList.Op.STRIP));
        eq("strip removes two-digit numbers", "أ\nب", TextList.apply("١٠. أ\n١١. ب", TextList.Op.STRIP));
        eq("strip removes latin numbers", "أ\nب", TextList.apply("1. أ\n2. ب", TextList.Op.STRIP));
        eq("strip removes bullets", "أ\nب", TextList.apply("• أ\n• ب", TextList.Op.STRIP));
        eq("strip removes dashes", "أ\nب", TextList.apply("- أ\n- ب", TextList.Op.STRIP));
        eq("strip refuses unmarked", null, TextList.apply("أ\nب", TextList.Op.STRIP));
        eq("strip refuses mixed marking", null, TextList.apply("١. أ\nب", TextList.Op.STRIP));

        // ---------- join ----------
        eq("join with arabic comma", "أ، ب، ت", TextList.joinLines("أ\nب\nت", "، "));
        eq("join with dash", "أ - ب", TextList.joinLines("أ\nب", " - "));
        eq("join ineligible is null", null, TextList.joinLines("سطر", "، "));

        // ---------- preview ----------
        eq("short preview unchanged", "١. أ\n٢. ب", TextList.previewOf("١. أ\n٢. ب"));
        check("long preview capped with ellipsis", TextList.previewOf("س".repeat(200)).length() == 120);

        System.out.println("TextListTest: " + passed + " passed, " + failed + " failed");
        if (!failures.isEmpty()) for (String f : failures) System.out.println("  FAIL: " + f);
        if (failed > 0) System.exit(1);
    }
}
