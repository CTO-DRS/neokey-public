package com.hark.neokey;

/** Explicitly normalize Western/Arabic-Indic digits; never alter letters, punctuation or spacing. */
final class DigitTarget {
    static String convert(String text, boolean indic) {
        if(text==null)return null;
        char[] changed=null;
        char from=indic?'0':'٠', to=indic?'٠':'0';
        for(int i=0;i<text.length();i++) {
            int d=text.charAt(i)-from;
            if(d<0||d>9) continue;
            if(changed==null) changed=text.toCharArray();
            changed[i]=(char)(to+d);
        }
        return changed==null?text:new String(changed);
    }
    private DigitTarget() { }
}
