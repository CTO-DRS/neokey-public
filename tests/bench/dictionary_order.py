"""Compare allocation and wall time of old/new corpus index sorts on the bundled Arabic list."""
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess
root=Path(__file__).resolve().parents[2]
program=r'''
package com.hark.neokey;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
public class DictionaryOrderPerf {
    static volatile Object sink;
    static long[] round(String[] keys,boolean old,com.sun.management.ThreadMXBean mem){
        long id=Thread.currentThread().getId(), bytes=mem.getThreadAllocatedBytes(id), start=System.nanoTime();
        sink=old?DictionaryOrderTest.boxed(keys,null):Dictionary.orderByKey(keys,null);
        return new long[]{System.nanoTime()-start,mem.getThreadAllocatedBytes(id)-bytes};
    }
    public static void main(String[] args)throws Exception{
        com.sun.management.ThreadMXBean mem=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        if(!mem.isThreadAllocatedMemorySupported())throw new IllegalStateException("Unsupported allocation metric");
        if(!mem.isThreadAllocatedMemoryEnabled())mem.setThreadAllocatedMemoryEnabled(true);
        String[] keys=Files.readAllLines(Paths.get("assets","ar.txt"),StandardCharsets.UTF_8).stream().map(Dictionary::norm).toArray(String[]::new);
        for(int j=0;j<3;j++){round(keys,true,mem);round(keys,false,mem);}
        long[] a=new long[5],b=new long[5],c=new long[5],d=new long[5];
        for(int i=0;i<5;i++){
            long[] old,now;
            if(i%2==0){old=round(keys,true,mem);now=round(keys,false,mem);}
            else{now=round(keys,false,mem);old=round(keys,true,mem);}
            a[i]=old[0];b[i]=now[0];c[i]=old[1];d[i]=now[1];
        }
        for(long[] x:new long[][]{a,b,c,d})Arrays.sort(x);
        if(d[2]>=c[2])throw new AssertionError("primitive sort allocation did not improve");
        System.out.printf("%,d bundled keys; old %,d bytes, %.2f ms; new %,d bytes, %.2f ms (medians of 5 alternating rounds)%n",keys.length,c[2],a[2]/1e6,d[2],b[2]/1e6);
    }
}
'''
with TemporaryDirectory() as tmp:
    file=Path(tmp)/'DictionaryOrderPerf.java';file.write_text(program,encoding='utf-8')
    cp=str(root/'build/test')
    subprocess.run(['javac','-encoding','UTF-8','-cp',cp,'-d',tmp,str(file)],check=True,cwd=root)
    subprocess.run(['java','-Xmx64m','-cp',tmp+':'+cp,'com.hark.neokey.DictionaryOrderPerf'],check=True,cwd=root)
