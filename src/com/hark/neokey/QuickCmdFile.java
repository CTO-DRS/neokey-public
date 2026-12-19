package com.hark.neokey;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Strict offline codec and preview planner. No Android, destination selection or writes. */
final class QuickCmdFile {
    private static final String HEADER = "NEOKEY-QUICK-COMMANDS\t1\n";
    static final int MAX_BYTES = 34_000;
    static final int MAX_QUERY = 80;

    static final class ImportPlan {
        final int added, identical, keptConflict, refusedCapacity;
        final List<String> addedTriggers;
        private final String base, merged;
        private ImportPlan(String base, String merged, List<String> add, int same, int conflict, int capacity) {
            this.base = base; this.merged = merged; added = add.size(); identical = same;
            addedTriggers = Collections.unmodifiableList(new ArrayList<>(add));
            keptConflict = conflict; refusedCapacity = capacity;
        }
        /** null means stale or no mutation. Caller owns explicit Apply and the actual write. */
        String applyTo(String current) { return base.equals(current) && added > 0 ? merged : null; }
    }

    /** Consume no more than the bounded payload plus one probe byte. The caller closes the stream. */
    static byte[] readBounded(InputStream in) throws IOException {
        if (in == null) return null;
        byte[] chunk = new byte[2048];
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(2048);
        while (bytes.size() < MAX_BYTES) {
            int n = in.read(chunk, 0, Math.min(chunk.length, MAX_BYTES - bytes.size()));
            if (n < 0) return bytes.toByteArray();
            if (n == 0) {
                int b = in.read();
                if (b < 0) return bytes.toByteArray();
                bytes.write(b);
            } else bytes.write(chunk, 0, n);
        }
        return in.read() < 0 ? bytes.toByteArray() : null;
    }

    /** Export only a complete, valid snapshot. The caller decides where to save the bytes. */
    static byte[] encode(String current) {
        if (parseStore(current) == null) return null;
        byte[] bytes = (HEADER + current).getBytes(StandardCharsets.UTF_8);
        return bytes.length <= MAX_BYTES ? bytes : null;
    }

    /** Merge without overwriting or evicting any existing command. Refused or corrupt files return null. */
    static ImportPlan preview(String current, byte[] bytes) {
        if (bytes == null || bytes.length > MAX_BYTES || bytes.length < HEADER.length()) return null;
        String content;
        try {
            content = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) { return null; }
        if (!content.startsWith(HEADER)) return null;
        Map<String,String> base = parseStore(current), incoming = parseStore(content.substring(HEADER.length()));
        if (base == null || incoming == null) return null;
        List<String> add = new ArrayList<>();
        int same = 0, conflict = 0, capacity = 0;
        for (Map.Entry<String,String> row : incoming.entrySet()) {
            String old = base.get(row.getKey());
            if (old != null) {
                if (old.equals(row.getValue())) same++;
                else conflict++;
            } else if (base.size() >= QuickCmd.MAX_CMDS) capacity++;
            else { base.put(row.getKey(), row.getValue()); add.add(row.getKey()); }
        }
        StringBuilder merged = new StringBuilder();
        for (Map.Entry<String,String> row : base.entrySet()) {
            if (merged.length() > 0) merged.append('\n');
            merged.append(row.getKey()).append('=').append(row.getValue());
        }
        return new ImportPlan(current, merged.toString(), add, same, conflict, capacity);
    }

    /** Search a user's explicit saved-command list, never editor text. Order and display text stay exact. */
    static List<String[]> search(String current, String query) {
        List<String[]> out = new ArrayList<>();
        if (current == null || current.length() > QuickCmd.MAX_CMDS * (QuickCmd.MAX_TRIGGER + QuickCmd.MAX_TEXT + 2)
                || query == null || query.length() > MAX_QUERY) return out;
        String needle = searchKey(query).trim();
        for (String[] row : QuickCmd.list(current)) {
            if (needle.isEmpty() || searchKey(row[0]).contains(needle) || searchKey(row[1]).contains(needle)) out.add(row);
        }
        return out;
    }

    private static String searchKey(String s) {
        StringBuilder normalized = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '\u064B' && ch <= '\u0652') continue;
            normalized.append(ch);
        }
        return normalized.toString().toLowerCase(Locale.ROOT);
    }

    private static Map<String,String> parseStore(String store) {
        if (store == null || store.length() > QuickCmd.MAX_CMDS * (QuickCmd.MAX_TRIGGER + QuickCmd.MAX_TEXT + 2)) return null;
        Map<String,String> result = new LinkedHashMap<>();
        if (store.isEmpty()) return result;
        for (String row : store.split("\n", -1)) {
            int separator = row.indexOf('=');
            if (separator <= 0 || result.size() >= QuickCmd.MAX_CMDS) return null;
            String key = row.substring(0, separator), value = row.substring(separator + 1);
            if (QuickCmd.validate(key,value) != null || !safe(key, false) || !safe(value, true)
                    || result.put(key, value) != null) return null;
        }
        return result;
    }

    private static boolean safe(String text, boolean expansion) {
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            int type = Character.getType(cp);
            if (type == Character.SURROGATE || type == Character.CONTROL
                    || type == Character.LINE_SEPARATOR || type == Character.PARAGRAPH_SEPARATOR
                    || (type == Character.FORMAT && !(expansion && (cp == 0x200C || cp == 0x200D)))
                    || (!expansion && Character.isSpaceChar(cp))) return false;
        }
        return true;
    }

    private QuickCmdFile() { }
}
