"""Offline JVM extraction of WriterActivity dispatch and lifecycle, not Android UI."""
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess
from android_string_resources import inline_migration_strings

root = Path(__file__).resolve().parents[2] / 'src' / 'com' / 'hark' / 'neokey'
source = (root / 'WriterActivity.java').read_text(encoding='utf-8')
source = inline_migration_strings(source)

def method(sig):
    start = source.index(sig)
    depth = 0
    for i in range(source.index('{', start), len(source)):
        depth += (source[i] == '{') - (source[i] == '}')
        if depth == 0:
            return source[start:i + 1].replace('android.app.AlertDialog', 'AlertDialog')
    raise ValueError(sig)

actual = '\n'.join(map(method, ('@Override protected void onResume()', '@Override protected void onPause()',
    '@Override protected void onDestroy()', 'private void updateImproveButton()', 'private void improve()',
    'private void dispatchImprove(', 'private void finishImprove(')))
harness = r'''
class FakeActivity {
    protected void onResume() {}
    protected void onPause() {}
    protected void onDestroy() {}
}
class TextView {
    String text=""; boolean enabled=true; int writes;
    String getText(){return text;}
    void setText(String value){text=value; writes++;}
    void setEnabled(boolean value){enabled=value;}
}
class L { static String t(String x){return x;} }
class R { static class string { static int nk_writeractivity_audit_1=1, nk_writeractivity_doimprove_1=2; } }
class Toast {
    static int LENGTH_SHORT=0,LENGTH_LONG=1;
    static Toast makeText(WriterLifecycle h,String s,int t){return new Toast();}
    void show(){}
}
class AlertDialog {
    interface Click { void click(AlertDialog dialog,int which); }
    interface Dismiss { void dismiss(AlertDialog dialog); }
    Click positive, negative; Dismiss listener; String message; boolean showing;
    static class Builder {
        final AlertDialog d=new AlertDialog();
        Builder(WriterLifecycle h){}
        Builder setTitle(String title){return this;}
        Builder setMessage(String message){d.message=message;return this;}
        Builder setPositiveButton(String name,Click f){d.positive=f;return this;}
        Builder setNegativeButton(String name,Click f){d.negative=f;return this;}
        AlertDialog create(){return d;}
    }
    void setOnDismissListener(Dismiss f){listener=f;}
    void show(){showing=true;}
    void dismiss(){showing=false;if(listener!=null)listener.dismiss(this);}
    void approve(){positive.click(this,1);dismiss();}
    void decline(){negative.click(this,-1);dismiss();}
}
public final class WriterLifecycle extends FakeActivity {
    final WriterRequest writerRequest=new WriterRequest();
    AlertDialog writerConsent;
    final TextView result=new TextView(), aiBtn=new TextView();
    String master="on", cap="ask", model="M1", style="plain";
    WriterRequest.Snapshot sent;
    boolean finishing, destroyed;
    int launches, granted, denied;
    String getString(int id){return id==1?"OpenRouter. Model:":"Blocked";}
    boolean isFinishing(){return finishing;}
    boolean isDestroyed(){return destroyed;}
    String currentModel(){return model;}
    String currentStyle(){return style;}
    NetGate.Decision writerDecision(boolean yes){return NetGate.full(master,cap,NetGate.CAP_WRITER_AI,yes);}
    void audit(NetGate.Decision d){if(d.allowed)granted++;else if(!d.ask)denied++;}
    void doImprove(WriterRequest.Snapshot s){sent=s; launches++;updateImproveButton();}
    void edit(String s){result.setText(s);writerRequest.changed();}
    static int passed;
    static void check(boolean good,String label){if(!good)throw new AssertionError(label);passed++;}
    // METHODS
    public static void main(String[] args){
        WriterLifecycle h=new WriterLifecycle(); h.onResume();
        String draft="  مرحباً\nMixed ١٢٣  "; h.edit(draft);
        h.improve(); AlertDialog stale=h.writerConsent;
        check(stale.message.endsWith(draft) && stale.message.contains("M1"),"literal text and model are reviewed");
        h.edit("replaced"); stale.approve(); check(h.launches==0 && h.granted==0,"changed draft not sent");
        h.edit(draft); h.improve(); h.model="M2"; h.writerConsent.approve(); check(h.launches==0,"new model not sent");
        h.improve(); h.master="off"; h.writerConsent.approve(); check(h.launches==0 && h.denied==1,"master off at dispatch");
        h.master="on"; h.improve(); h.cap="on"; h.writerConsent.approve(); check(h.launches==0,"stale Ask does not become Always");
        h.cap="ask"; h.improve(); h.writerConsent.decline(); check(h.launches==0 && h.writerConsent==null,"decline clears");
        h.improve(); h.writerConsent.dismiss(); check(h.launches==0 && h.writerConsent==null,"back/cancel clears");
        h.improve(); stale=h.writerConsent; h.onPause(); h.onResume(); stale.approve();
        check(h.launches==0 && !stale.showing,"pause dismisses and invalidates review");
        h.improve(); stale=h.writerConsent; stale.approve(); stale.approve();
        check(h.launches==1 && h.granted==1 && h.sent.draft.equals(draft) && !h.aiBtn.enabled,"one exact dispatch");
        h.edit("typed after sending"); int writes=h.result.writes;
        h.finishImprove(h.sent,"old answer",null);
        check(h.result.writes==writes && h.aiBtn.enabled,"doesn't overwrite intervening edit");
        h.improve(); h.writerConsent.approve(); h.onPause(); h.onResume(); writes=h.result.writes;
        h.finishImprove(h.sent,"background answer",null);
        check(h.result.writes==writes && h.aiBtn.enabled,"ignores result across pause/resume");
        h.improve(); h.writerConsent.approve(); h.master="off"; writes=h.result.writes;
        h.finishImprove(h.sent,"revoked answer",null);
        check(h.result.writes==writes,"ignores result after master disabled");
        h.master="on"; h.cap="on"; h.improve(); h.finishImprove(h.sent,"fresh answer",null);
        check(h.result.text.equals("fresh answer") && h.aiBtn.enabled,"existing Always path still applies a current response");
        h.improve(); WriterRequest.Snapshot prior=h.sent; h.onPause(); h.onDestroy(); h.destroyed=true;
        WriterLifecycle fresh=new WriterLifecycle(); fresh.onResume(); fresh.edit("fresh answer");
        h.finishImprove(prior,"destroyed answer",null); fresh.finishImprove(prior,"foreign answer",null);
        check(h.result.text.equals("fresh answer") && fresh.result.text.equals("fresh answer"),"configuration recreation isolates callbacks");
        System.out.println("Writer lifecycle extraction: "+passed+" passed, 0 failed");
    }
}
'''
with TemporaryDirectory() as temp:
    path = Path(temp)
    test = path / 'WriterLifecycle.java'
    test.write_text(harness.replace('// METHODS', actual), encoding='utf-8')
    sources = [test]
    for name in ('WriterRequest.java', 'NetGate.java'):
        j = path / name
        j.write_text((root / name).read_text(encoding='utf-8').split('\n', 1)[1], encoding='utf-8')
        sources.append(j)
    stub = path / 'SyncVault.java'
    stub.write_text('class SyncVault { static class SyncRefused extends RuntimeException { SyncRefused(String s){super(s);} } }')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', temp, *map(str, sources), str(stub)], check=True)
    subprocess.run(['java', '-cp', temp, 'WriterLifecycle'], check=True)
