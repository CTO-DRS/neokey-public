package com.hark.neokey;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * مولّد المتجهات الذهبية — المرحلة 2، البند C.
 *
 * يقرأ كل أصول الشحن من assets/ ويصدر docs/NQF-GOLDEN.json:
 *   - لكل أصل: الحجم + sha256 للبايتات (الدبوس — البايتات المراجَعة = البايتات المنشورة)
 *   - للأصول النصية: عدد الأسطر غير الفارغة + الفريدة (عقد القارئ النصي)
 *   - للنموذج: عدد الموترات، الميتا، لكل موتر: dtype/dims/scaleBits (بتات IEEE الخام)/
 *     crc32/sha256 للخام/تجزئة القيم منزوعة الكمّ — الأرقام التي يجب أن يطابقها
 *     أي قارئ مكتوب من المواصفة (Swift مثلاً) بت-لطرف.
 *
 * S1 (Day 3) — وضع ثانٍ: `java MakeGolden calls [tests/golden/K1.json]` يلتقط
 * مخرجات دفعة K1 (أصناف الموجة الأولى قبل تحويلها Java→Kotlin) على متجهات
 * حتمية ثابتة (مدخلات مرجعية + عينات من testsets المختومة) — الذهب من الكود
 * القديم لا من الخيال (المخطط §5.3). الخرج بلا طابع زمن: نفس الشجرة = نفس
 * البايتات، وبوابة ci/equivalence_gate.sh تقارن الشجرة الحية به حرفياً.
 *
 * تشغيل: java -cp build/test com.hark.neokey.MakeGolden            (المتجهات — من جذر المشروع)
 *         java -cp build/test com.hark.neokey.MakeGolden calls tests/golden/K1.json
 *
 * (S1: الصنف انتقل إلى حزمة المشروع ليقرأ أصناف K1 ذات الوصول الحزمي —
 *  لا سكربت يستدعي الاسم الافتراضي القديم، والرأس يوثق الاستدعاء الجديد.)
 */
