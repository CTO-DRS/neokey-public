package com.hark.neokey;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.Arrays;

/** Separate JVMs seed and verify the same files; no Android framework or device is claimed. */
public final class UpgradeDiskHarness {
    private static final long NOW = 1_725_000_000_000L;
    private static final String AR = "كِلْمَة اختبار 🧪\nسطر\t١٢٣";
    private static final String EN = "Offline test, quoted \"text\"\r\nnext";
    private static final String LEARNED = "اختبارثباتقاموس";
    private static final String PREV = "اختبارثبات";
    private static final String NEXT = "يستمر";
    private static final String COMMAND = "نص محفوظ = بدون تغيير 🧪";
    private static int checks;

    private static void check(boolean condition, String detail) {
        if (!condition) throw new AssertionError(detail);
        checks++;
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2 || !(args[0].equals("seed") || args[0].equals("verify"))) {
            throw new IllegalArgumentException("seed|verify path");
        }
        boolean seed = args[0].equals("seed");
        Path root = Path.of(args[1]);
        Path files = root.resolve("files"), dbPath = root.resolve("clips.db");
        if (seed) Files.createDirectories(files);
        else check(Files.isRegularFile(dbPath), "existing database carried to candidate");
        Class.forName("org.sqlite.JDBC");
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + dbPath)) {
            ClipRepoTest.JdbcSql sql = new ClipRepoTest.JdbcSql(connection);
            ClipRepo repo = new ClipRepo(sql);
            if (seed) {
                ClipRepo.createSchema(sql);
                sql.exec("PRAGMA user_version=" + ClipRepo.SCHEMA);
                long[] id = new long[1];
                check(repo.add(AR, NOW, id) == ClipRepo.OK && id[0] == 1, "seed Arabic row");
                check(repo.pin(id[0]) == ClipRepo.PIN_OK, "seed pin");
                repo.setTags(id[0], Arrays.asList("اختبار", "work"));
                check(repo.setShortcut(id[0], "&fixture"), "seed shortcut");
                check(repo.add(EN, NOW + 1, id) == ClipRepo.OK && id[0] == 2, "seed English row");
            } else {
                check(((Number) sql.query("PRAGMA user_version").get(0)[0]).intValue() == ClipRepo.SCHEMA,
                        "same SQLite schema version");
                check(repo.totalCount() == 2, "both clipboard rows preserved");
                check(AR.equals(repo.getText(1)) && EN.equals(repo.getText(2)), "clipboard text exact");
                check(repo.pinCount() == 1 && repo.item(1).pinned && !repo.item(2).pinned, "pin state exact");
                check(repo.tagsOf(1).equals(Arrays.asList("اختبار", "work")), "tags exact and ordered");
                check("&fixture".equals(repo.shortcutOf(1)), "shortcut exact");
                check(Long.valueOf(1).equals(repo.shortcutMap().get("&fixture")), "shortcut resolves old row");
            }
        }
        Dictionary ar = new Dictionary(new FakeContext(new File("assets"), files.toFile(), root.toFile()), "ar");
        DictionaryTest.await(ar);
        check(ar.isLoaded(), "dictionary loads");
        if (seed) {
            ar.learn(LEARNED);
            ar.learn(LEARNED);
            ar.learnPair(PREV, NEXT);
            ar.save(); // JVM waits for the dictionary's background save threads on exit.
        } else {
            check(ar.learnedCount() == 1 && ar.knows(LEARNED), "learned dictionary entry retained");
            check(ar.predict(PREV, 4).contains(NEXT), "learned next-word pair retained");
            check(Files.readString(files.resolve("user_ar.txt")).equals(LEARNED + "\t2\n"), "learning count exact");
        }
        // Only the newer W174 baseline has this optional serialized setting.
        // Exercise its real codec through reflection so older G3i can still compile the harness.
        Path quick = files.resolve("quickcmds-fixture.txt");
        if (seed) {
            Class<?> codec = null;
            try { codec = Class.forName("com.hark.neokey.QuickCmd"); }
            catch (ClassNotFoundException olderLine) { /* This key did not exist yet. */ }
            if (codec != null) {
                String value = (String) codec.getDeclaredMethod("add", String.class, String.class, String.class)
                        .invoke(null, "", "&upgrade", COMMAND);
                Files.writeString(quick, value);
                check(!value.isEmpty(), "old quick command encoded");
            }
        } else if (Files.exists(quick)) {
            Class<?> codec = Class.forName("com.hark.neokey.QuickCmd");
            Object value = codec.getDeclaredMethod("find", String.class, String.class)
                    .invoke(null, Files.readString(quick), "&upgrade");
            check(COMMAND.equals(value), "persisted quick command renders unchanged");
        }
        System.out.println("UpgradeDiskHarness " + args[0] + ": " + checks + " passed, 0 failed");
    }
}
