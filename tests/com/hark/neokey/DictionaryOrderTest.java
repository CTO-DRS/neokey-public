package com.hark.neokey;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public final class DictionaryOrderTest {
    public static void main(String[] args) throws Exception {
        int passed=0;
        Random rnd=new Random(174);
        for(int run=0;run<500;run++) {
            int n=rnd.nextInt(1500); String[] keys=new String[n]; int[] rank=new int[n];
            for(int i=0;i<n;i++){keys[i]="كلمة"+rnd.nextInt(80);rank[i]=rnd.nextInt(40);}
            verify(keys,null);verify(keys,rank);passed+=2;
        }
        for(String lang:new String[]{"ar","en"}) {
            List<String> words=Files.readAllLines(Paths.get("assets",lang+".txt"),StandardCharsets.UTF_8);
            String[] keys=new String[words.size()];
            for(int i=0;i<keys.length;i++)keys[i]=Dictionary.norm(words.get(i));
            verify(keys,null);passed++;
        }
        System.out.println("DictionaryOrderTest: "+passed+" passed, 0 failed");
    }
    static Integer[] boxed(String[] keys,int[] ranks){
        Integer[] expected=new Integer[keys.length];
        for(int n=0;n<expected.length;n++)expected[n]=n;
        Arrays.sort(expected,(a,b)->{
            int order=keys[a].compareTo(keys[b]);
            return order!=0||ranks==null?order:Integer.compare(ranks[a],ranks[b]);
        });
        return expected;
    }
    private static void verify(String[] keys,int[] ranks) {
        Integer[] expected=boxed(keys,ranks);
        int[] actual=Dictionary.orderByKey(keys,ranks);
        for(int i=0;i<actual.length;i++)if(actual[i]!=expected[i])throw new AssertionError("stable order at slot "+i);
    }
}
