package com.hark.neokey;

/** Formats only the fields supplied by the writer; no placeholder, sender, or recipient is inferred. */
final class StructuredDraft {
    static final int SHORT_LIMIT = 120, BODY_LIMIT = 2000;

    static String format(String greeting, String name, String body, String closing, String signature) {
        if (tooLong(greeting, SHORT_LIMIT) || tooLong(name, SHORT_LIMIT) || tooLong(body, BODY_LIMIT)
                || tooLong(closing, SHORT_LIMIT) || tooLong(signature, SHORT_LIMIT)) return null;
        String middle = clean(body);
        if (middle.isEmpty()) return null;
        String head = join(clean(greeting), clean(name), " ");
        String foot = join(clean(closing), clean(signature), "\n");
        return join(join(head, middle, "\n\n"), foot, "\n\n");
    }

    private static boolean tooLong(String text, int max) { return text != null && text.length() > max; }
    private static String clean(String text) { return text == null ? "" : text.trim(); }
    private static String join(String a, String b, String sep) {
        return a.isEmpty() ? b : b.isEmpty() ? a : a + sep + b;
    }
    private StructuredDraft() { }
}
