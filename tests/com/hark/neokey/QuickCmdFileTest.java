package com.hark.neokey;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

public final class QuickCmdFileTest {
    private static int passed;
    private static void ok(boolean cond, String label) { if (!cond) throw new AssertionError(label); passed++; }
    private static byte[] raw(String s) { return ("NEOKEY-QUICK-COMMANDS\t1\n" + s).getBytes(StandardCharsets.UTF_8); }
    public static void main(String[] args) throws java.io.IOException {
        String original = "سلم=أهلاً 👩‍💻\nmeet=Meeting = 3";
        QuickCmdFile.ImportPlan blank = QuickCmdFile.preview("", QuickCmdFile.encode(original));
        ok(blank != null && blank.added == 2 && blank.applyTo("").equals(original), "round-trip Arabic and emoji");
        QuickCmdFile.ImportPlan merge = QuickCmdFile.preview(original, raw("meet=diff\nسلم=أهلاً 👩‍💻\nsoon=On my way"));
        ok(merge.added == 1 && merge.identical == 1 && merge.keptConflict == 1 && merge.refusedCapacity == 0, "accurate preview counts");
        ok(merge.addedTriggers.equals(Arrays.asList("soon")), "exact preview trigger");
        ok(merge.applyTo(original).equals(original + "\nsoon=On my way"), "preserve conflicting local command and order");
        ok(merge.applyTo(original + "\nnew=else") == null, "changed store invalidates preview");
        ok(merge.applyTo(merge.applyTo(original)) == null, "same plan does not reapply");
        ok(QuickCmdFile.preview(original, raw("meet=diff")).applyTo(original) == null, "conflict-only file causes no edit");
        String full = "";
        for (int i = 0; i < 49; i++) full = QuickCmd.add(full, "t" + i, "keep" + i);
        QuickCmdFile.ImportPlan nearCap = QuickCmdFile.preview(full, raw("u=first\nv=second"));
        ok(nearCap.added == 1 && nearCap.refusedCapacity == 1
                && QuickCmd.find(nearCap.applyTo(full), "t0").equals("keep0")
                && QuickCmd.find(nearCap.applyTo(full), "v") == null, "capacity never evicts old entries");
        ok(QuickCmdFile.preview(nearCap.applyTo(full), raw("w=third")).refusedCapacity == 1, "full unchanged");
        for (String invalid : new String[]{"dup=x\ndup=y", "broken", "a=", "=b", "a b=c", "a=one\r\n", "a=\u202Ehide",
                "a=\u0000", "a=\u2028", "a\u200D=b", "a=b\n", "a\u00A0b=c"}) {
            ok(QuickCmdFile.preview(original, raw(invalid)) == null, "invalid file refused as a whole");
        }
        byte[] badUtf = raw("a=z"); badUtf[badUtf.length - 1] = (byte) 0xc0;
        ok(QuickCmdFile.preview(original, badUtf) == null && QuickCmdFile.encode("a=\uD83D") == null, "malformed Unicode refused");
        ok(QuickCmdFile.preview(original, new byte[QuickCmdFile.MAX_BYTES + 1]) == null, "size checked before decoding");
        ok(QuickCmdFile.preview(original, "text=not a header".getBytes(StandardCharsets.UTF_8)) == null, "versioned format only");
        ok(QuickCmdFile.preview(null, raw("a=b")) == null && QuickCmdFile.encode("malformed") == null, "unknown existing state not repaired silently");
        ok(QuickCmdFile.preview(original, QuickCmdFile.encode("")).added == 0, "empty file is no-op");
        List<String[]> found = QuickCmdFile.search(original + "\nمرحبا=سَلَامٌ", "سلام");
        ok(found.size() == 1 && found.get(0)[1].equals("سَلَامٌ"), "mark-tolerant search keeps same text");
        ok(QuickCmdFile.search(original, "MEET").get(0)[0].equals("meet"), "case-insensitive trigger and expansion");
        ok(QuickCmdFile.search(original, "").size() == 2 && QuickCmdFile.search(original, "absent").isEmpty(), "empty and no result");
        ok(QuickCmdFile.search(original, new String(new char[81])).isEmpty(), "search length bounded");
        byte[] max = new byte[QuickCmdFile.MAX_BYTES];
        ok(QuickCmdFile.readBounded(new ByteArrayInputStream(max)).length == max.length, "exact stream cap");
        ByteArrayInputStream huge = new ByteArrayInputStream(new byte[QuickCmdFile.MAX_BYTES * 2]);
        ok(QuickCmdFile.readBounded(huge) == null && huge.available() == max.length - 1, "oversized stream stopped after one probe byte");
        InputStream unusual = new InputStream() {
            int n;
            @Override public int read(byte[] b,int o,int len) { return 0; }
            @Override public int read() { return n++ < 4 ? 42 : -1; }
        };
        ok(Arrays.equals(QuickCmdFile.readBounded(unusual), new byte[]{42,42,42,42}), "zero-length read makes progress without spinning");
        System.out.println("QuickCmdFileTest: " + passed + " passed, 0 failed");
    }
}
