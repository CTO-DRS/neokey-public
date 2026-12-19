package com.hark.neokey;

import java.util.ArrayList;
import java.util.List;

/**
 * W128 clip-digit battery: the W113/W121/W122/W124 clip smarts (tag, kind, mask, action
 * URI, OTP expiry, swap detection) read only Latin digits before W128, so an Arabic-Indic
 * one-time code never expired, an Arabic-Indic card showed in full on its clip card, and
 * an Arabic-Indic phone number offered no call action. W128 folds both Arabic-Indic digit
 * sets to Latin inside the clip path. These checks pin the new coverage AND the unchanged
 * Latin behavior, including the KeyboardView reference-identity contract for unmasked clips.
 */
public final class ClipDigitsTest {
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
        // ---------- Arabic-Indic OTP: tagged and expires (W124 gap closed) ----------
        eq("ar OTP tag", "🔑", Dialect.clipTag("٤٨٢١"));
        eq("ext-ar OTP tag", "🔑", Dialect.clipTag("۰۱۲۳۴"));
        eq("mixed digits OTP tag", "🔑", Dialect.clipTag("٤8٢1"));
        check("ar OTP spent after 11 min", Dialect.otpSpent("٤٨٢١", 11 * 60_000L, false));
        check("ar OTP fresh at 9 min", !Dialect.otpSpent("٤٨٢١", 9 * 60_000L, false));
        check("ar OTP kept survives", !Dialect.otpSpent("٤٨٢١", 60 * 60_000L, true));

        // ---------- Arabic-Indic phone: tag + call action ----------
        eq("ar phone tag", "📞", Dialect.clipTag("٠٥٥١٢٣٤٥٦٧"));
        eq("ar phone kind", "phone", Dialect.clipKind("٠٥٥١٢٣٤٥٦٧"));
        eq("ar phone uri", "tel:+966551234567", Dialect.clipUri("٠٥٥١٢٣٤٥٦٧"));
        eq("ar spaced phone uri", "tel:+966551234567", Dialect.clipUri("٠٥٥ ١٢٣ ٤٥٦٧"));
        eq("ar phone act label", "اتصال", Dialect.clipAct("٠٥٥١٢٣٤٥٦٧"));
        eq("ar 9-digit tag", "📞", Dialect.clipTag("١٢٣٤٥٦٧٨٩"));
        eq("ar 9-digit uri", "tel:123456789", Dialect.clipUri("١٢٣٤٥٦٧٨٩"));

        // ---------- Arabic-Indic card and IBAN: detected and masked (W122 gap closed) ----------
        eq("ar card kind", "card", Dialect.clipKind("٤١١١ ١١١١ ١١١١ ١١١١"));
        eq("ar card tag", "💳", Dialect.clipTag("٤١١١ ١١١١ ١١١١ ١١١١"));
        eq("ar card mask", "•••• 1111", Dialect.clipMask("٤١١١ ١١١١ ١١١١ ١١١١"));
        eq("ar iban tag", "🏦", Dialect.clipTag("SA٠٣ ٨٠٠٠ ٠٠٠٠ ٦٠٨٠ ١٠١٦ ٧٥١٩"));
        eq("ar iban mask", "SA03 •••• 7519", Dialect.clipMask("SA٠٣ ٨٠٠٠ ٠٠٠٠ ٦٠٨٠ ١٠١٦ ٧٥١٩"));
        eq("ar account kind", "account", Dialect.clipKind("١٢٣٤٥٦٧٨٩٠"));

        // ---------- Arabic-Indic number tag ----------
        eq("ar number tag", "#", Dialect.clipTag("١,٥٠٠.٧٥"));

        // ---------- W113 swap detection across digit sets ----------
        check("ar card swap 1s", Dialect.clipSwap("٤١١١ ١١١١ ١١١١ ١١١١", 1000, "٤٢٤٢ ٤٢٤٢ ٤٢٤٢ ٤٢٤٢"));
        check("ar card poisoning shape", Dialect.clipSwap("٤١١١ ١١١١ ١١١١ ١١١١", 5 * 60_000L, "٤١١١ ٩٩٩٩ ٩٩٩٩ ١١١١"));
        check("mixed-set swap latin->arabic", Dialect.clipSwap("4111 1111 1111 1111", 1000, "٤٢٤٢ ٤٢٤٢ ٤٢٤٢ ٤٢٤٢"));
        check("same value across digit sets is no swap", !Dialect.clipSwap("4111 1111 1111 1111", 1000, "٤١١١ ١١١١ ١١١١ ١١١١"));

        // ---------- Latin behavior unchanged ----------
        eq("latin OTP tag", "🔑", Dialect.clipTag("4821"));
        eq("latin phone kind", "phone", Dialect.clipKind("0551234567"));
        eq("latin card mask", "•••• 1111", Dialect.clipMask("4111 1111 1111 1111"));
        check("OTP boundary exact 10 min not spent", !Dialect.otpSpent("4821", 10 * 60_000L, false));
        check("OTP boundary 10 min + 1 ms spent", Dialect.otpSpent("4821", 10 * 60_000L + 1, false));

        // ---------- reference-identity contract (KeyboardView W122 uses == for "not masked") ----------
        String plain = "مرحبا";
        check("mask identity plain", Dialect.clipMask(plain) == plain);
        String phone = "0551234567";
        check("mask identity phone", Dialect.clipMask(phone) == phone);
        String arOtp = "٤٨٢١";
        check("mask identity ar OTP", Dialect.clipMask(arOtp) == arOtp);
        eq("plain text untagged", null, Dialect.clipTag("السلام عليكم"));

        System.out.println("ClipDigitsTest: " + passed + " passed, " + failed + " failed");
        if (!failures.isEmpty()) for (String f : failures) System.out.println("  FAIL: " + f);
        if (failed > 0) System.exit(1);
    }
}
