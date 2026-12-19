package com.hark.neokey;

/** In-memory, main-thread-only state for an individual Writer Activity instance. */
final class WriterRequest {
    static final class Snapshot {
        final String draft, model, style;
        private final long revision;
        private Snapshot(long revision, String draft, String model, String style) {
            this.revision = revision;
            this.draft = draft;
            this.model = model;
            this.style = style;
        }
    }

    private long revision;
    private boolean active, closed;
    private Snapshot pending, running;

    void resume() { if (!closed) active = true; }
    void pause() { active = false; changed(); }
    void close() { pause(); closed = true; running = null; }
    void changed() { revision++; pending = null; }
    boolean busy() { return running != null; }

    Snapshot prepare(String draft, String model, String style) {
        if (!active || busy() || pending != null || draft.trim().isEmpty()) return null;
        return pending = new Snapshot(revision, draft, model, style);
    }

    void cancel(Snapshot snapshot) { if (pending == snapshot) pending = null; }

    boolean begin(Snapshot snapshot, String draft, String model, String style) {
        if (snapshot == null || pending != snapshot || busy()) return false;
        pending = null;
        if (!matches(snapshot, draft, model, style)) return false;
        running = snapshot;
        return true;
    }

    boolean finish(Snapshot snapshot, String draft, String model, String style) {
        if (snapshot == null || running != snapshot) return false;
        running = null;
        return matches(snapshot, draft, model, style);
    }

    private boolean matches(Snapshot snapshot, String draft, String model, String style) {
        return active && revision == snapshot.revision && snapshot.draft.equals(draft)
                && snapshot.model.equals(model) && snapshot.style.equals(style);
    }
}
