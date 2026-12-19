package com.hark.neokey;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * W130 «مراجعة قبل الإرسال» 🔎: an explicitly invoked, read-only review of the
 * high-stakes tokens in the user's OWN draft — amounts, cards, IBANs, wallets,
 * phones, account numbers, dates — so a wrong digit is caught by an eyeball,
 * not by the keyboard. SendPreview covers what the keyboard changed; this
 * covers what the user typed, and nothing here edits or sends anything.
 *
 * Contract (pinned in SendScanTest):
 *   - Never in a sensitive field, never more than INPUT_CAP chars, read-only.
 *   - Detection is a glance list, NOT a verdict: kinds label where to look,
 *     nothing claims a value is wrong (no heuristics-as-proof).
 *   - Values are shown VERBATIM (capped): the digits are what the user must
 *     check, and the live draft shows them anyway. The W122 masking guards
 *     stored clips, not a draft being sent now.
 *   - Consecutive digit groups are reviewed as ONE value, so a spaced card or
 *     IBAN is a single line, and an IBAN head (SA03) opens its group run.
 *   - Names are out of scope: no contact access, and no heuristic can prove a name.
 */
final class SendScan {

    private SendScan() { }

    static final int INPUT_CAP = 4000;
    static final int MAX_TOKENS = 12;
    static final int MAX_SIDE = 40;
    static final int MAX_VALUE = 70;

    /** One glance item: an Arabic kind label + the draft's value (capped). */
    static final class Token {
        final String kind, shown;
        private Token(String kind, String shown) { this.kind = kind; this.shown = shown; }
    }

    /** The review list for the draft, or null in a sensitive field; empty when nothing is worth a glance. */
    static List<Token> scan(String text, boolean sensitive) {
        if (sensitive) return null;
        List<Token> out = new ArrayList<>();
        if (text == null) return out;
        String t = text.length() > INPUT_CAP ? text.substring(0, INPUT_CAP) : text;
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        String[] toks = t.split("\\s+");
        for (int i = 0; i < toks.length; i++) {
            String tok = trim(toks[i]);
            if (tok.isEmpty()) continue;
            Token found = null;
            String k = Dialect.clipKind(tok);
            if (k != null) {
                found = new Token(kindOf(k), cap(tok));
            } else if (isDate(tok)) {
                found = new Token("تاريخ", cap(tok));
            } else if (isDigitGroup(tok) || isIbanHead(tok)) {
                // gather the whole digit-group run (a spaced card, IBAN or phone) as one value
                String joined = tok;
                while (i + 1 < toks.length) {
                    String nxt = trim(toks[i + 1]);
                    if (!isDigitGroup(nxt) || joined.length() + 1 + nxt.length() > MAX_VALUE) break;
                    joined += " " + nxt;
                    i++;
                }
                String jk = Dialect.clipKind(joined);
                if (jk != null) {
                    found = new Token(kindOf(jk), cap(joined));
                } else if (isNumber(tok)) {
                    String cur = "";
                    if (i + 1 < toks.length && isCurrency(trim(toks[i + 1]))) cur = " " + trim(toks[++i]);
                    found = new Token(cur.isEmpty() ? "رقم" : "مبلغ", cap(tok + cur));
                } else if (isNumber(joined)) {
                    found = new Token("رقم", cap(joined));
                }
            } else if (isNumber(tok)) {
                String cur = "";
                if (i + 1 < toks.length && isCurrency(trim(toks[i + 1]))) cur = " " + trim(toks[++i]);
                found = new Token(cur.isEmpty() ? "رقم" : "مبلغ", cap(tok + cur));
            }
            if (found != null && seen.add(found.kind + "|" + found.shown)) {
                out.add(found);
                if (out.size() == MAX_TOKENS) break;
            }
        }
        return out;
    }

    private static String kindOf(String k) {
        if (k.equals("iban")) return "آيبان";
        if (k.equals("card")) return "بطاقة";
        if (k.equals("eth") || k.equals("btc") || k.equals("trx")) return "محفظة";
        if (k.equals("phone")) return "جوال";
        return "حساب";
    }

    /** A date shape: ١٥/١٢/١٤٤٧ or 2026-12-15 or 15.12, Latin or Arabic-Indic digits. */
    private static boolean isDate(String tok) {
        return tok.matches("^[0-9٠-٩]{1,4}[-/.][0-9٠-٩]{1,2}([-/.][0-9٠-٩]{1,4})?$");
    }

    /** One digit group of a possibly spaced value: "4111", "١٥٠٠", "7519". */
    private static boolean isDigitGroup(String tok) {
        return tok.matches("^[0-9٠-٩][0-9٠-٩-]*$");
    }

    /** An IBAN head that can open a spaced group run: "SA03". */
    private static boolean isIbanHead(String tok) {
        return tok.matches("^[A-Za-z]{2}[0-9٠-٩]{2}$");
    }

    /** A number worth a glance: 2+ digits with separators, optional + or %, e.g. 1500, ١٥٠٠, 1,500.75, 45%. */
    private static boolean isNumber(String tok) {
        if (!tok.matches("^\\+?[0-9٠-٩][0-9٠-٩.,٫٬]*[0-9٠-٩%]$")) return false;
        int d = 0;
        for (int i = 0; i < tok.length(); i++) {
            char c = tok.charAt(i);
            if ((c >= '0' && c <= '9') || (c >= '٠' && c <= '٩')) d++;
        }
        return d >= 2;
    }

    private static final String[] CURRENCIES = {"ريال", "ر.س", "SAR", "sar", "دولار", "USD", "usd", "$",
            "جنيه", "EGP", "درهم", "AED", "دينار", "يورو", "EUR", "€", "£"};

    private static boolean isCurrency(String tok) {
        for (String c : CURRENCIES) if (c.equals(tok)) return true;
        return false;
    }

    /** Strip sentence punctuation from the edges, keeping +, %, and inner separators. */
    private static String trim(String tok) {
        int s = 0, e = tok.length();
        while (s < e && "(«[\"'{،؛:!؟?…".indexOf(tok.charAt(s)) >= 0) s++;
        while (e > s && ").,،؛:»\"'!؟?…]}".indexOf(tok.charAt(e - 1)) >= 0) e--;
        return tok.substring(s, e);
    }

    private static String cap(String v) {
        return v.length() <= MAX_SIDE ? v : v.substring(0, MAX_SIDE - 1) + "…";
    }
}
