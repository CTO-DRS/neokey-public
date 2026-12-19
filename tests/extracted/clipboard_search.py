"""Check production search scheduling with fake Handler/database callbacks (no Android)."""
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess

source = (Path(__file__).resolve().parents[2] / 'src/com/hark/neokey/NeoKeyService.java').read_text(encoding='utf-8')

def method(sig):
    start = source.index(sig)
    depth = 0
    for i in range(source.index('{', start), len(source)):
        depth += (source[i] == '{') - (source[i] == '}')
        if depth == 0:
            return source[start:i + 1]
    raise ValueError(sig)

actual = '\n'.join(map(method, ('private void cancelClipSearchCount()', 'private void endClipSearch()',
    'private void countClipSearch()', 'public void onClipSearch()', 'private void finishClipSearch()')))
java = r'''
import java.util.ArrayList;
class Handler {
    final ArrayList<Runnable> pending=new ArrayList<>();
    void removeCallbacks(Runnable r){pending.remove(r);}
    void postDelayed(Runnable r,long delay){ if(delay!=90)throw new AssertionError(); pending.add(r); }
    void tick(){pending.remove(0).run();}
}
class ClipRepo {
    int reads, tab; long cat; String q;
    int searchCount(int t,long c,String s){reads++;tab=t;cat=c;q=s;return reads;}
}
class ClipStore {
    interface Job<T>{T run(ClipRepo r);}
    interface Done<T>{void done(T value);}
    final ArrayList<Runnable> jobs=new ArrayList<>(), callbacks=new ArrayList<>();
    final ClipRepo repo=new ClipRepo();
    <T> void run(Job<T> job,Done<T> done){jobs.add(()->{T result=job.run(repo);callbacks.add(()->done.done(result));});}
    void work(){jobs.remove(0).run();}
    void deliver(){callbacks.remove(0).run();}
}
class KeyboardView { static final int PANEL_CLIP=1; void showPanel(int x){} }
public class ClipboardSearchHarness {
    final Handler main=new Handler(); final ClipStore clipStore=new ClipStore(); final KeyboardView view=new KeyboardView();
    final StringBuilder clipBuf=new StringBuilder(), emojiQuery=new StringBuilder();
    boolean clipSearch, emojiSearch, allowed=true;
    int clipSearchHits=-1, clipTab, clipLimit, reloads;
    long clipCat; volatile long clipSearchSeq;
    String clipQuery;
    Runnable clipSearchTask;
    boolean previewEditorAllowed(){return allowed;}
    void updateSuggestions(){}
    void reloadClips(){reloads++;}
    void typed(String s){clipBuf.append(s);countClipSearch();}
    static int checks;
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);checks++;}
    // METHODS
    public static void main(String[] args){
        ClipboardSearchHarness h=new ClipboardSearchHarness();
        h.allowed=false; h.onClipSearch();
        check(!h.clipSearch && h.main.pending.isEmpty(),"protected editor cannot open search");
        h.allowed=true; h.onClipSearch();
        check(h.clipSearch && h.main.pending.isEmpty(),"empty query never hits database");
        h.typed("م"); h.typed("ر"); h.typed("ح");
        check(h.main.pending.size()==1 && h.clipStore.jobs.isEmpty(),"rapid keys coalesce");
        h.main.tick(); h.typed("ب"); h.clipStore.work(); h.clipStore.deliver();
        check(h.clipStore.repo.reads==0 && h.clipSearchHits==-1,"obsolete queued work is skipped");
        h.main.tick(); h.clipStore.work(); h.typed("ا"); h.clipStore.deliver();
        check(h.clipStore.repo.reads==1 && h.clipSearchHits==-1,"obsolete completed work stays hidden");
        h.clipTab=3; h.clipCat=92; h.countClipSearch();
        h.main.tick(); h.clipStore.work(); h.clipStore.deliver();
        check(h.clipStore.repo.tab==3 && h.clipStore.repo.cat==92 && h.clipStore.repo.q.equals("مرحبا") && h.clipSearchHits==2,"latest scoped count");
        h.typed(" "); h.main.tick(); h.clipStore.work(); h.finishClipSearch(); h.clipStore.deliver();
        check(h.clipQuery.equals("مرحبا") && !h.clipSearch && h.clipBuf.length()==0 && h.clipSearchHits==-1 && h.reloads==1,"commit discards pending count");
        h.onClipSearch(); h.typed("سر"); h.endClipSearch();
        check(h.main.pending.isEmpty() && h.clipBuf.length()==0,"editor loss purges draft query and debounce");
        h.onClipSearch(); h.main.tick(); h.clipStore.work(); h.allowed=false; h.clipStore.deliver();
        check(h.clipSearchHits==-1,"protected transition rejects pending callback");
        System.out.println("Clipboard search extraction: "+checks+" passed, 0 failed");
    }
}
'''
with TemporaryDirectory() as temp:
    f = Path(temp) / 'ClipboardSearchHarness.java'
    f.write_text(java.replace('// METHODS', actual), encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', temp, str(f)], check=True)
    subprocess.run(['java', '-cp', temp, 'ClipboardSearchHarness'], check=True)
