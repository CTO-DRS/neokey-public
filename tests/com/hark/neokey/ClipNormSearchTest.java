package com.hark.neokey;

import java.util.Arrays;
import java.util.Random;

public final class ClipNormSearchTest {
    static int[] reference(String raw, String q) {
        if(raw==null||q==null||q.isEmpty())return null;
        for(int start=0;start<raw.length();start++) {
            if(ClipNorm.isMark(raw.charAt(start)))continue;
            int i=start,k=0;
            while(i<raw.length()&&k<q.length()) {
                char ch=raw.charAt(i);
                if(ClipNorm.isMark(ch)){i++;continue;}
                if(ClipNorm.fold(ch)!=q.charAt(k))break;
                i++;k++;
            }
            if(k==q.length()){
                while(i<raw.length()&&ClipNorm.isMark(raw.charAt(i)))i++;
                return new int[]{start,i};
            }
        }
        return null;
    }
    public static void main(String[] args) {
        Random r=new Random(160);
        String[] glyphs={"a","A","b","ا","أ","أَ","بِ","١","۱","ك","ة","ه","\u200D","\u0640","😀"," ","اً"};
        int pass=0;
        for(int i=0;i<2500;i++){
            StringBuilder raw=new StringBuilder(), q=new StringBuilder();
            for(int k=r.nextInt(85);k>0;k--)raw.append(glyphs[r.nextInt(glyphs.length)]);
            for(int k=r.nextInt(18);k>0;k--)q.append(glyphs[r.nextInt(glyphs.length)]);
            String n=ClipNorm.of(q.toString());
            if(!Arrays.equals(reference(raw.toString(),n),ClipNorm.find(raw.toString(),n)))throw new AssertionError("random parity at "+i);
            pass++;
        }
        StringBuilder hostile=new StringBuilder();
        for(int i=0;i<20000;i++) hostile.append(i%2==0?"اَ":"أ");
        hostile.append("بِ");
        String needle=repeat("ا",59)+"ب", raw=hostile.toString();
        if(!Arrays.equals(reference(raw,needle),ClipNorm.find(raw,needle)))throw new AssertionError("overlap and trailing-mark parity");
        pass++;
        System.out.println("ClipNormSearchTest: "+pass+" passed, 0 failed");
    }
    static String repeat(String value,int times){StringBuilder out=new StringBuilder();while(times-->0)out.append(value);return out.toString();}
}
