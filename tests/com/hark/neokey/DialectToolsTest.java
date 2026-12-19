package com.hark.neokey;

import java.util.ArrayList;
import java.util.List;

/**
 * W123 «تصليح» tools battery: cleanUrl / tidy / swapDigits / clipFix / clipFixLabel.
 * These helpers run on every clipboard clip the panel offers a fix for, but had no
 * dedicated suite — DialectTest covers detectWords/tokenize only. These checks lock
 * the adversarial edges: tracker-loop stability, separator merging, fragment and
 * whitespace adjacency, NBSP handling, and the fix-priority ordering.
 */
public final class DialectToolsTest {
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
        // ---------- cleanUrl: guards ----------
        eq("cleanUrl null", null, Dialect.cleanUrl(null));
        eq("cleanUrl no url", null, Dialect.cleanUrl("نص عادي بلا رابط"));
        eq("cleanUrl url without query", null, Dialect.cleanUrl("https://example.com/page"));
        eq("cleanUrl url without trackers", null, Dialect.cleanUrl("https://example.com/p?id=7&lang=ar"));
        eq("cleanUrl query but no https", null, Dialect.cleanUrl("www.example.com/p?utm_source=a"));

        // ---------- cleanUrl: single tracker, first and not ----------
        eq("cleanUrl sole tracker first", "https://x.com/p",
                Dialect.cleanUrl("https://x.com/p?utm_source=tw"));
        eq("cleanUrl tracker after param", "https://x.com/p?id=7",
                Dialect.cleanUrl("https://x.com/p?id=7&utm_source=tw"));
        eq("cleanUrl tracker before param", "https://x.com/p?id=7",
                Dialect.cleanUrl("https://x.com/p?utm_source=tw&id=7"));
        eq("cleanUrl tracker mid chain", "https://x.com/p?a=1&b=2",
                Dialect.cleanUrl("https://x.com/p?a=1&utm_medium=x&b=2"));

        // ---------- cleanUrl: the removal loop is stable over several trackers ----------
        eq("cleanUrl two trackers", "https://x.com/p",
                Dialect.cleanUrl("https://x.com/p?si=a&utm_source=b"));
        eq("cleanUrl three trackers mixed case", "https://x.com/p?id=9",
                Dialect.cleanUrl("https://x.com/p?utm_source=a&FBCLID=zz&id=9&mc_cid=q"));
        eq("cleanUrl known ids all stripped", "https://x.com/p?keep=1",
                Dialect.cleanUrl("https://x.com/p?keep=1&utm_campaign=c&gclid=g&igshid=i&igsh=h&si=s&mc_eid=e&ref_src=r&feature=f"));

        // ---------- cleanUrl: value shapes ----------
        eq("cleanUrl empty tracker value", "https://x.com/p?a=1",
                Dialect.cleanUrl("https://x.com/p?utm_source=&a=1"));
        eq("cleanUrl value stops at space", "https://x.com/p تابع",
                Dialect.cleanUrl("https://x.com/p?utm_source=x تابع"));
        eq("cleanUrl similar name kept", null,
                Dialect.cleanUrl("https://x.com/p?session=abc"));           // "si" must not eat "session"
        eq("cleanUrl similar name kept 2", null,
                Dialect.cleanUrl("https://x.com/p?ref_srcx=1"));            // no listed tracker at all

        // ---------- cleanUrl: separators merged after removal ----------
        eq("cleanUrl double amp merged", "https://x.com/p?a=1&b=2",
                Dialect.cleanUrl("https://x.com/p?a=1&utm_m=k&&b=2"));
        eq("cleanUrl trailing amp dropped", "https://x.com/p?a=1",
                Dialect.cleanUrl("https://x.com/p?a=1&utm_m=k&"));
        eq("cleanUrl before fragment", "https://x.com/p?a=1#f",
                Dialect.cleanUrl("https://x.com/p?a=1&utm_m=k#f"));
        eq("cleanUrl sole tracker before fragment", "https://x.com/p#f",
                Dialect.cleanUrl("https://x.com/p?utm_source=a#f"));
        eq("cleanUrl tracker-like fragment value", null,
                Dialect.cleanUrl("https://x.com/p#utm_source=a"));          // no '?', untouched

        // ---------- cleanUrl: non-list params and surrounding text survive ----------
        eq("cleanUrl keeps clip text", "شوف https://x.com/p?id=7 الآن",
                Dialect.cleanUrl("شوف https://x.com/p?id=7&utm_source=a الآن"));
        eq("cleanUrl http scheme too", "http://x.com/p",
                Dialect.cleanUrl("http://x.com/p?fbclid=z"));

