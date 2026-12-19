package com.hark.neokey;

/** Synthetic editor lifecycle; no Android process or real clipboard required. */
public final class ClipboardEditorTest {
    private static int passed;

    private static void check(String name, boolean actual) {
        if (!actual) throw new AssertionError(name);
        passed++;
        System.out.println("PASS " + name);
    }

    public static void main(String[] args) {
        ClipboardEditor<Object> editors = new ClipboardEditor<>();
        Object first = new Object(), second = new Object();
        check("no capture before start", editors.capture(first) == null);
        editors.start();
        check("no capture without a connection", editors.capture(null) == null);
        ClipboardEditor.Ticket<Object> one = editors.capture(first);
        ClipboardEditor.Ticket<Object> many = editors.capture(first);
        check("same editor single paste", editors.resolve(one, first) == first);
        check("same editor multi paste", editors.resolve(many, first) == first);
        check("replacement before lifecycle notification", editors.resolve(one, second) == null);
        check("connection disappearing drops pending paste", editors.resolve(one, null) == null);
        editors.finish();
        check("keyboard hidden or input finished drops pending paste", editors.resolve(many, first) == null);
        check("cannot queue a paste while inactive", editors.capture(first) == null);
        editors.start();
        check("return to same connection cannot revive previous paste", editors.resolve(one, first) == null);
        ClipboardEditor.Ticket<Object> restarted = editors.capture(first);
        editors.start();
        check("restart invalidates paste even when wrapper is reused", editors.resolve(restarted, first) == null);
        check("new editor can receive its own paste", editors.resolve(editors.capture(second), second) == second);
        System.out.println("RESULT " + passed + " passed, 0 failed");
    }
}
