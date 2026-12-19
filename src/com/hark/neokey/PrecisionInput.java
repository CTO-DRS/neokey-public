package com.hark.neokey;

/** Explicit punctuation, programming symbols and Markdown. No silent edits on typed keys. */
final class PrecisionInput {
    static final int MAX_SELECTION = 400;
    enum Item {
        PARENS("أقواس دائرية", "(", ")"),
        BRACKETS("أقواس مربعة", "[", "]"),
        BRACES("أقواس معقوفة", "{", "}"),
        QUOTES("علامتا اقتباس", "«", "»"),
        BOLD("ماركداون: عريض", "**", "**"),
        CODE("ماركداون: كود", "`", "`"),
        BLOCK("ماركداون: كتلة كود", "```\n", "\n```"),
        ARROW("سهم برمجي  ->", "->", ""),
        FAT_ARROW("سهم برمجي  =>", "=>", ""),
        NOT_EQUAL("لا يساوي  !=", "!=", ""),
        LOGICAL_AND("و المنطقية  &&", "&&", "");
        final String label, prefix, suffix;
        Item(String label, String prefix, String suffix) {
            this.label = label;
            this.prefix = prefix;
            this.suffix = suffix;
        }
        boolean insertsOnly() { return suffix.isEmpty(); }
    }

    static String render(Item item, String selection) {
        if (item == null || selection == null || selection.length() > MAX_SELECTION
                || (item.insertsOnly() && !selection.isEmpty())) return null;
        if (item == Item.CODE || item == Item.BLOCK) {
            if (item == Item.CODE && (selection.indexOf('\n') >= 0 || selection.indexOf('\r') >= 0)) return null;
            int size = item == Item.BLOCK ? 3 : 1, run = 0;
            for (int i = 0; i < selection.length(); i++) {
                run = selection.charAt(i) == '`' ? run + 1 : 0;
                size = Math.max(size, run + 1);
            }
            StringBuilder marker = new StringBuilder(size);
            for (int i = 0; i < size; i++) marker.append('`');
            String fence = marker.toString();
            if (item == Item.BLOCK) return fence + "\n" + selection + "\n" + fence;
            boolean pad = selection.startsWith("`") || selection.endsWith("`")
                    || (selection.startsWith(" ") && selection.endsWith(" ") && !selection.trim().isEmpty());
            return fence + (pad ? " " : "") + selection + (pad ? " " : "") + fence;
        }
        return item.prefix + selection + item.suffix;
    }

    private PrecisionInput() { }
}
