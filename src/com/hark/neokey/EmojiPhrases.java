package com.hark.neokey;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * W126 «إيموجي العبارة» (prototype, unwired): phrase-level contextual emoji.
 * EmojiHints owns single words; this prototype owns deliberately chosen
 * multi-word phrases only. Longest match wins, no match is an honest null —
 * it never guesses, never displaces a word suggestion, and is not wired into
 * the strip: wiring is a later product decision.
 */
final class EmojiPhrases {
    private EmojiPhrases() {}

    /** At most this many tail words take part in a phrase key. */
    static final int MAX_WORDS = 4;

    private static final Map<String, String> MAP = new HashMap<>();

    private static void add(String emoji, String... phrases) {
        for (String p : phrases) MAP.put(key(tokens(p)), emoji);
    }

    static {
        add("☀️", "صباح الخير", "صباح النور", "صباح الفل", "صباح الورد");
        add("🌙", "مساء الخير", "مساء النور", "رمضان كريم", "ليلة سعيدة");
        add("🤲", "الحمد لله", "ان شاء الله", "إن شاء الله", "الله يعطيك العافية", "ربي يحفظك", "الله يوفقك");
        add("😍", "ما شاء الله", "ماشاء الله", "الله يبارك");
        add("🎉", "كل عام وانت بخير", "كل عام وانتم بخير", "سنة جديدة سعيدة", "عام جديد سعيد");
        add("🥳", "عيد ميلاد سعيد", "عيد سعيد");
        add("🎂", "عيد ميلاد", "يوم ميلاد");
        add("🕌", "جمعة مباركة", "يوم الجمعة", "جمعة طيبة");
        add("🕋", "عمرة مقبولة", "حج مبرور", "الله يتقبل", "مناسك مباركة");
        add("🙏", "جزاك الله خير", "جزاك الله خيرا", "ربي يخليك", "الله يسعدك");
        add("😴", "تصبح على خير", "ليلة سعيدة تصبح", "نوم هني");
        add("📚", "توفيق الامتحان", "بكرة امتحان", "الله يوفقك بالدراسة");
        add("🎓", "مبروك التخرج", "حفل تخرج", "تخرج مبارك");
        add("🌹", "عيد الام", "عيد الأم");
        add("🌧️", "مطر غزير", "امطار الخير", "جو ممطر");
        add("🥶", "برد شديد", "جو بارد", "موجة برد");
        add("🔥", "حر شديد", "موجة حر", "جو حار");
        add("🚗", "على الطريق", "في الطريق", "طلعة برية");
        add("✈️", "في المطار", "رحلة سعيدة", "سفر مبارك");
        add("⚽", "كأس العالم", "مباراة اليوم", "دوري روشن");
        add("💰", "نزل الراتب", "راتب اليوم");
        add("💼", "اول يوم دوام", "دوام جديد");
        add("🏠", "وصلت البيت", "في البيت");
        add("🤒", "سلامتك", "لا تشوف شر", "الله يشفيك");
    }

    /** Raw text -> letter/digit tokens (norm-folded), empties dropped. */
    private static List<String> tokens(String s) {
        List<String> out = new ArrayList<>();
        for (String w : s.trim().split("\\s+")) {
            StringBuilder b = new StringBuilder(w.length());
            String n = Dictionary.norm(w);
            for (int i = 0; i < n.length(); i++) {
                char c = n.charAt(i);
                if (Character.isLetterOrDigit(c)) b.append(c);
            }
            if (b.length() > 0) out.add(b.toString());
        }
        return out;
    }

    private static String key(List<String> ts) {
        StringBuilder b = new StringBuilder();
        for (String t : ts) { if (b.length() > 0) b.append(' '); b.append(t); }
        return b.toString();
    }

    /**
     * The emoji for the longest phrase ending at the caret, or null.
     * Only runs of 2..MAX_WORDS words compete — a single trailing word stays
     * with EmojiHints by design.
     */
    static String forTail(String beforeCaret) {
        if (beforeCaret == null) return null;
        List<String> ts = tokens(beforeCaret);
        for (int n = Math.min(MAX_WORDS, ts.size()); n >= 2; n--) {
            String hit = MAP.get(key(ts.subList(ts.size() - n, ts.size())));
            if (hit != null) return hit;
        }
        return null;
    }
}
