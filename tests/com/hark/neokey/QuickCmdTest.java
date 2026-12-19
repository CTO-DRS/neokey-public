package com.hark.neokey;

import java.util.ArrayList;
import java.util.List;

/** W137 «الأوامر السريعة» battery: store parse/add/remove/replace/cap, validation, trigger lookup, word extraction. */
public final class QuickCmdTest {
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

    private static boolean lookupParity() {
        java.util.Random rand = new java.util.Random(152);
        String[] rows = {"ا=فقط", "ب=سطر=ثانٍ", "ا=", "ا=تابع\r", "ا=صالح", "=spare", "a b=no", "مرحبا=😀", "A=first", "a=lower", "extra"};
        String[] queries = {"ا", "ب", "A", "a", "a b", "", null, "مرحبا", "ب=سطر", "غائب"};
        for (int i = 0; i < 170; i++) {
            StringBuilder b = new StringBuilder();
            int lines = rand.nextInt(150);
            for (int j = 0; j < lines; j++) b.append(rows[rand.nextInt(rows.length)]).append('\n');
            String store = b.toString();
            for (String q : queries) {
                String want = null;
                for (String[] row : QuickCmd.list(store)) if (row[0].equals(q)) { want = row[1]; break; }
                if (!java.util.Objects.equals(want, QuickCmd.find(store, q))) return false;
            }
        }
        return true;
    }

    public static void main(String[] args) {
        // ---------- parse ----------
        check("empty store parses empty", QuickCmd.list("").isEmpty());
        check("null store parses empty", QuickCmd.list(null).isEmpty());
        eq("one command round-trips", "انتظار", QuickCmd.find("قريب=انتظار", "قريب"));
        check("malformed lines skipped", QuickCmd.list("=x\na=\n\nصح=تم").size() == 1);

        // ---------- validation ----------
        check("blank trigger refused", QuickCmd.validate("", "نص") != null);
        check("spaced trigger refused", QuickCmd.validate("ق ر", "نص") != null);
        check("equals trigger refused", QuickCmd.validate("ق=ر", "نص") != null);
        check("blank text refused", QuickCmd.validate("ق", "") != null);
        check("multiline text refused", QuickCmd.validate("ق", "سطر\nسطر") != null);
        check("honest pair accepted", QuickCmd.validate("قريب", "أصلك قريباً") == null);
        StringBuilder longT = new StringBuilder();
        for (int i = 0; i < QuickCmd.MAX_TEXT + 1; i++) longT.append("x");
        check("over-cap text refused", QuickCmd.validate("ق", longT.toString()) != null);

        // ---------- add / replace / remove ----------
        String store = QuickCmd.add("", "قريب", "أصلك قريباً");
        eq("add stores", "أصلك قريباً", QuickCmd.find(store, "قريب"));
        store = QuickCmd.add(store, "قريب", "واصلك اليوم");
        eq("same trigger replaces", "واصلك اليوم", QuickCmd.find(store, "قريب"));
        check("replace keeps one entry", QuickCmd.list(store).size() == 1);
        store = QuickCmd.add(store, "عنواني", "المدينة، حي النور");
        check("second command kept", QuickCmd.list(store).size() == 2);
        store = QuickCmd.remove(store, "قريب");
        check("remove drops only its trigger", QuickCmd.find(store, "قريب") == null && QuickCmd.find(store, "عنواني") != null);
        for (int i = 0; i < QuickCmd.MAX_CMDS + 5; i++) store = QuickCmd.add(store, "t" + i, "x" + i);
        check("store capped", QuickCmd.list(store).size() == QuickCmd.MAX_CMDS);
        check("cap drops the oldest", QuickCmd.find(store, "عنواني") == null);

        eq("reviewed deletion leaves subsequent entries alone", "k=v", QuickCmd.removeReviewed("a=before\nk=v", "a", "before"));
        check("deletion refuses edited and absent rows", QuickCmd.removeReviewed("a=after", "a", "before") == null
                && QuickCmd.removeReviewed("z=other", "a", "before") == null);
        check("deletion refuses duplicate row identity", QuickCmd.removeReviewed("a=before\na=before", "a", "before") == null);
        eq("deletion preserves unrelated bytes", "malformed\n\nother=exact\n", QuickCmd.removeReviewed("malformed\na=before\n\nother=exact\n", "a", "before"));

        // ---------- lookup is exact ----------
        check("prefix does not match", QuickCmd.find(QuickCmd.add("", "قريب", "تم"), "قر") == null);

        check("exact lookup parity across malformed/duplicate and large stores", lookupParity());

        // ---------- word before a trailing space ----------
        eq("word extracted", "قريب", QuickCmd.wordBeforeSpace("سلام قريب "));
        check("no trailing space", QuickCmd.wordBeforeSpace("سلام قريب") == null);
        check("space only", QuickCmd.wordBeforeSpace(" ") == null);
        check("null tail", QuickCmd.wordBeforeSpace(null) == null);
        StringBuilder longW = new StringBuilder();
        for (int i = 0; i < QuickCmd.MAX_TRIGGER + 1; i++) longW.append("و");
        check("over-long word refused", QuickCmd.wordBeforeSpace(longW + " ") == null);

        System.out.println("QuickCmdTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) {
            for (String f : failures) System.out.println("  FAIL " + f);
            System.exit(1);
        }
    }
}
