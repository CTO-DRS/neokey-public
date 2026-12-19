package com.hark.neokey;

public final class WriterRequestTest {
    private static int passed;
    private static void check(boolean pass, String label) {
        if (!pass) throw new AssertionError(label);
        passed++;
    }
    public static void main(String[] args) {
        String original = "  سطر أول\nLine ٢  ", model = "model-a", style = "formal";
        WriterRequest r = new WriterRequest();
        check(r.prepare(original, model, style) == null, "not resumed");
        r.resume();
        check(r.prepare("  \n", model, style) == null, "empty draft");
        WriterRequest.Snapshot reviewed = r.prepare(original, model, style);
        check(reviewed.draft.equals(original) && reviewed.model.equals(model) && reviewed.style.equals(style), "exact bytes, model and style");
        check(r.prepare("another", model, style) == null, "one pending dialog");
        check(!r.begin(reviewed, "another", model, style), "unreviewed text refused");
        check(!r.begin(reviewed, original, model, style), "no replay of refused confirmation");
        reviewed = r.prepare(original, model, style);
        r.changed();
        check(!r.begin(reviewed, original, model, style), "edit/revert still invalidates review");
        reviewed = r.prepare(original, model, style);
        check(!r.begin(reviewed, original, "model-b", style), "changed model refused");
        reviewed = r.prepare(original, model, style);
        check(!r.begin(reviewed, original, model, "casual"), "changed style refused");
        reviewed = r.prepare(original, model, style);
        r.cancel(reviewed);
        check(!r.begin(reviewed, original, model, style), "dismissed review refused");
        reviewed = r.prepare(original, model, style);
        r.pause(); r.resume();
        check(!r.begin(reviewed, original, model, style), "pause and resume cannot recover consent");
        WriterRequest.Snapshot fresh = r.prepare(original, model, style);
        r.cancel(reviewed);
        check(r.begin(fresh, original, model, style) && r.busy(), "matching fresh review dispatches once");
        check(!r.begin(fresh, original, model, style) && r.prepare(original, model, style) == null, "single flight");
        check(!r.finish(reviewed, original, model, style) && r.busy(), "old completion cannot release current flight");
        r.changed();
        check(!r.finish(fresh, original, model, style) && !r.busy(), "late result discarded even if draft reverted");
        fresh = r.prepare(original, model, style);
        check(r.begin(fresh, original, model, style), "new flight after discard");
        check(!r.finish(fresh, "an intervening edit", model, style), "result must match original text");
        fresh = r.prepare(original, model, style);
        check(r.begin(fresh, original, model, style) && !r.finish(fresh, original, "model-b", style), "old model response discarded");
        fresh = r.prepare(original, model, style);
        r.begin(fresh, original, model, style);
        r.pause(); r.resume();
        check(!r.finish(fresh, original, model, style) && !r.busy(), "paused activity discards late result on return");
        fresh = r.prepare(original, model, style);
        r.begin(fresh, original, model, style);
        check(r.finish(fresh, original, model, style) && !r.finish(fresh, original, model, style), "fresh completion consumed once");
        fresh = r.prepare(original, model, style);
        r.begin(fresh, original, model, style);
        WriterRequest replacement = new WriterRequest();
        replacement.resume();
        check(!replacement.finish(fresh, original, model, style), "recreated activity rejects old flight");
        r.close(); r.resume();
        check(!r.finish(fresh, original, model, style) && r.prepare(original, model, style) == null, "destroy is terminal");
        System.out.println("WriterRequestTest: " + passed + " passed, 0 failed");
    }
}
