package me.onj.phonon.android;

import java.util.ArrayList;
import java.util.List;

final class ReadingFallback {
    static final String KEY = "readingFallbackVoice";
    private static final int MAX_RUNS = 32;

    record Run(String text, int offset, boolean usesFallback) {}
    record LanguageSpan(int start, int end, String locale) {}

    static boolean supports(String primary, String fallback) {
        return !primary.isEmpty() && !fallback.isEmpty() && !language(primary).equals(language(fallback));
    }

    private static String language(String tag) {
        int end = 0;
        while (end < tag.length() && tag.charAt(end) != '-' && tag.charAt(end) != '_') end++;
        String code = tag.substring(0, end).toLowerCase(java.util.Locale.ROOT);
        return "nb".equals(code) ? "no" : code;
    }

    private static Character.UnicodeScript script(String language) {
        return switch (language) {
            case "ar" -> Character.UnicodeScript.ARABIC;
            case "hi" -> Character.UnicodeScript.DEVANAGARI;
            case "ja" -> Character.UnicodeScript.HIRAGANA;
            case "ko" -> Character.UnicodeScript.HANGUL;
            default -> Character.UnicodeScript.LATIN;
        };
    }

    static List<Run> runs(String text, String primary, String fallback) {
        return runs(text, primary, fallback, List.of());
    }

    static List<Run> runs(String text, String primary, String fallback, List<LanguageSpan> tags) {
        if (!supports(primary, fallback) || text.isEmpty()) return unchanged(text);
        var target = script(language(fallback));
        boolean distinguishable = target != script(language(primary));
        if (!distinguishable && tags.isEmpty()) return unchanged(text);
        List<Run> runs = new ArrayList<>();
        Boolean previous = null;
        int start = 0, spanIndex = 0;
        String alternate = language(fallback);
        for (int offset = 0; offset < text.length();) {
            int codePoint = text.codePointAt(offset);
            while (spanIndex < tags.size() && tags.get(spanIndex).end() <= offset) spanIndex++;
            var tag = spanIndex < tags.size() ? tags.get(spanIndex) : null;
            Boolean route = null;
            if (tag != null && offset >= tag.start()) {
                route = alternate.equals(language(tag.locale()));
            } else if (Character.isLetter(codePoint)) {
                var seen = Character.UnicodeScript.of(codePoint);
                if (seen == Character.UnicodeScript.KATAKANA || seen == Character.UnicodeScript.HAN) {
                    seen = Character.UnicodeScript.HIRAGANA;
                }
                route = distinguishable && seen == target;
            }
            if (route != null) {
                if (previous != null && !previous.equals(route)) {
                    if (runs.size() == MAX_RUNS - 1) return unchanged(text);
                    runs.add(new Run(text.substring(start, offset), start, previous));
                    start = offset;
                }
                previous = route;
            }
            offset += Character.charCount(codePoint);
        }
        runs.add(new Run(text.substring(start), start, Boolean.TRUE.equals(previous)));
        return runs;
    }

    private static List<Run> unchanged(String text) { return List.of(new Run(text, 0, false)); }
}
