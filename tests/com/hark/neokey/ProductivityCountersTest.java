package com.hark.neokey;

import static com.hark.neokey.ProductivityCounters.Event.*;

public final class ProductivityCountersTest {
    public static void main(String[] args) {
        ProductivityCounters c = new ProductivityCounters();
        c.record(EDIT, true);
        eq(0, c.count(EDIT));
        c.setEnabled(true);
        c.record(EDIT, true); c.record(REPEAT_APPEND, true);
        c.record(UNDO, false); c.record(null, true);
        eq(1, c.count(EDIT)); eq(1, c.count(REPEAT_APPEND)); eq(0, c.count(UNDO));
        c.record(UNDO, true); eq(1, c.count(UNDO));
        c.setEnabled(true); eq(1, c.count(EDIT));
        c.setEnabled(false); c.record(EDIT, true);
        eq(0, c.count(EDIT)); eq(0, c.count(REPEAT_APPEND)); eq(0, c.count(UNDO));
        c.setEnabled(true); c.record(EDIT, true); eq(1, c.count(EDIT));
        System.out.println("ProductivityCountersTest: 10 passed, 0 failed");
    }
    private static void eq(long want, long got) { if (want != got) throw new AssertionError(want + " != " + got); }
}
