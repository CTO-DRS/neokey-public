"""Run guarded tool edits against a synthetic InputConnection, not Android runtime."""
from pathlib import Path
import os
import subprocess
from android_string_resources import inline_migration_strings
from tempfile import TemporaryDirectory

root = Path(__file__).resolve().parents[2] / 'src' / 'com' / 'hark' / 'neokey'
service = (root / 'NeoKeyService.java').read_text(encoding='utf-8')
service = inline_migration_strings(service)

def block(sig):
    start = service.index(sig)
    depth = 0
    for i in range(service.index('{', start), len(service)):
        if service[i] == '{':
            depth += 1
        if service[i] == '}':
            depth -= 1
            if depth == 0:
                return service[start:i + 1]
    raise ValueError(sig)

actual = '\n'.join(map(block, ('private static final class ToolTarget', 'private int[] toolSelection(',
    'private ToolTarget captureToolTarget(', 'private InputConnection resolveToolTarget(',
    'private boolean applyToolText(', 'private boolean replaceText(', 'private boolean writeToolTarget(', 'private void restoreToolSelection(', 'private boolean undoToolChange(',
    'private void clearToolUndo(', 'private void trackRepeat(', 'private void dismissRepeat(',
    'private void offerRepeat(', 'public void onRepeatPick(', 'private void confirmRepeat(',
    'public void onStartInput(', 'private void updateEditorPrivacy(', 'public void onFinishInput()',
    'private void dismissDirectionPreview()', 'private void dismissSendPreview()',
    'private boolean previewEditorAllowed()', 'private boolean allowsAutomaticHistory()',
    'public void onUpdateSelection(', 'private String selectionMarks(', 'private void showSelectionMarks(', 'private void applySelectionMarks(',
    'private static final class LocalAssistOffer', 'private void clearLocalAssist()', 'private boolean localAssistAllowed(',
    'private static boolean assistWordPart(', 'private boolean localAssistCurrent(', 'private void addLocalAssist(',
    'private void openLocalAssist(', 'private void applyLocalAssist(',
    'private SelectionStats selectionStatistics(', 'private void showSelectionStatistics(',
    'private boolean commandStillCurrent(', 'private void showCommandPreview(',
    'private boolean translationEditorEligible()', 'private InputConnection translationEditor(',
    'private NetGate.Decision translationPolicy()', 'private boolean translationDispatchAllowed(',
    'private boolean claimTranslationDispatch(', 'private boolean commitClipShortcut('))).replace('android.app.AlertDialog', 'AlertDialog').replace('android.R.style', 'R.style').replace('android.content.SharedPreferences', 'ToolTargetHarness').replace('SharedPreferences prefs =', 'ToolTargetHarness prefs =')

