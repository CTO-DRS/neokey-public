"""Compare public-line quick-command hot lookup with its former list-parse behavior (JVM only)."""
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess

root = Path(__file__).resolve().parents[2]
java = r'''
package com.hark.neokey;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.Objects;

public final class QuickCommandPerf {
    private static volatile int sink;
    private static final int CALLS=25000;
    private static final String[] QUERIES={"t0","t12","t24","t49","غائب","typo"};
    private static final com.sun.management.ThreadMXBean MEM=(com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static String oldLookup(String store,String t) {
        for(String[] c:QuickCmd.list(store)) if(c[0].equals(t))return c[1];
        return null;
    }
    private static long[] round(String store,boolean old,int n) {
        long thread=Thread.currentThread().getId(), begin=MEM.getThreadAllocatedBytes(thread), time=System.nanoTime();
        int count=0;
        for (int i=0;i<n;i++) {
            String q=QUERIES[i%QUERIES.length];
            String out=old?oldLookup(store,q):QuickCmd.find(store,q);
            if(out!=null)count+=out.length()+out.charAt(0);
        }
        long elapsed=System.nanoTime()-time, bytes=MEM.getThreadAllocatedBytes(thread)-begin;
        sink=count;
        return new long[]{elapsed/n,bytes/n};
    }
    public static void main(String[] args) {
        if(!MEM.isThreadAllocatedMemorySupported())throw new IllegalStateException("Allocation metric unsupported");
        if(!MEM.isThreadAllocatedMemoryEnabled())MEM.setThreadAllocatedMemoryEnabled(true);
        String store="";
        for(int i=0;i<QuickCmd.MAX_CMDS;i++) {
            StringBuilder expansion=new StringBuilder();
            for(int j=0;j<200;j++)expansion.append(i%2==0?'س':'x');
            store=QuickCmd.add(store,"t"+i,expansion.toString());
        }
        for(String q:QUERIES)if(!Objects.equals(oldLookup(store,q),QuickCmd.find(store,q)))throw new AssertionError(q);
        round(store,true,12000);round(store,false,12000);
        long[] oldTime=new long[5],newTime=new long[5],oldBytes=new long[5],newBytes=new long[5];
        for(int i=0;i<5;i++){
            long[] a,b;
            if(i%2==0){a=round(store,true,CALLS);b=round(store,false,CALLS);}
            else{b=round(store,false,CALLS);a=round(store,true,CALLS);}
            oldTime[i]=a[0];newTime[i]=b[0];oldBytes[i]=a[1];newBytes[i]=b[1];
        }
        Arrays.sort(oldTime);Arrays.sort(newTime);Arrays.sort(oldBytes);Arrays.sort(newBytes);
        if(newBytes[2]>=oldBytes[2]/10)throw new AssertionError("allocation target" );
        System.out.printf("50 commands x 200 chars; 5 alternating rounds per path x %,d calls%n", CALLS);
        System.out.printf("old %d B/lookup, %d ns/lookup; new %d B/lookup, %d ns/lookup (medians)%n",oldBytes[2],oldTime[2],newBytes[2],newTime[2]);
    }
}
'''
with TemporaryDirectory() as tmp:
    f = Path(tmp) / 'QuickCommandPerf.java'
    f.write_text(java, encoding='utf-8')
    source = root / 'src/com/hark/neokey/QuickCmd.java'
    subprocess.run(['javac','-encoding','UTF-8','-d',tmp,str(f),str(source)],check=True)
    subprocess.run(['java','-Xmx128m','-cp',tmp,'com.hark.neokey.QuickCommandPerf'],check=True)
