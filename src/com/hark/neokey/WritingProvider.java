package com.hark.neokey;

/** Draft operations exposed to the offline writing screen. No credential or transport arguments. */
interface WritingProvider {
    String summarize(String draft, int sentenceLimit);
    String rephrase(String draft, String style);
    String[] tones(String draft);
}

/** Offline route. Intentionally no preference lookup, provider discovery, or cloud fallback. */
final class LocalWritingProvider implements WritingProvider {
    static final WritingProvider INSTANCE = new LocalWritingProvider();
    private LocalWritingProvider() { }

    @Override public String summarize(String draft, int sentenceLimit) {
        return Assistant.summarize(draft, sentenceLimit);
    }
    @Override public String rephrase(String draft, String style) {
        return Assistant.rephrase(draft, style);
    }
    @Override public String[] tones(String draft) {
        return Assistant.tones(draft);
    }
}