harness = r'''
import java.util.Collections;
import java.util.List;
import java.util.ArrayList;
import java.util.Arrays;
class EditorInfo {
    int inputType, imeOptions; String packageName="example";
    EditorInfo(int type, int options) { inputType=type; imeOptions=options; }
}
class InputService {
    public void onStartInput(EditorInfo info, boolean restarting) {}
    public void onFinishInput() {}
    public void onUpdateSelection(int a,int b,int c,int d,int e,int f) {}
    String getPackageName(){return "neokey";}
}
class AlertDialog {
    interface Click { void click(AlertDialog d,int w); }
    interface Dismiss { void close(AlertDialog d); }
    boolean dismissed, showing; String title,message; Click positive; Dismiss dismissListener;
    boolean isShowing(){return showing;}
    void dismiss(){dismissed=true;showing=false;if(dismissListener!=null)dismissListener.close(this);}
    void setOnDismissListener(Dismiss d){dismissListener=d;}
    void approve(){positive.click(this,1);dismiss();}
    static class Builder {
       final AlertDialog d=new AlertDialog();
       Builder(ToolTargetHarness h,int theme){}
       Builder setTitle(String s){d.title=s;return this;}
       Builder setMessage(String s){d.message=s;return this;}
       Builder setPositiveButton(String s,Click f){d.positive=f;return this;}
       Builder setNegativeButton(String s,Click f){return this;}
       AlertDialog create(){return d;}
    }
}
class R { static class style { static int Theme_DeviceDefault_Dialog_Alert; } }
class Theme {
    static ToolTargetHarness prefs(ToolTargetHarness h){return h;}
}
class Decor { static final int OFF=0; }
class Layouts { static final int AR=1, EN=2, L_GAME=3; }
class KeyboardView { static final int PANEL_KEYS=0; }
class Dictionary {}
class LocalSuggestionAssist {
    static final String PREF_AR="ar", PREF_EN="en";
    static int calls;
    static class Result {
        final String repeatedLetterCorrection;
        final List<String> completions;
        Result(String r,List<String> c){repeatedLetterCorrection=r;completions=c;}
    }
    static Result suggest(String t,boolean ar,boolean a,boolean e,EditorPrivacy p,boolean i,boolean g,Dictionary d){
        calls++;
        return new Result(t.equals("مرححبا")?"مرحبا":null,
            t.equals("hel")?Arrays.asList("help","hello"):Collections.emptyList());
    }
}
class Dialect { static boolean bankApp(String pkg){return false;} }
// Fake shaping here verifies routing/guard behavior. The real RIX2 rules run in TashkeelTest.
class TashkeelEngine {
    static final int MAX_SELECTION=400, MODE_FULL=2;
    static int mode=2, reads;
    static TashkeelEngine engine=new TashkeelEngine();
    static TashkeelEngine attached(){return engine;}
    static String previewMarkRemoval(String s,int a,int b){
        reads++;
        if ((a>0 && Character.isLetter(s.charAt(a-1))) || (b<s.length() && Character.isLetter(s.charAt(b)))) return null;
        return s.substring(a,b).equals("كِتَاب") ? "كتاب" : null;
    }
    static String previewSelection(String s,int a,int b,TashkeelEngine e,int degree){
        reads++;
        if(e==null || degree!=2 || (a>0 && Character.isLetter(s.charAt(a-1)))
            || (b<s.length() && Character.isLetter(s.charAt(b)))) return null;
        return s.substring(a,b).equals("كتاب") ? "كِتَاب" : null;
    }
}
class ExtractedTextRequest {}
class ExtractedText {
    int selectionStart, selectionEnd, startOffset, partialStartOffset = -1;
    String text;
}
class InputConnection {
    String text;
    int start, end, offset, writes, attempts;
    boolean reject, rejectSelection, unknown, partial, noNeighbours, driftBeforeCommit, driftOnReject;
    InputConnection(String text, int start, int end) { this.text=text; this.start=start; this.end=end; }
    ExtractedText getExtractedText(ExtractedTextRequest request, int flags) {
        if (unknown) return null;
        ExtractedText r = new ExtractedText();
        r.startOffset = offset;
        r.selectionStart = start-offset; r.selectionEnd = end-offset;
        r.text = text.substring(offset);
        if (partial) r.partialStartOffset = 0;
        return r;
    }
    String getSelectedText(int flags) { return text.substring(Math.min(start,end), Math.max(start,end)); }
    String getTextBeforeCursor(int count, int flags) {
        if(noNeighbours)return null;
        int p=Math.min(start,end); return text.substring(Math.max(0,p-count),p);
    }
    String getTextAfterCursor(int count,int flags) {
        if(noNeighbours)return null;
        int p=Math.max(start,end);return text.substring(p,Math.min(text.length(),p+count));
    }
    boolean setSelection(int s, int e) {
        if (rejectSelection) return false;
        if (driftBeforeCommit) { start=end=0; driftBeforeCommit=false; return true; }
        start=s; end=e; return true;
    }
    boolean commitText(String value, int flags) {
        attempts++;
        if (reject) { if (driftOnReject) start=end=0; return false; }
        int p=Math.min(start,end); text=text.substring(0,p)+value+text.substring(Math.max(start,end));
        start=end=p+value.length(); writes++;
        return true;
    }
    boolean finishComposingText() { return true; }
    boolean deleteSurroundingText(int a, int b) { throw new AssertionError("guarded edit must not delete before commit"); }
    void beginBatchEdit() {}
    void endBatchEdit() {}
}
class View {
    String[] labels; int[] totals; int suggestionClears,panel;
    int getPanel(){return panel;}
    void setSuggestions(java.util.List<String> entries){if(entries.isEmpty())suggestionClears++;}
    void showRepeat(String[] l,int[] t){labels=l;totals=t;}
}
class L { static String t(String s) {return s;} }
public class ToolTargetHarness extends InputService {
    InputConnection ic;
    final ClipboardEditor<InputConnection> clipboardEditor = new ClipboardEditor<>();
    ClipboardEditor.Ticket<InputConnection> toolUndoEditor;
    String undoBefore, undoAfter;
    int undoToolPosition = -1;
    boolean repSep, incognito, draftArmed;
    EditorPrivacy editorPrivacy=EditorPrivacy.ORDINARY;
    final EditorPrivacy.ClipboardReplay clipboardReplay=new EditorPrivacy.ClipboardReplay();
    String bankSeen, lastWord, freshClip, clipChip, prevClipVal, swapOrig, swapNew, toneFrom, toneTo;
    InputConnection swapEditor, guardEditor, ibanEditor, toneEditor;
    AlertDialog directionPreview, sendPreview;
    long sendPreviewVersion, lastKeyAt, selectionRevision;
    boolean isGuest;
    boolean guest(){return isGuest;}
    int voiceStops;
    void updateAutoCaps(){}
    void updateSuggestions(){}
    void stopVoice(){voiceStops++;}
    void endClipSearch(){}
    void clearClipEditorFilter(){}
    static final String LOCAL_ASSIST_MARK="✎ ";
    LocalAssistOffer localAssistOffer,localAssistPending;
    AlertDialog localAssistDialog;
    final Dictionary dictAr=new Dictionary(),dictEn=new Dictionary();
    int mode=Layouts.AR,fieldKind,decor,kbLayout;
    boolean suggest=true,selecting,familyTree,clipSearch,emojiSearch,arOn,enOn,dialogBlocked;
    String commandStore="", netMaster="on", netTranslate="ask"; boolean quickOn;
    long translationRevision,translationDispatched;
    String getString(String key,String def){return "quickcmds".equals(key)?commandStore:
        NetGate.MASTER_PREF.equals(key)?netMaster:NetGate.capPref(NetGate.CAP_TRANSLATE).equals(key)?netTranslate:def;}
    boolean getBoolean(String key,boolean def){return "ar".equals(key)?arOn:"en".equals(key)?enOn:"quickcmd".equals(key)?quickOn:def;}
    AlertDialog lastDialog;
    void showToolDialog(AlertDialog d){lastDialog=d;if(!dialogBlocked)d.showing=true;}
    ToolTarget repeatTarget;
    String repTicketUnit;
    int repPendingTotal;
    final View view=new View();
    final ProductivityCounters counts=new ProductivityCounters();
    void countProductivity(ProductivityCounters.Event event) { counts.record(event, previewEditorAllowed()); }
    ToolTargetHarness(String text,int start,int end) {ic=new InputConnection(text,start,end); clipboardEditor.start();}
    InputConnection getCurrentInputConnection(){return ic;}
    void exitSelecting(){}
    void toastL(String s){}
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    // ACTUAL
    public static void main(String[] args) {
        ToolTargetHarness d=new ToolTargetHarness("abc abc",0,3);
        ToolTarget target=d.captureToolTarget(d.ic,"abc",true);
        check(target!=null);
        d.ic.setSelection(4,7); d.applyToolText(target,"x"); check(d.ic.writes==0);
        d.ic.setSelection(0,3); d.ic.text="xyz abc"; d.applyToolText(target,"x"); check(d.ic.writes==0);
        d.ic.text="abc abc"; d.incognito=true; d.applyToolText(target,"x"); check(d.ic.writes==0);
        d.incognito=false; d.clipboardEditor.start(); d.applyToolText(target,"x"); check(d.ic.writes==0);
        d=new ToolTargetHarness("abc abc",7,7); d.ic.offset=4;
        target=d.captureToolTarget(d.ic,"abc",false); check(target!=null);
        d.ic.offset=0; d.ic.reject=true; d.applyToolText(target,"new");
        check(d.ic.attempts==1 && d.ic.text.equals("abc abc") && d.ic.end==7 && d.toolUndoEditor==null);
        d.ic.reject=false; d.ic.rejectSelection=true; d.applyToolText(target,"new"); check(d.ic.attempts==1);
        d.ic.rejectSelection=false; d.applyToolText(target,"new"); check(d.ic.text.equals("abc new"));
        d.ic.reject=true; check(!d.undoToolChange(d.ic) && d.ic.text.equals("abc new"));
        d.ic.reject=false; check(d.undoToolChange(d.ic) && d.ic.text.equals("abc abc") && !d.undoToolChange(d.ic));
        d=new ToolTargetHarness("abc abc",0,3);
        check(d.captureToolTarget(d.ic,"",false)==null);
        target=d.captureToolTarget(d.ic,"abc",true); d.ic.reject=true;
        d.applyToolText(target,"q"); check(d.ic.attempts==1 && d.ic.writes==0 && d.toolUndoEditor==null);
        d.ic.reject=false; d.applyToolText(target,"abcabc"); check(d.ic.text.equals("abcabc abc"));
        check(d.undoToolChange(d.ic) && d.ic.text.equals("abc abc"));
        d=new ToolTargetHarness("abc",3,3);
        target=d.captureToolTarget(d.ic,"",false); check(target!=null);
        d.ic.partial=true; d.applyToolText(target,"p"); check(d.ic.writes==0);
        d.ic.partial=false; d.ic.unknown=true; d.applyToolText(target,"p"); check(d.ic.writes==0);
        d.ic.unknown=false; d.applyToolText(target,"p"); check(d.ic.text.equals("abcp"));
        check(d.undoToolChange(d.ic) && d.ic.text.equals("abc"));
        d=new ToolTargetHarness("hello zz",5,5);
        target=d.captureToolTarget(d.ic,"",false); d.applyToolText(target,"zz");
        d.ic.setSelection(10,10); check(!d.undoToolChange(d.ic) && d.ic.text.equals("hellozz zz"));
        d=new ToolTargetHarness("لا لا لا لا ",12,12);
        d.counts.setEnabled(true);
        d.trackRepeat(d.ic," "); check(d.view.totals.length==3 && d.ic.attempts==0);
        d.onRepeatPick(8); check(d.ic.attempts==0);
        d.ic.reject=true; d.onRepeatPick(8); check(d.ic.writes==0 && d.ic.attempts==1 && d.toolUndoEditor==null && d.counts.count(ProductivityCounters.Event.REPEAT_APPEND)==0);
        d.ic.reject=false; d.trackRepeat(d.ic," "); d.onRepeatPick(8); d.onRepeatPick(8);
        check(d.ic.text.equals("لا لا لا لا لا لا لا لا ") && d.ic.writes==1);
        check(d.undoToolChange(d.ic) && d.ic.text.equals("لا لا لا لا "));
        check(d.counts.count(ProductivityCounters.Event.REPEAT_APPEND)==1 && d.counts.count(ProductivityCounters.Event.UNDO)==1);
        d=new ToolTargetHarness("aaaa aaaa",4,4);
        d.trackRepeat(d.ic,"a"); check(d.view.totals.length==4);
        d.onRepeatPick(8); d.ic.setSelection(9,9); d.onRepeatPick(8); check(d.ic.attempts==0);
        d.ic.setSelection(4,4); d.trackRepeat(d.ic,"a"); d.onRepeatPick(8); d.incognito=true;
        d.onRepeatPick(8); check(d.ic.attempts==0);
        System.out.println("Tool target: all assertions passed");
        int lifecycleChecks=0;
        d=new ToolTargetHarness("abc",0,3);
        ToolTarget old=d.captureToolTarget(d.ic,"abc",true);
        d.applyToolText(old,"def");
        check(d.toolUndoEditor!=null); lifecycleChecks++;
        ClipboardEditor.Ticket<InputConnection> ticket=d.clipboardEditor.capture(d.ic);
        AlertDialog direction=d.directionPreview=new AlertDialog(), send=d.sendPreview=new AlertDialog();
        d.onStartInput(new EditorInfo(1,0),true); // restarting=true with reused connection
        check(direction.dismissed && send.dismissed && d.sendPreviewVersion==1 && d.voiceStops==1); lifecycleChecks++;
        check(d.clipboardEditor.resolve(ticket,d.ic)==null && d.toolUndoEditor==null && !d.undoToolChange(d.ic)); lifecycleChecks++;
        d.clipboardEditor.start(); // model view-start ticket renewal; not the full Android view callback
        d.ic.text="abc"; d.ic.setSelection(0,3); int writes=d.ic.writes;
        d.applyToolText(old,"stale"); check(d.ic.writes==writes); lifecycleChecks++;
        d.applyToolText(d.captureToolTarget(d.ic,"abc",true),"new"); check(d.ic.writes==writes+1); lifecycleChecks++;
        d=new ToolTargetHarness("لا لا لا لا ",12,12);
        d.trackRepeat(d.ic," "); d.onRepeatPick(8);
        check(d.repPendingTotal==8); lifecycleChecks++;
        d.freshClip=d.clipChip=d.prevClipVal=d.lastWord="synthetic"; d.lastKeyAt=9; d.draftArmed=true;
        d.onStartInput(new EditorInfo(0x81,0),false);
        check(d.editorPrivacy==EditorPrivacy.PROTECTED && d.view.suggestionClears==1 && !d.draftArmed
            && d.freshClip==null && d.clipChip==null && d.prevClipVal==null && d.lastWord==null && d.lastKeyAt==0); lifecycleChecks++;
        check(d.repeatTarget==null && d.repPendingTotal==0 && d.view.totals==null); lifecycleChecks++;
        d.clipboardEditor.start(); d.trackRepeat(d.ic," "); d.onRepeatPick(8);
        check(d.repeatTarget==null && d.ic.writes==0); lifecycleChecks++;
        d.onStartInput(new EditorInfo(1,0),false); d.clipboardEditor.start();
        check(d.editorPrivacy==EditorPrivacy.ORDINARY && !d.clipboardReplay.mayReadOnOpen(true)); lifecycleChecks++;
        d.onStartInput(new EditorInfo(1,0x01000000),true);
        check(d.editorPrivacy==EditorPrivacy.NO_LEARNING && !d.previewEditorAllowed()); lifecycleChecks++;
        d.onFinishInput();
        check(d.editorPrivacy==EditorPrivacy.NO_EDITOR && d.clipboardEditor.capture(d.ic)==null); lifecycleChecks++;
        System.out.println("IME lifecycle extraction: "+lifecycleChecks+" passed, 0 failed");
        d=new ToolTargetHarness("x كتاب z",2,6);
        ToolTarget selected=d.captureToolTarget(d.ic,"كتاب",true);
        String preview=d.selectionMarks(selected,0,false);
        check("كِتَاب".equals(preview) && d.ic.attempts==0); // preview is a read
        d.ic.setSelection(0,1); d.onUpdateSelection(2,6,0,1,0,0);
        d.ic.setSelection(2,6); d.onUpdateSelection(0,1,2,6,0,0);
        d.applySelectionMarks(selected,0,preview,false); check(d.ic.attempts==0);
        long revision=d.selectionRevision;
        d.ic.text="xبكتاب z";
        d.applySelectionMarks(selected,revision,preview,false); check(d.ic.attempts==0); // same range, now a partial word
        d.ic.text="x كتاب z"; d.incognito=true;
        int lookups=TashkeelEngine.reads;
        d.applySelectionMarks(selected,revision,preview,false); check(d.ic.attempts==0 && TashkeelEngine.reads==lookups);
        d.incognito=false; d.isGuest=true;
        d.applySelectionMarks(selected,revision,preview,false); check(d.ic.attempts==0 && TashkeelEngine.reads==lookups);
        d.isGuest=false; TashkeelEngine.mode=0;
        d.applySelectionMarks(selected,revision,preview,false); check(d.ic.attempts==0 && TashkeelEngine.reads==lookups);
        TashkeelEngine.mode=2; d.ic.noNeighbours=true;
        d.applySelectionMarks(selected,revision,preview,false); check(d.ic.attempts==0 && TashkeelEngine.reads==lookups);
        d.ic.noNeighbours=false; d.clipboardEditor.finish(); d.clipboardEditor.start();
        d.applySelectionMarks(selected,revision,preview,false); check(d.ic.attempts==0);
        selected=d.captureToolTarget(d.ic,"كتاب",true);
        d.ic.reject=true;
        d.applySelectionMarks(selected,revision,preview,false); check(d.ic.attempts==1 && d.ic.text.equals("x كتاب z") && d.toolUndoEditor==null);
        d.ic.reject=false;
        d.applySelectionMarks(selected,revision,preview,false);
        check(d.ic.attempts==2 && d.ic.text.equals("x كِتَاب z") && d.toolUndoEditor!=null);
        check(d.undoToolChange(d.ic) && d.ic.text.equals("x كتاب z"));
        System.out.println("Selected diacritics wiring extraction: 11 passed, 0 failed");
        d=new ToolTargetHarness("مرححبا",6,6);
        List<String> strip=new ArrayList<>(Arrays.asList("آخر","مرحبا","مرحبا"));
        int calls=LocalSuggestionAssist.calls;
        d.addLocalAssist(strip,3,"مرححبا");
        check(LocalSuggestionAssist.calls==calls && d.localAssistOffer==null && strip.size()==3); // default off
        d.enOn=true; d.addLocalAssist(strip,3,"مرححبا");
        check(LocalSuggestionAssist.calls==calls && d.localAssistOffer==null); // unrelated language opt-in
        d.arOn=true; d.editorPrivacy=EditorPrivacy.PROTECTED; d.addLocalAssist(strip,3,"مرححبا");
        check(LocalSuggestionAssist.calls==calls && d.localAssistOffer==null);
        d.editorPrivacy=EditorPrivacy.ORDINARY; d.addLocalAssist(strip,3,"مرححبا");
        check(strip.equals(Arrays.asList("آخر","✎ مرحبا")) && d.ic.attempts==0); // marked, no direct duplicate
        d.openLocalAssist("مرحبا"); check(d.localAssistPending==null);
        String chip="✎ مرحبا"; d.openLocalAssist(chip); AlertDialog dialog=d.localAssistDialog;
        check(dialog.message.equals("قبل\nمرححبا\n\nبعد\nمرحبا") && d.ic.attempts==0);
        dialog.dismiss(); check(d.ic.attempts==0 && d.localAssistPending==null);
        d.addLocalAssist(strip,3,"مرححبا"); d.openLocalAssist(chip); dialog=d.localAssistDialog;
        d.ic.text="مرححبا1"; dialog.approve(); check(d.ic.attempts==0); // same caret, word grew to the right
        d.ic.text="مرححبا"; d.addLocalAssist(strip,3,"مرححبا"); d.openLocalAssist(chip); dialog=d.localAssistDialog;
        d.ic.start=d.ic.end=0; d.onUpdateSelection(6,6,0,0,0,0);
        d.ic.start=d.ic.end=6; d.onUpdateSelection(0,0,6,6,0,0);
        dialog.approve(); check(dialog.dismissed && d.ic.attempts==0);
        d.addLocalAssist(strip,3,"مرححبا"); d.openLocalAssist(chip); dialog=d.localAssistDialog;
        d.arOn=false; dialog.approve(); check(d.ic.attempts==0);
        d.arOn=true; d.addLocalAssist(strip,3,"مرححبا"); d.openLocalAssist(chip); dialog=d.localAssistDialog;
        d.onStartInput(new EditorInfo(1,0),true);
        dialog.approve(); check(d.ic.attempts==0 && dialog.dismissed);
        d.clipboardEditor.start(); d.addLocalAssist(strip,3,"مرححبا"); d.openLocalAssist(chip); dialog=d.localAssistDialog;
        d.ic.reject=true; dialog.approve(); check(d.ic.attempts==1 && d.ic.text.equals("مرححبا") && d.toolUndoEditor==null);
        d.ic.reject=false; d.addLocalAssist(strip,3,"مرححبا"); d.openLocalAssist(chip); dialog=d.localAssistDialog;
        dialog.approve(); dialog.approve(); check(d.ic.attempts==2 && d.ic.text.equals("مرحبا"));
        check(d.undoToolChange(d.ic) && d.ic.text.equals("مرححبا"));
        d=new ToolTargetHarness("hel",3,3); d.mode=Layouts.EN; d.enOn=true;
        strip=new ArrayList<>(Arrays.asList("help","hey","he"));
        d.addLocalAssist(strip,3,"hel"); d.openLocalAssist("✎ help"); dialog=d.localAssistDialog;
        check(dialog.title.equals("إكمال الكلمة") && d.ic.attempts==0);
        dialog.approve(); check(d.ic.text.equals("help"));
        System.out.println("Local suggestion wiring extraction: 16 passed, 0 failed");
        String marked="كِتَاب";
        d=new ToolTargetHarness("x "+marked+" y",2,2+marked.length());
        selected=d.captureToolTarget(d.ic,marked,true);
        TashkeelEngine.mode=0; TashkeelEngine.engine=null; // remove is explicit and does not enable the optional add engine
        check("كتاب".equals(d.selectionMarks(selected,0,true)) && d.selectionMarks(selected,0,false)==null);
        d.showSelectionMarks(selected,0,"كتاب",true); dialog=d.lastDialog;
        check(dialog.message.equals("قبل\nكِتَاب\n\nبعد\nكتاب") && d.ic.attempts==0);
        dialog.dismiss(); check(d.ic.attempts==0);
        d.showSelectionMarks(selected,0,"كتاب",true); dialog=d.lastDialog;
        d.ic.text="xب"+marked+" y"; dialog.approve(); check(d.ic.attempts==0);
        d.ic.text="x "+marked+" y"; d.showSelectionMarks(selected,0,"كتاب",true); dialog=d.lastDialog;
        d.incognito=true; dialog.approve(); check(d.ic.attempts==0);
        d.incognito=false; d.showSelectionMarks(selected,0,"كتاب",true); dialog=d.lastDialog;
        d.onStartInput(new EditorInfo(1,0),true); dialog.approve(); check(d.ic.attempts==0);
        d.clipboardEditor.start(); selected=d.captureToolTarget(d.ic,marked,true);
        d.showSelectionMarks(selected,0,"كتاب",true); dialog=d.lastDialog;
        d.ic.reject=true; dialog.approve(); check(d.ic.attempts==1 && d.ic.text.equals("x "+marked+" y"));
        d.ic.reject=false; d.showSelectionMarks(selected,0,"كتاب",true); dialog=d.lastDialog;
        dialog.approve(); check(d.ic.attempts==2 && d.ic.text.equals("x كتاب y"));
        check(d.undoToolChange(d.ic) && d.ic.text.equals("x "+marked+" y"));
        System.out.println("Selected mark removal wiring extraction: 9 passed, 0 failed");
        String sample="مرحبا يا صديقي";
        d=new ToolTargetHarness(sample,0,sample.length());
        selected=d.captureToolTarget(d.ic,sample,true);
        d.showSelectionStatistics(selected,0); dialog=d.lastDialog;
        check(dialog.title.equals("معاينة الإحصاءات") && dialog.message.contains("عدد الكلمات: 3")
            && dialog.message.contains("الحركات: 14") && dialog.message.contains("تقديري): 1") && d.ic.attempts==0);
        d.ic.setSelection(0,5); d.onUpdateSelection(0,sample.length(),0,5,0,0);
        check(d.selectionStatistics(selected,0)==null && d.ic.attempts==0);
        d.ic.setSelection(0,sample.length()); d.incognito=true;
        check(d.selectionStatistics(selected,d.selectionRevision)==null);
        d.incognito=false; d.onStartInput(new EditorInfo(0x81,0),false);
        check(d.selectionStatistics(selected,d.selectionRevision)==null);
        d.onStartInput(new EditorInfo(1,0),false); d.clipboardEditor.start();
        check(d.selectionStatistics(selected,d.selectionRevision)==null && d.ic.writes==0);
        System.out.println("Selection statistics wiring extraction: 5 passed, 0 failed");
        d=new ToolTargetHarness("قريب ",5,5);
        d.commandStore="قريب=أصلك قريباً"; d.quickOn=true;
        ToolTarget command=d.captureToolTarget(d.ic,"قريب ",false);
        d.showCommandPreview(command,"قريب","أصلك قريباً",true); dialog=d.lastDialog;
        check(dialog.message.equals("أصلك قريباً ") && d.ic.attempts==0);
        d.commandStore="قريب=نص جديد"; dialog.approve(); check(d.ic.attempts==0);
        d.commandStore="قريب=أصلك قريباً"; d.showCommandPreview(command,"قريب","أصلك قريباً",true);
        d.quickOn=false; d.lastDialog.approve(); check(d.ic.attempts==0);
        d.quickOn=true; d.showCommandPreview(command,"قريب","أصلك قريباً",true);
        d.onStartInput(new EditorInfo(1,0),true);d.lastDialog.approve();check(d.ic.attempts==0);
        d.clipboardEditor.start(); command=d.captureToolTarget(d.ic,"قريب ",false);
        d.showCommandPreview(command,"قريب","أصلك قريباً",true); d.lastDialog.approve();
        check(d.ic.text.equals("أصلك قريباً ") && d.undoToolChange(d.ic) && d.ic.text.equals("قريب "));
        System.out.println("Quick command stale-review extraction: 5 passed, 0 failed");
        d=new ToolTargetHarness("prefix abc",10,10);
        ToolTarget staged=d.captureToolTarget(d.ic,"abc",false);
        d.ic.driftBeforeCommit=true;
        d.applyToolText(staged,"changed"); check(d.ic.attempts==0 && d.ic.end==0 && d.ic.text.equals("prefix abc"));
        d.ic.start=d.ic.end=10; d.ic.reject=true; d.ic.driftOnReject=true;
        d.applyToolText(staged,"changed"); check(d.ic.attempts==1 && d.ic.end==0 && d.ic.text.equals("prefix abc"));
        d.ic.start=d.ic.end=10; d.ic.driftOnReject=false;
        d.applyToolText(staged,"changed"); check(d.ic.attempts==2 && d.ic.end==10 && d.ic.text.equals("prefix abc"));
        System.out.println("Preview rollback extraction: 3 passed, 0 failed");
        d=new ToolTargetHarness("first next",10,10);
        d.ic.reject=true;
        check(!d.replaceText(d.ic,"next",false,"NEXT") && d.ic.text.equals("first next") && d.ic.end==10 && d.ic.attempts==1);
        d.ic.reject=false;
        check(d.replaceText(d.ic,"next",false,"NEXT") && d.ic.text.equals("first NEXT") && d.ic.attempts==2);
        check(d.undoToolChange(d.ic) && d.ic.text.equals("first next"));
        d.ic.setSelection(0,5); d.editorPrivacy=EditorPrivacy.PROTECTED;
        check(!d.replaceText(d.ic,"first",true,"FIRST") && d.ic.text.equals("first next"));
        d.editorPrivacy=EditorPrivacy.ORDINARY;
        check(!d.replaceText(d.ic,"next",true,"NEXT") && d.ic.text.equals("first next"));
        System.out.println("Legacy guarded replacement extraction: 5 passed, 0 failed");
        d=new ToolTargetHarness("same same",0,4); d.translationRevision=1;
        ToolTarget translation=d.captureToolTarget(d.ic,"same",true);
        check(!d.translationDispatchAllowed(translation,1,0,false) && d.translationDispatchAllowed(translation,1,0,true));
        d.ic.setSelection(5,9);
        check(!d.translationDispatchAllowed(translation,1,0,true));
        d.ic.setSelection(0,4); d.onUpdateSelection(5,9,0,4,0,0);
        check(!d.translationDispatchAllowed(translation,1,0,true));
        long tRev=d.selectionRevision; d.netMaster="off";
        check(!d.translationDispatchAllowed(translation,1,tRev,true));
        d.netMaster="on"; d.netTranslate="on";
        check(!d.translationDispatchAllowed(translation,1,tRev,true) && d.translationDispatchAllowed(translation,1,tRev,false));
        d.netTranslate="ask"; d.onStartInput(new EditorInfo(1,0),true);
        check(!d.translationDispatchAllowed(translation,1,tRev,true));
        d.clipboardEditor.start(); translation=d.captureToolTarget(d.ic,"same",true); d.translationRevision++;
        check(!d.translationDispatchAllowed(translation,1,tRev,true) && d.translationDispatchAllowed(translation,2,tRev,true));
        check(d.claimTranslationDispatch(translation,2,tRev,true) && !d.claimTranslationDispatch(translation,2,tRev,true));
        System.out.println("Translation authorization extraction: 8 passed, 0 failed (no transport)");
        d=new ToolTargetHarness("token",5,5);
        ToolTarget shortcut=d.captureToolTarget(d.ic,"token",false);
        check(!d.commitClipShortcut(shortcut,0,null) && d.ic.attempts==0 && d.ic.text.equals("token"));
        d.ic.setSelection(0,0); d.onUpdateSelection(5,5,0,0,0,0);
        check(!d.commitClipShortcut(shortcut,0,"expansion") && d.ic.text.equals("token"));
        d.ic.setSelection(5,5); d.onUpdateSelection(0,0,5,5,0,0);
        shortcut=d.captureToolTarget(d.ic,"token",false); d.ic.reject=true;
        check(!d.commitClipShortcut(shortcut,d.selectionRevision,"expansion") && d.ic.text.equals("token"));
        d.ic.reject=false;
        check(d.commitClipShortcut(shortcut,d.selectionRevision,"expansion") && d.ic.text.equals("expansion"));
        check(d.undoToolChange(d.ic) && d.ic.text.equals("token"));
        System.out.println("Clipboard shortcut commit extraction: 5 passed, 0 failed");
        for (int i=0;i<2048;i++) {
            String oldText=i%2==0?"اختبار":"sample",newText=i%2==0?"نَصّ":"checked";
            d=new ToolTargetHarness(oldText+" "+oldText,0,oldText.length());
            ToolTarget previous=d.captureToolTarget(d.ic,oldText,true);
            d.onStartInput(new EditorInfo(1,0),true);d.clipboardEditor.start();
            check(!d.applyToolText(previous,newText) && d.ic.attempts==0);
            ToolTarget now=d.captureToolTarget(d.ic,oldText,true);
            check(d.applyToolText(now,newText) && d.ic.text.equals(newText+" "+oldText));
            check(d.undoToolChange(d.ic) && d.ic.text.equals(oldText+" "+oldText));
        }
        System.out.println("Guarded edit stress: 2,048 simulated visits, stale refusal plus apply and undo on each; no failures");
    }
}
'''
with TemporaryDirectory() as temp:
    path = Path(temp)
    test = path / 'ToolTargetHarness.java'
    test.write_text(harness.replace('// ACTUAL', actual), encoding='utf-8')
    ticket = path / 'ClipboardEditor.java'
    ticket.write_text((root / 'ClipboardEditor.java').read_text(encoding='utf-8').split('\n', 1)[1], encoding='utf-8')
    repeat = path / 'RepeatOffer.java'
    repeat.write_text((root / 'RepeatOffer.java').read_text(encoding='utf-8').split('\n', 1)[1], encoding='utf-8')
    counts = path / 'ProductivityCounters.java'
    counts.write_text((root / counts.name).read_text(encoding='utf-8').split('\n', 1)[1], encoding='utf-8')
    privacy = path / 'EditorPrivacy.java'
    privacy.write_text((root / privacy.name).read_text(encoding='utf-8').split('\n', 1)[1], encoding='utf-8')
    stats = path / 'SelectionStats.kt'
    stats.write_text((root / stats.name).read_text(encoding='utf-8').split('\n', 1)[1], encoding='utf-8')
    stats_jar = path / 'selection-stats.jar'
    subprocess.run(['kotlinc', '-nowarn', str(stats), '-include-runtime', '-d', str(stats_jar)], check=True)
    quick = path / 'QuickCmd.java'
    quick.write_text((root / quick.name).read_text(encoding='utf-8').split('\n', 1)[1], encoding='utf-8')
    net = path / 'NetGate.java'
    net.write_text((root / net.name).read_text(encoding='utf-8').split('\n', 1)[1], encoding='utf-8')
    vault = path / 'SyncVault.java'
    vault.write_text('class SyncVault { static class SyncRefused extends RuntimeException { SyncRefused(String s){super(s);} } }')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-cp', str(stats_jar), '-d', temp, str(test), str(ticket), str(repeat), str(counts), str(privacy), str(quick), str(net), str(vault)], check=True)
    subprocess.run(['java', '-Xmx64m', '-cp', os.pathsep.join((temp, str(stats_jar))), 'ToolTargetHarness'], check=True)
