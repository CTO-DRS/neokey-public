package com.hark.neokey;

/** A bounded, transient witness for a caret-only preview. Never logged, saved or transmitted. */
final class CaretContext {
    static final int WINDOW = 12;
    private final String left, right;
    private CaretContext(String left,String right){this.left=left;this.right=right;}

    static CaretContext capture(CharSequence before, CharSequence after) {
        if (before == null || after == null || before.length() > WINDOW || after.length() > WINDOW) return null;
        return new CaretContext(before.toString(), after.toString());
    }

    boolean matches(CharSequence before, CharSequence after) {
        return before != null && after != null && left.contentEquals(before) && right.contentEquals(after);
    }
}
