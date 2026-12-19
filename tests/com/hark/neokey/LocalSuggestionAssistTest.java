package com.hark.neokey;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public final class LocalSuggestionAssistTest {
    private static int pass;
    private static void check(boolean ok, String label) { if (!ok) throw new AssertionError(label); pass++; }
    private static LocalSuggestionAssist.Result suggest(String typed, boolean ar, Dictionary d) {
        return LocalSuggestionAssist.suggest(typed, ar, ar, !ar, EditorPrivacy.ORDINARY, false, false, d);
    }
    private static boolean empty(LocalSuggestionAssist.Result r) {
        return r.completions.isEmpty() && r.repeatedLetterCorrection == null;
    }
    public static void main(String[] args) throws Exception {
        Path assets = Files.createTempDirectory("neokey-suggest-corpus");
        try {
            Path enPath = assets.resolve("en.txt"), arPath = assets.resolve("ar.txt");
            Files.write(enPath, Arrays.asList("hello", "helicopter", "helium", "hellp", "book", "bok", "apple"), StandardCharsets.UTF_8);
            Files.write(arPath, Arrays.asList("إكمال", "اكملوا", "اكتمل", "سلام", "سلامة", "سليم"), StandardCharsets.UTF_8);
            FakeContext ctx = new FakeContext(assets.toFile(), assets.toFile(), assets.toFile());
            Dictionary en = new Dictionary(ctx, "en"), ar = new Dictionary(ctx, "ar");
            DictionaryTest.await(en); DictionaryTest.await(ar);
            check(suggest("Hel", false, en).completions.equals(Arrays.asList("Hello", "Helicopter")), "rank, cap and title case");
            check(suggest("HEL", false, en).completions.isEmpty(), "acronyms preserved");
            check(suggest("اك", true, ar).completions.isEmpty(), "short words refused");
            check(suggest("إكم", true, ar).completions.equals(Arrays.asList("إكمال")), "exact Arabic letter prefix");
            check(suggest("اكمل", true, ar).completions.equals(Arrays.asList("اكملوا")), "no folded hamza substitution");
            check("Hello".equals(suggest("Heelllo", false, en).repeatedLetterCorrection), "duplicate runs, preserve title case");
            check("سلام".equals(suggest("سلاام", true, ar).repeatedLetterCorrection), "Arabic duplicate letter");
            check(suggest("boook", false, en).repeatedLetterCorrection == null, "equally possible known spellings are not suggested");
            check(suggest("book", false, en).repeatedLetterCorrection == null, "valid double letters unchanged");
            check(suggest("hlelo", false, en).repeatedLetterCorrection == null, "transposition outside scope");
            check(suggest("appleeeee", false, en).repeatedLetterCorrection == null, "more than three deletions refused");
            check("apple".equals(suggest("appleee", false, en).repeatedLetterCorrection), "known three-step neighborhood stays bounded");
            check(empty(suggest("hel١", false, en)) && empty(suggest("سَلام", true, ar)), "mixed input and vocalizations unchanged");
            check(empty(LocalSuggestionAssist.suggest("hel", false, true, false, EditorPrivacy.ORDINARY, false, false, en)), "independent language opt-in");
            check(empty(LocalSuggestionAssist.suggest("سلا", true, false, true, EditorPrivacy.ORDINARY, false, false, ar)), "Arabic remains disabled");
            check(empty(suggest("سلا", true, en)), "dictionary language must match");
            for (EditorPrivacy p : EditorPrivacy.values()) if (p != EditorPrivacy.ORDINARY) {
                check(empty(LocalSuggestionAssist.suggest("hel", false, false, true, p, false, false, en)), "protected/no-learning policy " + p);
            }
            check(empty(LocalSuggestionAssist.suggest("hel", false, false, true, EditorPrivacy.ORDINARY, true, false, en)), "incognito refused");
            check(empty(LocalSuggestionAssist.suggest("hel", false, false, true, EditorPrivacy.ORDINARY, false, true, en)), "guest refused");
            en.learn("helpersonal"); en.learn("helpersonal");
            check(!suggest("help", false, en).completions.contains("helpersonal"), "no new suggestion from learned input");
            check(!Files.exists(assets.resolve("user_en.txt")), "no write or collected history");
        } finally {
            Files.deleteIfExists(assets.resolve("en.txt"));
            Files.deleteIfExists(assets.resolve("ar.txt"));
            Files.deleteIfExists(assets);
        }
        System.out.println("LocalSuggestionAssistTest: " + pass + " passed, 0 failed");
    }
}
