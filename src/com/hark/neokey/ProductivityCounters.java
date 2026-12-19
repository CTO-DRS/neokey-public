package com.hark.neokey;

/** Process-session totals only. The API cannot receive content, timestamps, or app identifiers. */
final class ProductivityCounters {
    static final String PREF_ENABLED = "productivity_counts";
    static final ProductivityCounters SESSION = new ProductivityCounters();
    enum Event { EDIT, REPEAT_APPEND, UNDO }
    private boolean enabled;
    private final long[] values = new long[Event.values().length];

    synchronized void setEnabled(boolean on) {
        enabled = on;
        if (!on) java.util.Arrays.fill(values, 0);
    }

    synchronized void record(Event event, boolean editorAllowed) {
        if (!enabled || !editorAllowed || event == null) return;
        int i = event.ordinal();
        if (values[i] < Long.MAX_VALUE) values[i]++;
    }

    synchronized long count(Event event) { return values[event.ordinal()]; }
}