        // ---------- tidy: guards ----------
        eq("tidy null", null, Dialect.tidy(null));
        eq("tidy already tidy", null, Dialect.tidy("نص مرتب بلا زوائد"));
        eq("tidy empty", null, Dialect.tidy(""));

        // ---------- tidy: spacing rules ----------
        eq("tidy doubled spaces", "كلمة كلمة", Dialect.tidy("كلمة  كلمة"));
        eq("tidy tab runs", "a b", Dialect.tidy("a \t b"));
        eq("tidy NBSP run collapses", "a b", Dialect.tidy("a\u00A0\u00A0b"));
        eq("tidy space before newline", "a\nb", Dialect.tidy("a \nb"));
        eq("tidy blank line run", "a\n\nb", Dialect.tidy("a\n\n\n\nb"));
        eq("tidy edges-only is no fix", null, Dialect.tidy("  a  "));   // trim-only change offers no chip

        // ---------- tidy: space before punctuation, Arabic and Latin ----------
        eq("tidy space before Arabic comma", "هذا، ذاك", Dialect.tidy("هذا ، ذاك"));
        eq("tidy space before period", "انتهى.", Dialect.tidy("انتهى ."));
        eq("tidy space before Arabic question mark", "كيف؟", Dialect.tidy("كيف ؟"));
        eq("tidy space before semicolon", "أ؛", Dialect.tidy("أ ؛"));

        // ---------- tidy: combined mess fixed in one pass ----------
        eq("tidy combined", "مرحبا، يا صديق\n\nكيف الحال؟",
                Dialect.tidy("  مرحبا ، يا  صديق\n\n\nكيف  الحال ؟  "));

        // ---------- swapDigits: guards and both directions ----------
        eq("swapDigits null", null, Dialect.swapDigits(null));
        eq("swapDigits no digits", null, Dialect.swapDigits("بلا أرقام"));
        eq("swapDigits ar to la", "123", Dialect.swapDigits("١٢٣"));
        eq("swapDigits la to ar", "١٢٣", Dialect.swapDigits("123"));
        eq("swapDigits keeps text", "السعر ٤٥ ريال", Dialect.swapDigits("السعر 45 ريال"));
        eq("swapDigits mixed prefers ar to la", "a12", Dialect.swapDigits("a1\u0662"));
        eq("swapDigits zero edge", "٠", Dialect.swapDigits("0"));
        eq("swapDigits nine edge", "٩", Dialect.swapDigits("9"));

        // ---------- clipFix / clipFixLabel: priority order ----------
        eq("clipFix null", null, Dialect.clipFix(null));
        eq("clipFixLabel null", null, Dialect.clipFixLabel(null));
        eq("clipFix picks url over tidy", "https://x.com/p",
                Dialect.clipFix("https://x.com/p?utm_source=a"));
        eq("clipFixLabel url", "رابط نظيف",
                Dialect.clipFixLabel("https://x.com/p?utm_source=a"));
        // URL fix outranks a tidy problem in the same clip:
        eq("clipFix url beats tidy", "https://x.com/p  a",
                Dialect.clipFix("https://x.com/p?utm_source=a  a"));
        eq("clipFixLabel url over tidy", "رابط نظيف",
                Dialect.clipFixLabel("https://x.com/p?utm_source=a  a"));
        eq("clipFix picks tidy over digits", "نص 123",
                Dialect.clipFix("نص  123"));
        eq("clipFixLabel tidy", "ترتيب النص", Dialect.clipFixLabel("نص  123"));
        eq("clipFix digits last", "123", Dialect.clipFix("١٢٣"));
        eq("clipFixLabel digits ar", "١٢٣ ← 123", Dialect.clipFixLabel("١٢٣"));
        eq("clipFixLabel digits la", "123 ← ١٢٣", Dialect.clipFixLabel("123"));
        eq("clipFix plain text", null, Dialect.clipFix("نص سليم"));
        eq("clipFixLabel plain text", null, Dialect.clipFixLabel("نص سليم"));

        // ---------- gridRows ----------
        eq("gridRows exact", 2, Dialect.gridRows(6, 3));
        eq("gridRows ceil", 3, Dialect.gridRows(7, 3));
        eq("gridRows zero items", 0, Dialect.gridRows(0, 3));
        eq("gridRows zero cols", 0, Dialect.gridRows(5, 0));
        eq("gridRows single", 1, Dialect.gridRows(1, 4));

        System.out.println("DialectToolsTest: " + passed + " passed, " + failed + " failed");
        if (!failures.isEmpty()) for (String f : failures) System.out.println("  FAIL: " + f);
        if (failed > 0) System.exit(1);
    }
}
