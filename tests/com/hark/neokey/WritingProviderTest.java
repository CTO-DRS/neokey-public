package com.hark.neokey;

import java.util.Arrays;

public final class WritingProviderTest {
    public static void main(String[] args) {
        WritingProvider local = LocalWritingProvider.INSTANCE;
        String text = "الاجتماع اليوم. الاجتماع مهم. الرجاء تأكيد الحضور.";
        check(local.summarize(text, 2).equals(Assistant.summarize(text, 2)));
        check(local.summarize(null, 3).isEmpty());
        check(local.rephrase("أبغى الرد", Assistant.RESPECTFUL).equals(Assistant.rephrase("أبغى الرد", Assistant.RESPECTFUL)));
        check(local.rephrase("شكراً", Assistant.SIMPLE).equals(Assistant.rephrase("شكراً", Assistant.SIMPLE)));
        check(Arrays.equals(local.tones("موعد الاجتماع"), Assistant.tones("موعد الاجتماع")));
        System.out.println("WritingProviderTest: 5 passed, 0 failed");
    }
    private static void check(boolean value) { if (!value) throw new AssertionError(); }
}
