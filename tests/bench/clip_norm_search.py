"""JVM-only old/new comparison for long, repeated-prefix clipboard snippets."""
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess
root=Path(__file__).resolve().parents[2]
program=r'''
package com.hark.neokey;
import java.util.Arrays;
public class ClipSearchPerf {
    static volatile int sum;
    static long test(String raw,String needle,boolean old,int iterations){
        long start=System.nanoTime(); int n=0;
        for(int i=0;i<iterations;i++){
            int[] hit=old?ClipNormSearchTest.reference(raw,needle):ClipNorm.find(raw,needle);
            n+=hit==null?0:hit[0];
        }
        sum=n;return (System.nanoTime()-start)/iterations;
    }
    public static void main(String[] args){
        String raw=ClipNormSearchTest.repeat("اَ",10000)+"بِ", query=ClipNormSearchTest.repeat("ا",59)+"ب";
        if(!Arrays.equals(ClipNormSearchTest.reference(raw,query),ClipNorm.find(raw,query)))throw new AssertionError();
        test(raw,query,true,35);test(raw,query,false,35);
        long[] old=new long[5],now=new long[5];
        for(int i=0;i<5;i++)if(i%2==0){old[i]=test(raw,query,true,120);now[i]=test(raw,query,false,120);}else{now[i]=test(raw,query,false,120);old[i]=test(raw,query,true,120);}
        Arrays.sort(old);Arrays.sort(now);
        System.out.printf("worst-case repeated prefix: %d code units, %d digit/letter-query units; median %,d → %,d ns per match%n",raw.length(),query.length(),old[2],now[2]);
    }
}
'''
with TemporaryDirectory() as tmp:
    f=Path(tmp)/'ClipSearchPerf.java';f.write_text(program,encoding='utf-8')
    subprocess.run(['javac','-encoding','UTF-8','-d',tmp,str(f),str(root/'src/com/hark/neokey/ClipNorm.java'),str(root/'tests/com/hark/neokey/ClipNormSearchTest.java')],check=True)
    subprocess.run(['java','-Xmx128m','-cp',tmp,'com.hark.neokey.ClipSearchPerf'],check=True)
