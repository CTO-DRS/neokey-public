package com.hark.neokey;

/** Read-only rendering of one explicitly selected number, with no floating point or rounding. */
final class ArabicNumberWords {
    private static final String[] UNIT = {"صفر","واحد","اثنان","ثلاثة","أربعة","خمسة","ستة","سبعة","ثمانية","تسعة","عشرة"};
    private static final String[] TENS = {"","","عشرون","ثلاثون","أربعون","خمسون","ستون","سبعون","ثمانون","تسعون"};
    private static final String[] HUNDRED = {"","مائة","مائتان","ثلاثمائة","أربعمائة","خمسمائة","ستمائة","سبعمائة","ثمانمائة","تسعمائة"};

    static final class NumberText {
        final long whole;
        final String fraction;
        final boolean negative;
        NumberText(long whole, String fraction, boolean negative) {
            this.whole=whole; this.fraction=fraction; this.negative=negative;
        }
    }

    /** Strict grouping: commas or Arabic thousands separators in groups of three only. */
    static NumberText parse(String source) {
        if (source == null || source.length() > 32) return null;
        String s = source.trim();
        if (s.isEmpty()) return null;
        boolean negative = s.charAt(0)=='-' || s.charAt(0)=='\u2212';
        if (negative) s=s.substring(1);
        StringBuilder whole=new StringBuilder(9), fraction=new StringBuilder(6);
        boolean decimal=false;
        char groupSeparator=0;
        int group=0;
        for (int i=0;i<s.length();i++) {
            char c=s.charAt(i);
            int d=c>='0'&&c<='9'?c-'0':c>='٠'&&c<='٩'?c-'٠':-1;
            if (d>=0) {
                (decimal?fraction:whole).append((char)('0'+d));
                if (!decimal) group++;
                if (whole.length()>9 || fraction.length()>6) return null;
            } else if (c=='.'||c=='٫') {
                if (decimal || group==0 || (groupSeparator!=0&&group!=3)) return null;
                decimal=true;
            } else if (c==','||c=='٬') {
                if (decimal||group==0||(groupSeparator==0?group>3:(groupSeparator!=c||group!=3))) return null;
                groupSeparator=c; group=0;
            } else return null;
        }
        if (whole.length()==0 || (whole.length()>1&&whole.charAt(0)=='0') || (decimal&&fraction.length()==0)
                || (groupSeparator!=0&&group!=3)) return null;
        long value=Long.parseLong(whole.toString());
        boolean nonzero=value!=0;
        for (int i=0;i<fraction.length();i++) nonzero|=fraction.charAt(i)!='0';
        return new NumberText(value,fraction.toString(),negative&&nonzero);
    }

    /** Reject a selected fragment of an identifier, signed number, range or extended numeric token. */
    static boolean wholeSelection(CharSequence before, String selected, CharSequence after) {
        if (before == null || after == null || parse(selected) == null) return false;
        if (selected.charAt(0) > ' ' && before.length() > 0) {
            int cp = Character.codePointBefore(before, before.length());
            int prev = before.length() - Character.charCount(cp);
            if (wordPart(cp) || cp == '+' || cp == '-' || cp == '\u2212'
                    || (numericSeparator(cp) && prev > 0 && Character.isDigit(Character.codePointBefore(before, prev)))) return false;
        }
        if (selected.charAt(selected.length() - 1) > ' ' && after.length() > 0) {
            int cp = Character.codePointAt(after, 0), next = Character.charCount(cp);
            if (wordPart(cp) || ((numericSeparator(cp) || cp == '-' || cp == '\u2212') && next < after.length()
                    && Character.isDigit(Character.codePointAt(after, next)))) return false;
        }
        return true;
    }

    private static boolean numericSeparator(int cp) { return cp == ',' || cp == '.' || cp == '٬' || cp == '٫' || cp == '/'; }
    private static boolean wordPart(int cp) {
        int type = Character.getType(cp);
        return Character.isLetterOrDigit(cp) || cp == '_' || type == Character.FORMAT
                || type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK;
    }

    static String cardinal(NumberText n) {
        if(n==null)return null;
        StringBuilder words=new StringBuilder(n.negative?"سالب ":"");
        words.append(whole(n.whole));
        if(!n.fraction.isEmpty()) {
            words.append(" فاصلة");
            for(int i=0;i<n.fraction.length();i++)words.append(' ').append(UNIT[n.fraction.charAt(i)-'0']);
        }
        return words.toString();
    }

    static String riyals(NumberText n) {
        if(n==null||n.fraction.length()>2)return null;
        int halalas=n.fraction.isEmpty()?0:Integer.parseInt(n.fraction)*(n.fraction.length()==1?10:1);
        String r=(n.negative?"سالب ":"")+currency(n.whole,false);
        return halalas==0?r:r+" و"+currency(halalas,true);
    }

    private static String currency(long n, boolean halala) {
        int last=(int)(n%100);
        String noun=halala?"هللة":"ريال";
        if(last==1||last==2) {
            String low=last==1?(halala?"هللة واحدة":"ريال واحد"):(halala?"هللتان":"ريالان");
            return n==last?low:whole(n-last)+" و"+low;
        }
        if (halala) {
            if(n>=3&&n<=10) return new String[]{"","","","ثلاث","أربع","خمس","ست","سبع","ثماني","تسع","عشر"}[(int)n]+" هللات";
            if(n==11)return "إحدى عشرة هللة";
            if(n==12)return "اثنتا عشرة هللة";
            if(n>=13&&n<=19)return (n==18?"ثماني":feminineOne((int)n-10))+" عشرة هللة";
            if(n>=20&&n%10!=0)return feminineOne((int)n%10)+" و"+TENS[(int)n/10]+" هللة";
        }
        return whole(n)+" "+(last>=3&&last<=10?"ريالات":last>=11&&!halala?"ريالاً":noun);
    }

    private static String feminineOne(int n) {
        return n==1?"واحدة":n==2?"اثنتان":n==8?"ثمانٍ":UNIT[n].replace("ة", "");
    }

    private static String whole(long value) {
        if(value==0)return UNIT[0];
        StringBuilder b=new StringBuilder();
        int million=(int)(value/1_000_000), thousand=(int)(value/1000%1000), rem=(int)(value%1000);
        append(b,scale(million,"مليون","مليونان","ملايين"));
        append(b,scale(thousand,"ألف","ألفان","آلاف"));
        if(rem>0)append(b,underThousand(rem));
        return b.toString();
    }

    private static String scale(int n,String singular,String dual,String plural) {
        if(n==0)return "";
        if(n==1)return singular;
        if(n==2)return dual;
        return underThousand(n)+" "+(n<=10?plural:singular);
    }

    private static String underThousand(int n) {
        StringBuilder b=new StringBuilder(HUNDRED[n/100]);
        n%=100;
        if(n>0&&n<=10)append(b,UNIT[n]);
        else if(n==11)append(b,"أحد عشر");
        else if(n==12)append(b,"اثنا عشر");
        else if(n>=13&&n<=19)append(b,UNIT[n-10]+" عشر");
        else if(n>=20)append(b,(n%10==0?"":UNIT[n%10]+" و")+TENS[n/10]);
        return b.toString();
    }

    private static void append(StringBuilder b,String s) {
        if(!s.isEmpty()) { if(b.length()>0)b.append(" و"); b.append(s); }
    }
    private ArabicNumberWords() { }
}