public final class MakeGolden {

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("calls")) {
            captureK1(args.length > 1 ? args[1] : "tests/golden/K1.json");
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"spec\": \"NQF v1\",\n");
        sb.append("  \"contract\": \"docs/NQF-PORT.md\",\n");
        sb.append("  \"generatedAt\": \"").append(java.time.Instant.now().toString()).append("\",\n");
        sb.append("  \"assets\": {\n");

        File dir = new File("assets");
        File[] files = dir.listFiles();
        Arrays.sort(files);
        Set<String> textNames = new HashSet<>(Arrays.asList(
                "ar.txt", "ar_gulf.txt", "ar_hijazi.txt", "ar_najdi.txt", "en.txt",
                "bigram_ar_base.txt", "emoji_kw.txt", "testset_ar.txt", "testset_dialects.txt",
                "testset_en.txt", "testset_switch.txt", "ui_en.txt"));

        boolean first = true;
        byte[] model = null;
        for (File f : files) {
            byte[] b = Files.readAllBytes(f.toPath());
            String sha = NqfPort.sha256Hex(b);
            if (!first) sb.append(",\n");
            first = false;
            sb.append("    \"").append(f.getName()).append("\": {\"bytes\": ").append(b.length)
              .append(", \"sha256\": \"").append(sha).append("\"");
            if (textNames.contains(f.getName())) {
                java.util.List<String> lines = NqfPort.readTextLines(b);
                Set<String> uniq = new HashSet<>(lines);
                sb.append(", \"lines\": ").append(lines.size()).append(", \"unique\": ").append(uniq.size());
            }
            sb.append(" }");
            if (f.getName().equals("nnet_ar.nqf")) model = b;
        }
        sb.append("\n  },\n");

        if (model == null) { System.err.println("assets/nnet_ar.nqf not found"); System.exit(1); }
        NQF.File f = NQF.read(model);
        NqfPort.Port p = NqfPort.read(model);
        sb.append("  \"model\": {\n");
        sb.append("    \"file\": \"nnet_ar.nqf\",\n    \"bytes\": ").append(model.length).append(",\n");
        sb.append("    \"tensorCount\": ").append(f.tensorCount()).append(",\n");
        sb.append("    \"metaLen\": ").append(p.metaLen).append(",\n");
        sb.append("    \"dirBytes\": ").append(p.dirBytes).append(",\n");
        sb.append("    \"paramsQ8\": ").append(p.paramsQ8()).append(",\n");
        sb.append("    \"tensors\": [\n");
        java.util.List<String> names = f.names();
        java.util.Collections.sort(names);
        for (int i = 0; i < names.size(); i++) {
            NQF.Tensor t = f.tensor(names.get(i));
            byte[] raw = t.dtype == NQF.DT_Q8 ? t.q8 : f32Bytes(t.f32);
            sb.append("      {\"name\": \"").append(t.name).append("\", \"dtype\": ").append(t.dtype)
              .append(", \"dims\": ").append(dimsJson(t.dims))
              .append(", \"scaleBits\": ").append(Float.floatToIntBits(t.scale))
              .append(", \"crc32\": ").append(crcUnsigned(raw))
              .append(", \"sha256\": \"").append(NqfPort.sha256Hex(raw)).append("\"")
              .append(", \"deqSha256\": \"").append(NqfPort.digestDeqRaw(raw, t.dtype, t.scale)).append("\"")
              .append("}").append(i < names.size() - 1 ? "," : "").append("\n");
        }
        sb.append("    ]\n  }\n}\n");
        Files.write(new File("docs/NQF-GOLDEN.json").toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
        System.out.println("golden written: assets=" + (files.length) + " tensors=" + f.tensorCount()
                + " paramsQ8=" + p.paramsQ8() + " bytes=" + model.length);
    }

    // ============================================================ S1: K1 calls mode

    /** السطر الحتمي لقيمة ملتقطة — ∅ للـ null، الثوابت كنص. */
    private static String v(String s) { return s == null ? "∅" : s; }

    private static String v(Boolean b) { return b == null ? "∅" : b.toString(); }

    private static String v(int[] a) {
        if (a == null) return "∅";
        StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < a.length; i++) b.append(a[i]).append(i < a.length - 1 ? "," : "");
        return b.append("]").toString();
    }

    private static String vSpans(List<int[]> spans) {
        if (spans == null) return "∅";
        StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < spans.size(); i++) b.append(v(spans.get(i))).append(i < spans.size() - 1 ? "," : "");
        return b.append("]").toString();
    }

    private static String v(String[] a) {
        if (a == null) return "∅";
        StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < a.length; i++) b.append(a[i] == null ? "∅" : a[i]).append(i < a.length - 1 ? "," : "");
        return b.append("]").toString();
    }

    private static String v(char c) { return String.valueOf(c); }

    private static String v(List<String> l) {
        if (l == null) return "∅";
        StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < l.size(); i++) b.append(l.get(i)).append(i < l.size() - 1 ? "," : "");
        return b.append("]").toString();
    }

    private static List<String> assetLines(String name, int max) throws Exception {
        List<String> out = new ArrayList<>();
        File f = new File("assets/" + name);
        if (!f.isFile()) return out;
        for (String line : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) {
            String t = line.trim();
            if (t.isEmpty()) continue;
            out.add(t);
            if (max > 0 && out.size() >= max) break;
        }
        return out;
    }

    private static void captureK1(String outPath) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"spec\": \"NK-GOLDEN-K1 v2\",\n");
        sb.append("  \"origin\": \"captured from the pre-conversion Java tree (S1 Day 3, blueprint 5.3) — the gold is the old code, never the imagination; v2 extends the capture to the K1-completion batch (StripAccept, EmojiHints, Writer, OTPShield) captured from their pre-conversion Java — the K1 entries ride along byte-identical because the live tree reproduces them (the gate's own law)\",\n");
        sb.append("  \"contract\": \"ci/equivalence_gate.sh — the live tree must reproduce every output byte-exact\",\n");
        sb.append("  \"excluded\": {\n");
        sb.append("    \"TextTools.todayArabic\": \"live clock + android.icu — JVM-nondeterministic; parity carried by compile + call-shape\",\n");
        sb.append("    \"TextTools.convertDate\": \"live calendar + android.icu — JVM-nondeterministic; parity carried by compile + call-shape\",\n");
        sb.append("    \"Exceptions.add(null-list, word)\": \"outside the used surface (callers pass real lists) — the Java enhanced-for NPE is environment-shaped, not contract\"\n");
        sb.append("  },\n");
        sb.append("  \"classes\": {\n");

        // ---- Engine.Ctx: the normalization + privacy toString ------------------
        sb.append("    \"Engine.Ctx\": {\n");
        {
            List<String> vals = new ArrayList<>();
            vals.add(v(new Engine.Ctx(null, null, null).toString()));
            vals.add(v(new Engine.Ctx("", "", "").toString()));
            vals.add(v(new Engine.Ctx("abc", "de", "f").toString()));
            vals.add(v(new Engine.Ctx("مرحبا", "بك", "سلام").toString()));
            Engine.Ctx c = new Engine.Ctx(null, "prev1", null);
            vals.add(v(Boolean.toString(c.prev2.isEmpty() && c.prev1.equals("prev1") && c.composing.isEmpty())));
            for (int i = 0; i < vals.size(); i++)
                sb.append("      \"case-").append(i).append("\": \"").append(vals.get(i)).append("\"").append(i < vals.size() - 1 ? "," : "").append("\n");
        }
        sb.append("    },\n");

        // ---- Engine.Cand: equality/hash/toString/normalization -----------------
        sb.append("    \"Engine.Cand\": {\n");
        {
            List<String> vals = new ArrayList<>();
            Engine.Cand a = new Engine.Cand("سلام", "dict");
            vals.add(v(a.toString()));
            vals.add(v(Boolean.toString(a.equals(new Engine.Cand("سلام", "dict")))));
            vals.add(v(Boolean.toString(a.equals(new Engine.Cand("سلام", "root")))));
            vals.add(v(Boolean.toString(a.equals(new Engine.Cand("سلامة", "dict")))));
            vals.add(v(Boolean.toString(a.equals("سلام"))));
            vals.add(v(Boolean.toString(a.equals(null))));
            vals.add(v(Boolean.toString(a.hashCode() == new Engine.Cand("سلام", "dict").hashCode())));
            Engine.Cand n = new Engine.Cand(null, null);
            vals.add(v(Boolean.toString(n.text.isEmpty() && n.source.isEmpty())));
            for (int i = 0; i < vals.size(); i++)
                sb.append("      \"case-").append(i).append("\": \"").append(vals.get(i)).append("\"").append(i < vals.size() - 1 ? "," : "").append("\n");
        }
        sb.append("    },\n");

        // ---- Engines: strict registration + fail-closed dispatch ---------------
        sb.append("    \"Engines\": {\n");
        {
            List<String> vals = new ArrayList<>();
            final String[][] fixed = {{"أول"}, {"ثانٍ", "مشترك"}};
            Engines.set();
            for (Engine e : new Engine[]{
                    fixedEngine("e1", fixed[0]), fixedEngine("e2", fixed[1])}) { }
            Engines.set(fixedEngine("e1", fixed[0]), fixedEngine("e2", fixed[1]));
            vals.add(v(v(Engines.ids())));
            // strict refusals — the message is the contract, the registry untouched
            vals.add(v(refusal(new Runnable() { public void run() { Engines.set((Engine) null); } })));
            vals.add(v(refusal(new Runnable() { public void run() { Engines.set(fixedEngine("  ", fixed[0])); } })));
            vals.add(v(refusal(new Runnable() { public void run() { Engines.set(fixedEngine("e1", fixed[0])); } })));
            vals.add(v(v(Engines.ids())));   // registry untouched after every refusal
            // dispatch grid — deterministic contexts + limits
            Engine.Ctx[] ctxs = {
                    new Engine.Ctx(null, null, "سلام"),
                    new Engine.Ctx("قال", "المستخدم", "كتابة"),
                    new Engine.Ctx(null, null, null)};
            int[] limits = {100, 1, 0, -1};
            for (int ci = 0; ci < ctxs.length; ci++) {
                for (int li = 0; li < limits.length; li++) {
                    long before = Engines.failures();
                    Engine.Cand[] r = Engines.run(ctxs[ci], limits[li]);
                    long d = Engines.failures() - before;
                    StringBuilder texts = new StringBuilder("[");
                    StringBuilder sources = new StringBuilder("[");
                    for (int i = 0; i < r.length; i++) {
                        texts.append(r[i].text).append(i < r.length - 1 ? "," : "");
                        sources.append(r[i].source).append(i < r.length - 1 ? "," : "");
                    }
                    texts.append("]");
                    sources.append("]");
                    vals.add("texts=" + texts + "|sources=" + sources + "|failuresDelta=" + d);
                }
            }
            // containment: thrower / nuller / holes / flood / dedupe across engines
            Engines.set(fixedEngine("ok", new String[]{"سليم"}), throwingEngine("bad"), nullReturningEngine("nuller"),
                    holesEngine("holes"), floodEngine("flood", 14), fixedEngine("dupe", new String[]{"سليم"}));
            long before = Engines.failures();
            Engine.Cand[] r = Engines.run(new Engine.Ctx(null, null, "سليم"), 100);
            StringBuilder texts = new StringBuilder("[");
            StringBuilder sources = new StringBuilder("[");
            for (int i = 0; i < r.length; i++) {
                texts.append(r[i].text).append(i < r.length - 1 ? "," : "");
                sources.append(r[i].source).append(i < r.length - 1 ? "," : "");
            }
            texts.append("]");
            sources.append("]");
            vals.add("containment|texts=" + texts + "|sources=" + sources + "|failuresDelta=" + (Engines.failures() - before));
            Engines.set();   // leave the registry empty — the dispatcher ships empty by law
            vals.add(v(v(Engines.ids())));
            for (int i = 0; i < vals.size(); i++)
                sb.append("      \"case-").append(i).append("\": \"").append(esc(vals.get(i))).append("\"").append(i < vals.size() - 1 ? "," : "").append("\n");
        }
        sb.append("    },\n");

        // ---- ArabicFixes: the exact wrong→right table + no over-correction ----
        sb.append("    \"ArabicFixes\": {\n");
        {
            List<String> vals = new ArrayList<>();
            String[] wrong = {"انشالله", "انشاءالله", "إنشاءالله", "انشاالله", "انشاللة", "ان شاءالله", "إنشالله",
                    "ماشاءالله", "ماشالله", "مشاءالله", "ماشاالله", "مشالله", "الحمدلله", "الحمدللة", "الحمدالله",
                    "جزاكالله", "جزاكاللهخير", "باركالله", "باركاللهفيك", "السلامعليكم", "لااله", "لاإلهإلاالله",
                    "لاكن", "لاكنه", "هاذا", "هاذه", "ذالك", "هاكذا", "طبعن", "طبعا", "شكرن", "شكرا",
                    "اهلن", "اهلا", "عفون", "عفوا", "ايضن", "ايضا", "جدن", "جدا", "دائمن", "دايما", "دائما",
                    "ابدن", "ابدا", "اسف", "انا", "الى", "اذا", "امس", "احسن", "اكيد", "انسان", "مسئول", "مسؤل",
                    "شيئ", "اصدقاء"};
            for (String w : wrong) vals.add(v(ArabicFixes.fix(w)));
            String[] legal = {"سلام", "هذا", "شكراً", "مستخدم", "إنشاء", "الله"};
            for (String w : legal) vals.add(v(ArabicFixes.fix(w)));
            vals.add(v(ArabicFixes.fix("")));
            vals.add(v(ArabicFixes.fix("ا")));
            vals.add(v(ArabicFixes.fix("انشالله ")));   // spaced-out form: not a table key — no over-correction
            int n = 0;
            for (String line : assetLines("testset_ar.txt", 100)) {
                String word = line.split(" ")[0];
                if (word.isEmpty()) continue;
                vals.add(v(ArabicFixes.fix(word)));
                if (++n >= 100) break;
            }
            for (int i = 0; i < vals.size(); i++)
                sb.append("      \"case-").append(i).append("\": \"").append(esc(vals.get(i))).append("\"").append(i < vals.size() - 1 ? "," : "").append("\n");
        }
        sb.append("    },\n");

        // ---- ClipNorm ----------------------------------------------------------
        sb.append("    \"ClipNorm\": {\n");
        {
            List<String> vals = new ArrayList<>();
            String[] ofInputs = {"السَّلام عليكم", "مرحباً123٤٥", "مُحَمَّـد", "‌‍‏‎", "Peace peace PEACE", "", "خَالِد"};
            for (String s : ofInputs) vals.add(v(ClipNorm.of(s)));
            vals.add(v(ClipNorm.of(null)));
            String[] raws = {"قال: السَّلام عليكم. السلام!", "السلامُ في سلام", "العدد ١٢٣٤ والعدد ٤٣٢١", "peace PEACE"};
            String[] qs = {"سلام", "عدد", "1234", "peace"};
            for (String raw : raws) for (String q : qs) vals.add(v(ClipNorm.find(raw, q)));
            vals.add(v(ClipNorm.find(null, "سلام")));
            vals.add(v(ClipNorm.find("نص", null)));
            vals.add(v(ClipNorm.find("نص", "")));
            char[] chars = {'أ', 'إ', 'آ', 'ٱ', 'ى', 'ة', 'ؤ', 'ئ', 'ا', 'ب', 'َ', 'ُ', 'ِ', 'ّ', 'ْ', 'ـ',
                    '٠', '٤', '۹', 'A', 'b', '5'};
            for (char c : chars) vals.add(v(Boolean.toString(ClipNorm.isMark(c))) + "|" + v(ClipNorm.fold(c)));
            for (int i = 0; i < vals.size(); i++)
                sb.append("      \"case-").append(i).append("\": \"").append(esc(vals.get(i))).append("\"").append(i < vals.size() - 1 ? "," : "").append("\n");
        }
        sb.append("    },\n");

        // ---- ClipText ----------------------------------------------------------
        sb.append("    \"ClipText\": {\n");
        {
            List<String> vals = new ArrayList<>();
            String doc = "قال: السَّلام عليكم. السلام! سلام, سلام and سلام. سلامة peace PEACE Peace 123٤٥";
            vals.add(vSpans(ClipText.findAll(doc, "السلام", false, false, true)));
            vals.add(vSpans(ClipText.findAll(doc, "السلام", true, false, false)));
            vals.add(vSpans(ClipText.findAll(doc, "peace", true, false, false)));
            vals.add(vSpans(ClipText.findAll(doc, "peace", false, false, false)));
            vals.add(vSpans(ClipText.findAll(doc, "سلام", false, true, true)));
            vals.add(vSpans(ClipText.findAll(doc, "سلام", false, false, true)));
            vals.add(vSpans(ClipText.findAll(doc, "Peace", false, true, false)));
            vals.add(vSpans(ClipText.findAll(doc, "", false, false, false)));
            vals.add(vSpans(ClipText.findAll(null, "سلام", false, false, true)));
            List<int[]> spans = ClipText.findAll(doc, "peace", false, false, false);
            vals.add(v(ClipText.replaceSpans(doc, spans, "سلام")));
            String[] tidies = {"  أهلاً   بالعالم  \n\n\nسطر\tثانٍ  ", "أ\n\nب", "\n\n أ \n\n\n", "single",
                    "a\n\n\nb\n\n\nc", "  x  \n  y  "};
            for (String t : tidies) vals.add(v(ClipText.tidy(t)));
            vals.add(v(ClipText.tidy("")));
            vals.add(v(ClipText.tidy(null)));
            String[] cnts = {"سطر 😀\nline two", "one two\nthree", "😀😀", " "};
            for (String t : cnts) vals.add(v(ClipText.counts(t)));
            vals.add(v(ClipText.counts(null)));
            vals.add(v(ClipText.stripMarks("مُحَمَّد")));
            vals.add(v(ClipText.stripMarks("مـحمد")));
            for (int i = 0; i < vals.size(); i++)
                sb.append("      \"case-").append(i).append("\": \"").append(esc(vals.get(i))).append("\"").append(i < vals.size() - 1 ? "," : "").append("\n");
        }
        sb.append("    },\n");

        // ---- NumSmart ----------------------------------------------------------
        sb.append("    \"NumSmart\": {\n");
        {
            List<String> vals = new ArrayList<>();
            for (String s : new String[]{"", "12٣4", "٠١٢", "abc", "  42  "}) vals.add(v(NumSmart.normalizeDigits(s)));
            vals.add(v(NumSmart.normalizeDigits(null)));
            for (String s : new String[]{"", "12٣4", "abc", "321"}) vals.add(v(NumSmart.toArabicIndic(s)));
            vals.add(v(NumSmart.toArabicIndic(null)));
            for (long n : new long[]{0, 9, 99, 999, 1000, 1234567, -98765, 1000000}) vals.add(v(NumSmart.groupArabic(n)));
            for (String s : new String[]{"1234.5", "٠٫٥", ".5", "5.", "", "abc", "1.2.3", "  42  ", "00012.3400"})
                vals.add(v(NumSmart.decimalArabic(s)));
            vals.add(v(NumSmart.decimalArabic(null)));
            String[][] cur = {{"1234.5", "SAR"}, {"0", "USD"}, {"٧٫٢٥", "AED"}, {"12", "EGP"}, {"9", "MAD"}, {"3", "DZD"}, {"1", "XYZ"}, {"bad", "SAR"}};
            for (String[] c : cur) vals.add(v(NumSmart.formatCurrency(c[0], c[1])));
            for (String code : new String[]{"SAR", "USD", "EGP", "AED", "MAD", "DZD", "EUR", "sar", ""}) vals.add(v(NumSmart.currencySymbol(code)));
            vals.add(v(NumSmart.currencySymbol(null)));
            for (String s : new String[]{"45.2", "٠٫٥", "", "x"}) vals.add(v(NumSmart.formatPercent(s)));
            vals.add(v(NumSmart.formatPercent(null)));
            for (int hy = 1400; hy <= 1429; hy++) {
                vals.add(v(Boolean.toString(NumSmart.isLeapH(hy))));
                for (int hm = 1; hm <= 12; hm++) vals.add(v(Integer.toString(NumSmart.lenMonthH(hy, hm))));
            }
            List<String> hijris = new ArrayList<>();
            for (int y = 1920; y <= 2100; y++) for (int m : new int[]{1, 6, 12}) for (int d : new int[]{1, 15}) {
                NumSmart.Hijri h = NumSmart.toHijri(y, m, d);
                String hv = h == null ? "null" : h.hy + "/" + h.hm + "/" + h.hd;
                vals.add(y + "-" + m + "-" + d + "=" + hv);
                hijris.add(hv);
            }
            vals.add("1979-11-16=" + (NumSmart.toHijri(1979, 11, 16) == null ? "null" : NumSmart.toHijri(1979, 11, 16).display()));
            vals.add("1919-12-31=" + (NumSmart.toHijri(1919, 12, 31) == null ? "null" : "out"));
            vals.add("2101-01-01=" + (NumSmart.toHijri(2101, 1, 1) == null ? "null" : "out"));
            for (String hv : hijris) {
                if (hv.equals("null")) continue;
                String[] p = hv.split("/");
                int[] g = NumSmart.hijriToGregorian(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
                vals.add("rt:" + hv + "=" + (g == null ? "null" : g[0] + "/" + g[1] + "/" + g[2]));
            }
            for (int i = 0; i < vals.size(); i++)
                sb.append("      \"case-").append(i).append("\": \"").append(esc(vals.get(i))).append("\"").append(i < vals.size() - 1 ? "," : "").append("\n");
        }
        sb.append("    },\n");

        // ---- SmartSwitch -------------------------------------------------------
        sb.append("    \"SmartSwitch\": {\n");
        {
            List<String> vals = new ArrayList<>();
            List<List<String>> windows = new ArrayList<>();
            for (String line : assetLines("testset_dialects.txt", 15)) windows.add(Arrays.asList(line.split(" ")));
            String[] modes = {"off", "msa", "auto", "hijazi", "najdi", "gulf", "bogus"};
            for (List<String> w : windows) for (String m : modes) {
                SmartSwitch.Decision d = SmartSwitch.decide(w, m);
                vals.add(d.dictId + "|" + v(d.dialect) + "|" + d.evidence + "|" + d.reason + "|" + Boolean.toString(d.dialectActive()) + "|" + d.toString());
            }
            for (String m : modes) {
                SmartSwitch.Decision d = SmartSwitch.decide(null, m);
                vals.add("null-win|" + d.dictId + "|" + v(d.dialect) + "|" + d.evidence + "|" + d.reason);
                SmartSwitch.Decision e = SmartSwitch.decide(new ArrayList<String>(), m);
                vals.add("empty-win|" + e.dictId + "|" + v(e.dialect) + "|" + e.evidence + "|" + e.reason);
            }
            SmartSwitch.Decision n = SmartSwitch.decide(null, null);
            vals.add("null-null|" + n.dictId + "|" + v(n.dialect) + "|" + n.evidence + "|" + n.reason);
            for (String m : new String[]{"off", "msa", "auto", "hijazi", "najdi", "gulf", "bogus", "", null}) vals.add(v(Boolean.toString(SmartSwitch.validMode(m))));
            for (String d : new String[]{"hijazi", "najdi", "gulf", "msa", "", null}) vals.add(v(SmartSwitch.dictFor(d)));
            for (int i = 0; i < vals.size(); i++)
                sb.append("      \"case-").append(i).append("\": \"").append(esc(vals.get(i))).append("\"").append(i < vals.size() - 1 ? "," : "").append("\n");
        }
        sb.append("    },\n");

        // ---- Exceptions --------------------------------------------------------
        sb.append("    \"Exceptions\": {\n");
        {
            List<String> vals = new ArrayList<>();
            for (String p : new String[]{"abc\u0001مشكله\u0001اكيد", "", "\u0001\u0001\u0001", "a\u0001\u0001a\u0001b", "واحد", "مشكله\u0001مشكلة"})
                vals.add(v(v(Exceptions.parse(p))));
            vals.add(v(v(Exceptions.parse(null))));
            List<String> l = Exceptions.parse("abc\u0001مشكله\u0001اكيد");
            vals.add(v(Exceptions.serialize(l)));
            vals.add(v(Exceptions.serialize(new ArrayList<String>())));
            vals.add(v(Exceptions.serialize(null)));
            List<String> l2 = Exceptions.add(new ArrayList<>(Arrays.asList("مشكله")), "مشكلة");
            vals.add(v(v(l2)));
            List<String> l3 = Exceptions.add(new ArrayList<>(Arrays.asList("old1", "old2")), "اكيد");
            vals.add(v(v(l3)));
            List<String> l4 = new ArrayList<>();
            for (int i = 0; i < Exceptions.CAP + 5; i++) l4 = Exceptions.add(l4, "w" + i);
            vals.add("cap|" + l4.size() + "|first=" + l4.get(0) + "|last=" + l4.get(l4.size() - 1));
            vals.add(v(Boolean.toString(Exceptions.add(l2, null) == l2)));
            vals.add("add-empty|" + Exceptions.add(l2, "").size());
            vals.add(v(v(Exceptions.remove(Exceptions.parse("مشكله\u0001اكيد"), "مشكلة"))));
            vals.add(v(v(Exceptions.remove(Exceptions.parse("مشكله\u0001اكيد"), "اكيد"))));
            vals.add(v(Exceptions.remove(null, "اكيد") == null ? "null" : "list"));
            vals.add(v(Exceptions.remove(Exceptions.parse("abc"), "") == null ? "null" : "list"));
            vals.add(v(Boolean.toString(Exceptions.shouldSkip("مشكلة", Exceptions.parse("مشكله\u0001اكيد")))));
            vals.add(v(Boolean.toString(Exceptions.shouldSkip("سلام", Exceptions.parse("مشكله\u0001اكيد")))));
            vals.add(v(Boolean.toString(Exceptions.shouldSkip(null, Exceptions.parse("abc")))));
            vals.add(v(Boolean.toString(Exceptions.shouldSkip("abc", null))));
            for (String p : new String[]{"abc\u0001مشكله\u0001اكيد", "", null, "واحد"}) vals.add(Integer.toString(Exceptions.count(p)));
            for (int i = 0; i < vals.size(); i++)
                sb.append("      \"case-").append(i).append("\": \"").append(esc(vals.get(i))).append("\"").append(i < vals.size() - 1 ? "," : "").append("\n");
        }
        sb.append("    },\n");

        // ---- TextTools (todayArabic/convertDate excluded — see the header note) --
        sb.append("    \"TextTools\": {\n");
        {
            List<String> vals = new ArrayList<>();
            for (String s : new String[]{"hello world", "السلام عليكم", "lshtm l,gdm", "hjvfd;h dhg", "123", "mixed نص text", ""})
                vals.add(v(TextTools.fixLayout(s)));
            for (String e : new String[]{"2+3", "2+3*4", "(2+3)*4", "10/4", "1/0", "2^10", "50%", "١٢+٣٠", "٢٫٥×٤",
                    "1,000+5", "abc+", "3.5.2", "-5+2", "+3", "()", "2*", "2%0", "100-200-300", "2 + 3 =", "1.5%2"})
                vals.add(v(TextTools.evaluate(e, false)) + "|" + v(TextTools.evaluate(e, true)));
            for (String s : new String[]{"abc 123", "١٢٣", "a1ب2٣", "abc"}) vals.add(v(TextTools.swapDigits(s)));
            for (String s : new String[]{"hello world", "Hello World", "HELLO WORLD", "camelCase", "a", "", "one two THREE"})
                vals.add(v(TextTools.cycleCase(s)));
            for (String s : new String[]{"احسب 12+3=", "احسب 45*2", "12+3= نص", "text 2+2", "=12+1", "أهلا", "12+ "})
                vals.add(v(TextTools.trailingExpr(s)));
            for (String s : new String[]{"12.5", "a1", "3.14"}) vals.add(v(TextTools.toArabicDigits(s)));
            for (int i = 0; i < vals.size(); i++)
                sb.append("      \"case-").append(i).append("\": \"").append(esc(vals.get(i))).append("\"").append(i < vals.size() - 1 ? "," : "").append("\n");
        }
        sb.append("    },\n");

        // ---- StripAccept: the honest unknown-bucket law (W61, K1-completion) ----
        sb.append("    \"StripAccept\": {\n");
        {
            List<String> vals = new ArrayList<>();
            StripAccept a = new StripAccept();
            vals.add(v("fresh: total=" + a.total() + " unknown=" + a.count("mystery")));
            a.accept("personal"); a.accept("root"); a.accept("clip"); a.accept("clip");
            vals.add(v("counts: personal=" + a.count("personal") + " root=" + a.count("root") + " clip=" + a.count("clip") + " strip=" + a.count("strip")));
            vals.add(v("total=" + a.total()));
            a.accept(null); a.accept(""); a.accept("mystery"); a.accept("strip");
            vals.add(v("honest: strip=" + a.count("strip") + " mystery=" + a.count("mystery") + " total=" + a.total()));
            vals.add(v(a.serialize().replace("\n", "|")));
            a.wipe();
            vals.add(v("wipe: len=" + a.serialize().length() + " total=" + a.total()));
            StripAccept p = StripAccept.parse("personal\t3\n# comment\nmystery\t9\nroot\t-1\nclip\t  5 \nb\nmalformed");
            vals.add(v("parse: personal=" + p.count("personal") + " clip=" + p.count("clip") + " mystery=" + p.count("mystery") + " total=" + p.total()));
            vals.add(v("parse-empty: len=" + StripAccept.parse("").serialize().length() + " null-total=" + StripAccept.parse(null).total()));
            AdaptEngine eng = new AdaptEngine();
            p.feed(null, "x", 1); p.feed(eng, null, 1); p.feed(eng, "", 1);
            vals.add(v("feed-nullpaths: total=" + p.total()));
            for (int i = 0; i < vals.size(); i++)
                sb.append("      \"case-").append(i).append("\": \"").append(esc(vals.get(i))).append("\"").append(i < vals.size() - 1 ? "," : "").append("\n");
        }
        sb.append("    },\n");

        // ---- EmojiHints: the normalized-word emoji map (K1-completion) ----------
        sb.append("    \"EmojiHints\": {\n");
        {
            List<String> vals = new ArrayList<>();
            String[] qs = {"حب", "احبك", "شكراً", "مشكور", "مبارك", "coffee", "LOL", "Hahaha", "صباح الخير", "خلاص", "كشخة", "عمرة", "اخر الدنيا", "", "   ", "zzz"};
            for (String q : qs) vals.add(v(EmojiHints.forWord(q)));
            vals.add(v(EmojiHints.forWord(null)));
            for (int i = 0; i < vals.size(); i++)
                sb.append("      \"case-").append(i).append("\": \"").append(esc(vals.get(i))).append("\"").append(i < vals.size() - 1 ? "," : "").append("\n");
        }
        sb.append("    },\n");

        // ---- Writer: the strict template-bank interpreter (K1-completion) ---------
        // IllegalStateException is its own refusal shape (the not_loaded law) —
        // captured here, not through refusal() which carries IllegalArgumentException.
        sb.append("    \"Writer\": {\n");
        {
            List<String> vals = new ArrayList<>();
            try {
                Writer.variants(0, 0);
                vals.add(v("NO-THROW (gate must bite — the not_loaded law broke)"));
            } catch (IllegalStateException e) { vals.add(v("not_loaded: " + e.getMessage())); }
            vals.add(v(refusal(new Runnable() { public void run() { Writer.init("A\t0\t0".getBytes(StandardCharsets.UTF_8)); } })));
            vals.add(v(refusal(new Runnable() { public void run() { Writer.init("X\t0\t0\thello".getBytes(StandardCharsets.UTF_8)); } })));
            vals.add(v(refusal(new Runnable() { public void run() { Writer.init("A\tx\t0\thello".getBytes(StandardCharsets.UTF_8)); } })));
            vals.add(v(refusal(new Runnable() { public void run() { Writer.init("A\t7\t0\thello".getBytes(StandardCharsets.UTF_8)); } })));
            vals.add(v(refusal(new Runnable() { public void run() { Writer.init("A\t0\t0\t".getBytes(StandardCharsets.UTF_8)); } })));
            vals.add(v(refusal(new Runnable() { public void run() { Writer.init("A\t0\t1\thello".getBytes(StandardCharsets.UTF_8)); } })));
            vals.add(v(refusal(new Runnable() { public void run() { Writer.init("A\t0\t0\ta\nA\t0\t0\tb".getBytes(StandardCharsets.UTF_8)); } })));
            vals.add(v(refusal(new Runnable() { public void run() { Writer.init("A\t0\t0\ta\nA\t0\t1\tb\nA\t0\t2\tc\nA\t0\t3\td".getBytes(StandardCharsets.UTF_8)); } })));
            try {
                Writer.compose(4, 2, 0, null, null, null, 0);
                vals.add(v("NO-THROW (gate must bite — the not_loaded law broke)"));
            } catch (IllegalStateException e) { vals.add(v("still-not-loaded: " + e.getMessage())); }
            final byte[] bank = Files.readAllBytes(new File("assets/writer_templates.txt").toPath());
            String[] bl = new String(bank, StandardCharsets.UTF_8).split("\n", -1);
            int last = -1;
            for (int i = bl.length - 1; i >= 0; i--) if (!bl[i].isEmpty() && bl[i].charAt(0) != '#') { last = i; break; }
            final StringBuilder oneLess = new StringBuilder();
            for (int i = 0; i < bl.length; i++) if (i != last) oneLess.append(bl[i]).append('\n');
            vals.add(v(refusal(new Runnable() { public void run() { Writer.init(oneLess.toString().getBytes(StandardCharsets.UTF_8)); } })));
            Writer.init(bank);
            StringBuilder vb = new StringBuilder();
            for (int c = 0; c < 7; c++) vb.append(Writer.variants(c, 0)).append('/').append(Writer.variants(c, 1)).append(' ');
            vals.add(v("variants: " + vb.toString().trim()));
            vals.add(v(Writer.shortReplies(0)[0]) + "|" + v(Writer.shortReplies(1)[7]));
            vals.add(v(java.util.Arrays.toString(Writer.CATS)) + "|" + java.util.Arrays.toString(Writer.TONES) + "|" + java.util.Arrays.toString(Writer.LANGS) + "|SHORT=" + Writer.SHORT);
            for (int c = 0; c < 7; c++) for (int t = 0; t < 3; t++) for (int l = 0; l < 2; l++)
                vals.add("c" + c + " t" + t + " l" + l + " v0: " + nl(Writer.compose(c, t, l, "أحمد", "سارة", "طلب إجازة", 0)));
            for (int c = 0; c < 7; c++) for (int l = 0; l < 2; l++) {
                vals.add("c" + c + " l" + l + " v-1: " + nl(Writer.compose(c, 0, l, "X", "Y", "T", -1)));
                vals.add("c" + c + " l" + l + " vmin: " + nl(Writer.compose(c, 0, l, "X", "Y", "T", Integer.MIN_VALUE)));
            }
            vals.add("nulls: " + nl(Writer.compose(0, 0, 0, null, null, null, 0)));
            vals.add("blanks: " + nl(Writer.compose(0, 0, 1, "", "  ", "   ", 0)));
            vals.add("padded: " + nl(Writer.compose(2, 1, 0, "  أحمد  ", " سارة ", "  موضوع  ", 1)));
            vals.add("short-en: " + nl(Writer.compose(4, 0, 1, "Bob", "Ann", "Lunch", 7)));
            vals.add("short-neg: " + nl(Writer.compose(4, 2, 0, null, null, null, -1)));
            vals.add("apply: " + nl(Writer.compose(3, 1, 1, "Manager", "Khalid", "Backend role", 2)));
            vals.add("cs: " + nl(Writer.compose(1, 0, 0, "", "", "", 0)) + "||" + nl(Writer.compose(1, 1, 1, "Sara", "", "", 1)));
            vals.add("tone2: " + nl(Writer.compose(2, 2, 0, "أحمد", "سارة", "موضوع", 0)) + "||" + nl(Writer.compose(3, 2, 1, "Amy", "Bob", "Role", 1)));
            for (int i = 0; i < vals.size(); i++)
                sb.append("      \"case-").append(i).append("\": \"").append(esc(vals.get(i))).append("\"").append(i < vals.size() - 1 ? "," : "").append("\n");
        }
        sb.append("    },\n");

        // ---- OTPShield: the documented OTP envelope (W65, K1-completion) ----------
        // the reference set IS the envelope: every row of assets/testset_otp.txt
        // rides the gold with its verdict + the live answer (findOtp|isOtp).
        sb.append("    \"OTPShield\": {\n");
        {
            List<String> vals = new ArrayList<>();
            vals.add(v(OTPShield.DEFAULT_TIMEOUT + "/" + OTPShield.MIN_TIMEOUT + "/" + OTPShield.MAX_TIMEOUT));
            for (int s : new int[]{0, 29, 30, 31, 59, 60, 599, 600, 601, 100000, -5, Integer.MIN_VALUE, Integer.MAX_VALUE})
                vals.add(v("clamp(" + s + ")=" + OTPShield.clampTimeout(s)));
            vals.add(v(OTPShield.expiryAt(1000L, 60) + "|" + OTPShield.expiryAt(1000L, 0) + "|" + OTPShield.expiryAt(-5L, 600) + "|" + OTPShield.expiryAt(Long.MAX_VALUE - 5L, 600)));
            vals.add(v(OTPShield.isOtpAllowed(false, true) + "|" + OTPShield.isOtpAllowed(true, true) + "|" + OTPShield.isOtpAllowed(false, false) + "|" + OTPShield.isOtpAllowed(true, false)));
            for (String x : new String[]{null, "", "   ", "776655", "776655 لا تشاركه", "0100 1234 567", "123-456", "123 456 789", "1234-5678", "12345-6789", "31-12", "رمزك ٤٥٦٧٨٩ عربي", "1234567", "123456789", "a123456b", "12 34", "12345678901", "12345", "999888777", "555-444-333", "7777 8888", "  482913  ", "123 45", "123-456-7890", "code 123456. next", "111-222", "111 222", "111-222-333", "111222333", "1-2-3", "999888", "99988 8"})
                vals.add(v(OTPShield.findOtp(x)) + "|" + OTPShield.isOtp(x));
            for (String line : assetLines("testset_otp.txt", 0)) {
                if (line.startsWith("#")) continue;
                int t = line.indexOf('\t');
                String verdict = t > 0 ? line.substring(0, t) : "?";
                String text = t > 0 ? line.substring(t + 1) : line;
                vals.add("ref:" + verdict + ":" + v(OTPShield.findOtp(text)) + "|" + OTPShield.isOtp(text));
            }
            vals.add(v(OTPShield.due("123456", 1000L, 61000L, 60, false, true)) + "|" + OTPShield.due("123456", 1000L, 60999L, 60, false, true) + "|" + OTPShield.due("123456", 1000L, 99999L, 60, true, true) + "|" + OTPShield.due("123456", 1000L, 99999L, 60, false, false) + "|" + OTPShield.due("hello", 1000L, 99999L, 60, false, true) + "|" + OTPShield.due(null, 1000L, 99999L, 60, false, true));
            vals.add(nl(OTPShield.auditLine("wipe", 60, 1700000000000L)) + "|" + nl(OTPShield.auditLine(null, 30, 1L)));
            for (int i = 0; i < vals.size(); i++)
                sb.append("      \"case-").append(i).append("\": \"").append(esc(vals.get(i))).append("\"").append(i < vals.size() - 1 ? "," : "").append("\n");
        }
        sb.append("    }\n");

        sb.append("  }\n}\n");
        Files.write(new File(outPath).toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
        int cases = sb.toString().split("\"case-", -1).length - 1;
        System.out.println("K1 golden written: " + outPath + " cases=" + cases);
    }

    // ---- probe engines (the EngineHarness discipline, deterministic vectors) ----

    private static Engine fixedEngine(String id, String[] words) {
        return new Engine() {
            public String id() { return id; }
            public String[] run(Engine.Ctx ctx) { return words.clone(); }
        };
    }

    private static Engine throwingEngine(String id) {
        return new Engine() {
            public String id() { return id; }
            public String[] run(Engine.Ctx ctx) { throw new IllegalStateException("broken on purpose"); }
        };
    }

    private static Engine nullReturningEngine(String id) {
        return new Engine() {
            public String id() { return id; }
            public String[] run(Engine.Ctx ctx) { return null; }
        };
    }

    private static Engine holesEngine(String id) {
        return new Engine() {
            public String id() { return id; }
            public String[] run(Engine.Ctx ctx) { return new String[]{"سليم", null, "   ", "فارغ"}; }
        };
    }

    private static Engine floodEngine(String id, int n) {
        final String[] words = new String[n];
        for (int i = 0; i < n; i++) words[i] = "f" + i;
        return new Engine() {
            public String id() { return id; }
            public String[] run(Engine.Ctx ctx) { return words.clone(); }
        };
    }

    private static String refusal(Runnable r) {
        try {
            r.run();
            return "NO-THROW (gate must bite — the refusal law broke)";
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
    }

    private static String nl(String s) {
        return esc(v(s)).replace("\n", "\\n").replace("\t", "\\t");   // one case per gold line: composed drafts carry newlines
    }

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    // ---- helpers of the original assets mode -----------------------------------

    static long crcUnsigned(byte[] b) {
        java.util.zip.CRC32 c = new java.util.zip.CRC32();
        c.update(b, 0, b.length);
        return c.getValue();
    }

    static String dimsJson(int[] d) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < d.length; i++) sb.append(d[i]).append(i < d.length - 1 ? "," : "");
        return sb.append("]").toString();
    }

    static byte[] f32Bytes(float[] v) {
        byte[] out = new byte[v.length * 4];
        for (int i = 0; i < v.length; i++) {
            int bits = Float.floatToIntBits(v[i]);
            out[i * 4] = (byte) bits; out[i * 4 + 1] = (byte) (bits >>> 8);
            out[i * 4 + 2] = (byte) (bits >>> 16); out[i * 4 + 3] = (byte) (bits >>> 24);
        }
        return out;
    }
}
