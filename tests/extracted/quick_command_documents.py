"""Extract the actual shortcut-document flow, with fake Android picker/provider/UI callbacks."""
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess
from android_string_resources import inline_migration_strings

root = Path(__file__).resolve().parents[2] / 'src' / 'com' / 'hark' / 'neokey'
source = (root / 'SetupActivity.java').read_text(encoding='utf-8')
source = inline_migration_strings(source)

def method(sig):
    start = source.index(sig)
    depth = 0
    for i in range(source.index('{', start), len(source)):
        depth += (source[i] == '{') - (source[i] == '}')
        if depth == 0:
            return source[start:i + 1].replace('android.app.AlertDialog', 'AlertDialog').replace('android.R.style', 'R.style')
    raise ValueError(sig)

actual = '\n'.join(map(method, ('private static final class CommandDoc', 'private void confirmCommandExport()',
    'private void openCommandDocument(', 'private boolean commandDocCurrent(', 'private void commandDocumentResult(',
    'private void showCommandImport(', 'private void applyCommandImport(')))
java = r'''
import java.io.*;
import java.util.*;

class Uri { final String scheme; Uri(String s){scheme=s;} String getScheme(){return scheme;} }
class Intent {
    static final String ACTION_OPEN_DOCUMENT="OPEN", ACTION_CREATE_DOCUMENT="CREATE", CATEGORY_OPENABLE="openable";
    static final String EXTRA_LOCAL_ONLY="local", EXTRA_TITLE="title";
    final String action; String type, cat; Uri uri;
    final Map<String,Object> params=new HashMap<>();
    Intent(String a){action=a;} Intent(Uri u){action="result";uri=u;}
    void addCategory(String s){cat=s;}
    void setType(String s){type=s;}
    void putExtra(String key,Object value){params.put(key,value);}
    Uri getData(){return uri;}
}
class R { static class style { static final int Theme_DeviceDefault_Dialog_Alert=1; } }
class L { static String t(String s){return s;} }
class Theme { static QuickCommandDocuments prefs(QuickCommandDocuments a){return a;} }
class Thread {
    static final Queue<Runnable> queue=new ArrayDeque<>();
    final Runnable task;
    Thread(Runnable r,String s){task=r;}
    void start(){queue.add(task);}
}
class Resolver {
    byte[] input; int opened, written;
    final ByteArrayOutputStream output=new ByteArrayOutputStream();
    InputStream openInputStream(Uri u){opened++;return new ByteArrayInputStream(input);}
    OutputStream openOutputStream(Uri u,String mode){written++;return output;}
}
class AlertDialog {
    boolean shown; String title,details;
    interface Click { void hit(AlertDialog d,int n); }
    interface Dismiss { void close(AlertDialog d); }
    Click positive; Dismiss listener;
    void setOnDismissListener(Dismiss l){listener=l;}
    void dismiss(){shown=false;if(listener!=null)listener.close(this);}
    void apply(){ if(positive!=null)positive.hit(this,1);dismiss(); }
    void show(){shown=true;}
    static class Builder {
        final QuickCommandDocuments a; final AlertDialog d=new AlertDialog();
        Builder(QuickCommandDocuments a,int theme){this.a=a;}
        Builder setTitle(String s){d.title=s;return this;}
        Builder setMessage(String s){d.details=s;return this;}
        Builder setPositiveButton(String s,Click c){d.positive=c;return this;}
        Builder setNegativeButton(String s,Click c){return this;}
        AlertDialog show(){AlertDialog shown=create();shown.show();return shown;}
        AlertDialog create(){a.dialog=d;return d;}
    }
}
public class QuickCommandDocuments {
    static final int COMMAND_IMPORT=45, COMMAND_EXPORT=46, RESULT_OK=-1;
    static final String COMMAND_STORE="quickcmds";
    long commandStoreRevision;
    CommandDoc commandDoc;
    boolean finishing,destroyed;
    String store="keep=original", message, pendingStore;
    int writes, launched;
    final Resolver resolver=new Resolver(); final Queue<Runnable> ui=new ArrayDeque<>();
    Intent picker;
    AlertDialog dialog;
    String commandStore(){return store;}
    void commandToast(String s){message=s;}
    boolean isFinishing(){return finishing;}
    boolean isDestroyed(){return destroyed;}
    void startActivityForResult(Intent i,int id){picker=i;launched++;}
    Resolver getContentResolver(){return resolver;}
    void runOnUiThread(Runnable r){ui.add(r);}
    QuickCommandDocuments edit(){return this;}
    QuickCommandDocuments putString(String k,String v){if(!COMMAND_STORE.equals(k))throw new AssertionError();pendingStore=v;return this;}
    void apply(){store=pendingStore;commandStoreRevision++;writes++;}
    void change(String v){store=v;commandStoreRevision++;}
    void launchImport(){openCommandDocument(COMMAND_IMPORT,store,commandStoreRevision);}
    void selected(int r){commandDocumentResult(r,RESULT_OK,new Intent(new Uri("content")));}
    void work(){Thread.queue.remove().run();ui.remove().run();}
    static int passed;
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);passed++;}
    // METHODS
    public static void main(String[] args){
        QuickCommandDocuments a=new QuickCommandDocuments();
        a.confirmCommandExport();
        check(a.launched==0 && a.dialog.details.contains("غير مشفر"),"warning before export picker");
        a.dialog.dismiss(); check(a.commandDoc==null && a.resolver.written==0,"cancel warning, no output");
        a.confirmCommandExport(); a.dialog.apply();
        check(a.picker.action.equals("CREATE") && "text/plain".equals(a.picker.type)
                && Boolean.TRUE.equals(a.picker.params.get("local")),"explicit local-only document picker");
        a.commandDocumentResult(COMMAND_EXPORT,0,null);
        check(a.commandDoc==null && Thread.queue.isEmpty(),"picker cancel cannot write");
        a.confirmCommandExport(); a.dialog.apply(); a.change("keep=changed"); a.selected(COMMAND_EXPORT);
        check(Thread.queue.isEmpty() && a.resolver.written==0,"changed export snapshot blocked before write");
        a.confirmCommandExport(); a.dialog.apply(); a.selected(COMMAND_EXPORT); a.selected(COMMAND_EXPORT); a.work();
        check(a.resolver.written==1 && Arrays.equals(a.resolver.output.toByteArray(),QuickCmdFile.encode(a.store)),"exact output, once");
        a.launchImport(); a.commandDocumentResult(COMMAND_IMPORT,RESULT_OK,new Intent(new Uri("file")));
        check(a.commandDoc==null && a.resolver.opened==0,"not a picked content URI");
        a.resolver.input=new byte[]{1,2,3}; a.launchImport(); a.selected(COMMAND_IMPORT); a.work();
        check(a.writes==0 && a.commandDoc==null,"malformed input refused");
        a.resolver.input=QuickCmdFile.encode("keep=incoming\nnew=fresh"); a.launchImport(); a.selected(COMMAND_IMPORT); a.work();
        check(a.writes==0 && a.dialog.details.contains("تعارضات تُترك كما هي: 1"),"parse never writes before preview");
        a.dialog.dismiss(); check(a.writes==0 && a.commandDoc==null,"cancel preview unchanged");
        a.launchImport(); a.selected(COMMAND_IMPORT); a.work();
        String prior=a.store; a.change("scratch=other");a.change(prior);a.dialog.apply();
        check(a.writes==0 && a.store.equals(prior),"change and revert invalidates review");
        a.launchImport(); a.selected(COMMAND_IMPORT); a.work(); AlertDialog fresh=a.dialog; fresh.apply();fresh.apply();
        check(a.writes==1 && a.store.equals(prior+"\nnew=fresh"),"confirm only new, consumes once");
        a.launchImport(); a.selected(COMMAND_IMPORT); a.destroyed=true; a.work();
        check(a.writes==1,"destroyed activity cannot apply async read");
        System.out.println("Quick command document wiring extraction: "+passed+" passed, 0 failed");
    }
}
'''
with TemporaryDirectory() as temp:
    path = Path(temp)
    test = path / 'QuickCommandDocuments.java'
    test.write_text(java.replace('// METHODS', actual), encoding='utf-8')
    sources = [test]
    for name in ('QuickCmd.java', 'QuickCmdFile.java'):
        f = path / name
        f.write_text((root / name).read_text(encoding='utf-8').split('\n', 1)[1], encoding='utf-8')
        sources.append(f)
    subprocess.run(['javac','-encoding','UTF-8','-d',temp,*map(str,sources)],check=True)
    subprocess.run(['java','-cp',temp,'QuickCommandDocuments'],check=True)
