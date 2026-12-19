package com.hark.neokey;

import java.util.TimeZone;

public final class NumberDateToolsTest {
    private static int pass;
    private static void ok(boolean yes,String label){ if(!yes)throw new AssertionError(label);pass++; }
    private static ArabicNumberWords.NumberText n(String s){return ArabicNumberWords.parse(s);}
    private static String cardinal(String s){return ArabicNumberWords.cardinal(n(s));}
    private static String riyals(String s){return ArabicNumberWords.riyals(n(s));}
    public static void main(String[] args){
        ok("ألف وأربعمائة وخمسون ريالاً".equals(riyals("1,450")),"voucher case");
        ok(riyals("١٬٤٥٠").equals(riyals("1450")),"Arabic-Indic group");
        ok("صفر".equals(cardinal("-0")),"negative zero");
        ok("سالب اثنا عشر فاصلة صفر خمسة".equals(cardinal("−١٢٫٠٥")),"exact decimal digits");
        ok("ألف وأربعمائة وخمسون ريالاً وخمس هللات".equals(riyals("1450.05")),"currency no rounding");
        ok("ريال واحد".equals(riyals("1")) && "ريالان".equals(riyals("2")),"currency one and two");
        ok("ثلاثة ريالات".equals(riyals("3")) && "أحد عشر ريالاً".equals(riyals("11")),"currency three and eleven");
        ok("صفر ريال وهللتان".equals(riyals("٠٫٠٢")) && "صفر ريال وإحدى عشرة هللة".equals(riyals("0.11")),"halala cases");
        ok("صفر ريال وثماني عشرة هللة".equals(riyals("0.18")),"compound feminine eight");
        ok("صفر ريال وعشر هللات".equals(riyals("0.1")),"one decimal is ten halalas");
        ok(riyals("1.001")==null && cardinal("1.001")!=null,"sub-halalas refused for currency");
        ok("مليونان وثلاثة آلاف وأربعة".equals(cardinal("2,003,004")),"scales");
        for(String s:new String[]{"011", "1,00", "12,3456", "1,234٬567", ".5", "10.", "1 ريال", "1e3", "10 00", "9,999,999,999", "1.0123456", "12,", "1٬23٫3", "١٢\u202E٣"})
            ok(n(s)==null,"ambiguous or out-of-bounds syntax: "+s);
        ok(ArabicNumberWords.wholeSelection("القيمة: ", "1,450", " ريال"),"whole amount amid prose");
        ok(ArabicNumberWords.wholeSelection("ملخص ", "١٤٥٠", ". نهاية"),"terminal punctuation is not a decimal continuation");
        ok(!ArabicNumberWords.wholeSelection("1,", "450", ""),"group prefix outside selection");
        ok(!ArabicNumberWords.wholeSelection("-", "450", ""),"sign outside selection");
        ok(!ArabicNumberWords.wholeSelection("ABC", "450", ""),"identifier suffix not a number by itself");
        ok(!ArabicNumberWords.wholeSelection("", "450", "٫٠٥"),"fraction outside selection");
        ok(!ArabicNumberWords.wholeSelection("", "450", "-500"),"numeric range fragment");
        ok(!ArabicNumberWords.wholeSelection(null, "450", ""),"unavailable context refused");
        String mix="A12–٣٤٫5 ﷺ 😀 ۹";
        ok("A١٢–٣٤٫٥ ﷺ 😀 ۹".equals(DigitTarget.convert(mix,true)),"explicit Indic, punctuation untouched");
        ok("A12–34٫5 ﷺ 😀 ۹".equals(DigitTarget.convert(mix,false)),"explicit Western, Persian digits untouched");
        ok(DigitTarget.convert(mix,false).equals(DigitTarget.convert(DigitTarget.convert(mix,false),false)),"idempotent");
        ok(DigitTarget.convert("no digits",true)=="no digits","no unnecessary allocation");
        long instant=java.time.Instant.parse("2026-12-15T22:15:00Z").toEpochMilli();
        TimeZone sa=TimeZone.getTimeZone("Asia/Riyadh"), utc=TimeZone.getTimeZone("UTC");
        ok("2026-12-16".equals(ReadyDateTime.render(instant,sa,ReadyDateTime.Format.ISO_DATE,false)),"local day rolls over");
        ok("15/12/2026".equals(ReadyDateTime.render(instant,utc,ReadyDateTime.Format.DAY_FIRST,false)),"fixed day-first");
        ok("٠١:١٥".equals(ReadyDateTime.render(instant,sa,ReadyDateTime.Format.TIME_24H,true)),"24-hour Indic");
        ok("2026-12-16 01:15".equals(ReadyDateTime.render(instant,sa,ReadyDateTime.Format.DATE_TIME,false)),"combined");
        ok(ReadyDateTime.render(instant,null,ReadyDateTime.Format.DATE_TIME,false)==null,"missing device zone refused");
        ReadyDateTime.Snapshot snapshot=ReadyDateTime.snapshot(instant,sa,true);
        sa.setID("changed-device-zone"); sa.setRawOffset(0);
        ok(snapshot.zoneId.equals("Asia/Riyadh") && snapshot.value(ReadyDateTime.Format.TIME_24H).equals("٠١:١٥")
                && snapshot.value(ReadyDateTime.Format.ISO_DATE).equals("٢٠٢٦-١٢-١٦"),"one frozen instant and zone across all choices");
        ok(ReadyDateTime.snapshot(instant,null,false)==null && snapshot.value(null)==null,"invalid snapshot input");
        long beforeDst=java.time.Instant.parse("2026-03-29T00:30:00Z").toEpochMilli();
        long afterDst=java.time.Instant.parse("2026-03-29T01:30:00Z").toEpochMilli();
        TimeZone berlin=TimeZone.getTimeZone("Europe/Berlin");
        ok(ReadyDateTime.snapshot(beforeDst,berlin,false).value(ReadyDateTime.Format.TIME_24H).equals("01:30")
                && ReadyDateTime.snapshot(afterDst,berlin,false).value(ReadyDateTime.Format.TIME_24H).equals("03:30"),"zone transition does not invent skipped local time");
        java.util.Random random=new java.util.Random(171);
        for(int i=0;i<20_000;i++) {
            int whole=random.nextInt(1_000_000_000), cents=random.nextInt(100);
            String western=(i%2==0?"-":"")+whole+"."+(cents<10?"0":"")+cents;
            String arabic=DigitTarget.convert(western,true).replace('.', '٫');
            ArabicNumberWords.NumberText original=n(western), localized=n(arabic);
            if(original==null||localized==null||original.whole!=whole||localized.whole!=whole
                    || !original.fraction.equals(localized.fraction) || original.negative!=localized.negative
                    || !ArabicNumberWords.riyals(original).equals(ArabicNumberWords.riyals(localized)))
                throw new AssertionError("exact cross-script parity at "+i);
        }
        ok(true,"20,000 deterministic currency and cross-script parity cases");
        System.out.println("NumberDateToolsTest: "+pass+" passed, 0 failed");
    }
}
