package com.hark.neokey;

import java.util.ArrayList;
import java.util.List;

/**
 * W130 «مراجعة قبل الإرسال» battery: the read-only pre-send glance list.
 * Pins the privacy contract (sensitive fields, input cap, money masking),
 * the detection shapes (money, phone, amount+currency, date, Arabic-Indic),
 * and the no-verdict rule (plain text and single digits stay unlisted).
 */
public final class SendScanTest {
    private static int passed = 0, failed = 0;
    private static final List<String> failures = new ArrayList<>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else { failed++; failures.add(name); }
    }

    private static String kinds(List<SendScan.Token> l) {
        StringBuilder b = new StringBuilder();
        for (SendScan.Token t : l) b.append(t.kind).append('=').append(t.shown).append(';');
        return b.toString();
    }

    private static boolean has(List<SendScan.Token> l, String kind, String shown) {
        for (SendScan.Token t : l) if (t.kind.equals(kind) && t.shown.equals(shown)) return true;
        return false;
    }

    public static void main(String[] args) {
        // ---------- privacy contract ----------
        check("sensitive null", SendScan.scan("حول 1500 ريال", true) == null);
        check("null empty", SendScan.scan(null, false).isEmpty());
        check("blank empty", SendScan.scan("   ", false).isEmpty());
        check("plain text empty", SendScan.scan("السلام عليكم ورحمة الله", false).isEmpty());
        check("single digit not listed", SendScan.scan("رقم 5 فقط", false).isEmpty());

        // ---------- money shapes grouped as one value, verbatim (the draft shows them anyway) ----------
        List<SendScan.Token> card = SendScan.scan("حولت على 4111 1111 1111 1111 امس", false);
        check("spaced card one line", card.size() == 1 && has(card, "بطاقة", "4111 1111 1111 1111"));
        List<SendScan.Token> iban = SendScan.scan("SA03 8000 0000 6080 1016 7519", false);
        check("spaced iban one line", iban.size() == 1 && has(iban, "آيبان", "SA03 8000 0000 6080 1016 7519"));
        List<SendScan.Token> iban2 = SendScan.scan("حول الى SA03 8000 0000 6080 1016 7519 اليوم", false);
        check("sentence iban one line", iban2.size() == 1 && has(iban2, "آيبان", "SA03 8000 0000 6080 1016 7519"));
        List<SendScan.Token> wallet = SendScan.scan("ارسل الى 0x52908400098527886E0F7030069857D2E4169EE7 بسرعة", false);
        check("wallet in sentence capped", has(wallet, "محفظة", "0x52908400098527886E0F7030069857D2E4169…"));
        check("spaced phone grouped", has(SendScan.scan("كلم 055 123 4567", false), "جوال", "055 123 4567"));

        // ---------- phones and accounts shown verbatim ----------
        check("phone shown", has(SendScan.scan("كلم 0551234567 ضروري", false), "جوال", "0551234567"));
        check("arabic phone shown", has(SendScan.scan("كلم ٠٥٥١٢٣٤٥٦٧ ضروري", false), "جوال", "٠٥٥١٢٣٤٥٦٧"));
        check("account shown", has(SendScan.scan("حسابي 1234567890", false), "حساب", "1234567890"));

        // ---------- amounts and numbers ----------
        check("amount with currency", has(SendScan.scan("حول 1500 ريال اليوم", false), "مبلغ", "1500 ريال"));
        check("arabic amount", has(SendScan.scan("المبلغ ١٥٠٠ ريال", false), "مبلغ", "١٥٠٠ ريال"));
        check("dollar amount", has(SendScan.scan("pay 85 $ now", false), "مبلغ", "85 $"));
        check("bare number", has(SendScan.scan("رقم الطلب 482100", false), "رقم", "482100"));
        check("decimal number", has(SendScan.scan("الرصيد 1,500.75", false), "رقم", "1,500.75"));
        check("percent", has(SendScan.scan("الخصم 45%", false), "رقم", "45%"));
        check("number with sentence period", has(SendScan.scan("حولت 1500.", false), "رقم", "1500"));
        check("currency alone is not an amount", SendScan.scan("ريال سعودي", false).isEmpty());

        // ---------- dates ----------
        check("latin date", has(SendScan.scan("الموعد 2026-12-15", false), "تاريخ", "2026-12-15"));
        check("arabic date", has(SendScan.scan("الموعد ١٥/١٢/١٤٤٧", false), "تاريخ", "١٥/١٢/١٤٤٧"));
        check("short date", has(SendScan.scan("يوم 15.12", false), "تاريخ", "15.12"));

        // ---------- dedupe and order ----------
        List<SendScan.Token> dup = SendScan.scan("1500 ريال ثم 1500 ريال", false);
        check("identical tokens deduped", dup.size() == 1);
        List<SendScan.Token> two = SendScan.scan("كلم 0551234567 وحول 85 ريال", false);
        check("first-seen order", two.size() == 2 && two.get(0).kind.equals("جوال") && two.get(1).kind.equals("مبلغ"));

        // ---------- caps ----------
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 600; i++) big.append("كلمة ");
        big.append("1500 ريال");
        check("input cap keeps early tokens", has(SendScan.scan(big.toString(), false), "مبلغ", "1500 ريال"));
        StringBuilder many = new StringBuilder();
        for (int i = 0; i < 20; i++) many.append(100 + i).append(" ريال ");
        check("token cap", SendScan.scan(many.toString(), false).size() == SendScan.MAX_TOKENS);

        // ---------- no verdict on lookalikes ----------
        check("year alone is a number not a date", has(SendScan.scan("سنة 2026", false), "رقم", "2026"));
        check("word with digits unlisted", SendScan.scan("كود الاختبار abc123xyz هنا", false).isEmpty());

        System.out.println("SendScanTest: " + passed + " passed, " + failed + " failed");
        if (!failures.isEmpty()) for (String f : failures) System.out.println("  FAIL: " + f);
        if (failed > 0) System.exit(1);
    }
}
