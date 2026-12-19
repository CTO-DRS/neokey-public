package com.hark.neokey;

public final class StructuredDraftTest {
    public static void main(String[] args) {
        eq("أهلاً سارة\n\nموعدنا غداً.\n\nشكراً\nليلى", StructuredDraft.format("أهلاً", "سارة", "موعدنا غداً.", "شكراً", "ليلى"));
        eq("Body", StructuredDraft.format(null, "", " Body ", " ", null));
        eq("First\nsecond\n\nA", StructuredDraft.format("", "", "First\nsecond", "", "A"));
        eq("سارة\n\nالنص", StructuredDraft.format("", "سارة", "النص", "", ""));
        eq(null, StructuredDraft.format("Hello", "Sam", " \n", "", ""));
        char[] big = new char[StructuredDraft.SHORT_LIMIT + 1];
        java.util.Arrays.fill(big, 'x');
        eq(null, StructuredDraft.format(new String(big), "", "text", "", ""));
        System.out.println("StructuredDraftTest: 6 passed, 0 failed");
    }
    private static void eq(String want, String got) {
        if (want == null ? got != null : !want.equals(got)) throw new AssertionError();
    }
}
