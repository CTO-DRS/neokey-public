package com.hark.neokey;

import java.util.ArrayList;
import java.util.List;

/** On-demand, local recommendations for one explicit selection. No editor, storage, or network access. */
final class ContextTools {
    static final int MAX_SELECTION = 400;
    enum Action { LIST, SEPARATORS, DIGITS, CASE, REPEAT, TASHKEEL, REMOVE_MARKS, STATS }

    static List<Action> suggest(String selection) {
        List<Action> actions = new ArrayList<>();
        if (selection == null || selection.length() > MAX_SELECTION || selection.trim().isEmpty()) return actions;
        if (TextList.eligible(selection)) {
            actions.add(Action.LIST);
            actions.add(Action.SEPARATORS);
        }
        if (!selection.equals(TextTools.swapDigits(selection))) actions.add(Action.DIGITS);
        if (!selection.equals(TextTools.cycleCase(selection))) actions.add(Action.CASE);
        if (selection.length() <= 100) actions.add(Action.REPEAT);
        return actions;
    }

    private ContextTools() { }
}
