"""Check the service's actual destructive W124 decision on SQLite rows, JVM only."""
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess

root = Path(__file__).resolve().parents[2]
src = (root/'src/com/hark/neokey/NeoKeyService.java').read_text(encoding='utf-8')
start = src.index('    private static boolean spentClipboardRecord(')
end = src.index('\n    }',start)+6
actual=src[start:end]
java=r'''
package com.hark.neokey;
public class ClipboardExpiryHarness {
    // METHOD
    static void ok(boolean check){if(!check)throw new AssertionError();}
    public static void main(String[] args)throws Exception {
        long t=1_700_000_000_000L, stale=t+660000, fresh=t+500000;
        ClipRepo r=ClipRepoTest.fresh(); long[] id=new long[1];
        String note="٤٨٢١"+ClipNormSearchTest.repeat(" ",360)+"synthetic prose";
        r.add(note,t,id); ClipItem record=r.item(id[0]);
        ok(Dialect.otpSpent(record.preview,stale-t,false)); // legacy reproduced
        ok(!spentClipboardRecord(r,record,stale));
        ok(r.getText(record.id).equals(note));
        r.add("٤٨٢١",t,id); ClipItem otp=r.item(id[0]);
        ok(spentClipboardRecord(r,otp,stale) && !spentClipboardRecord(r,otp,fresh));
        r.pin(id[0]); ok(!spentClipboardRecord(r,r.item(id[0]),stale));
        r.add("٥٣٩٢"+ClipNormSearchTest.repeat(" ",400),t,id);
        ok(spentClipboardRecord(r,r.item(id[0]),stale)); // truncated, but full stored text is still only an OTP
        System.out.println("Clipboard expiry extraction: 6 passed, 0 failed");
    }
}
'''
cp=':'.join(str(root/p) for p in ('build/test','tools/sqlite-jdbc.jar','tools/slf4j-api.jar'))
with TemporaryDirectory() as tmp:
    path=Path(tmp)/'ClipboardExpiryHarness.java';path.write_text(java.replace('// METHOD',actual),encoding='utf-8')
    subprocess.run(['javac','-encoding','UTF-8','-cp',cp,'-d',tmp,str(path)],check=True)
    subprocess.run(['java','-cp',tmp+':'+cp,'com.hark.neokey.ClipboardExpiryHarness'],check=True)
