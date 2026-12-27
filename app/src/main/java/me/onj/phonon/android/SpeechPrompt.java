package me.onj.phonon.android;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

final class SpeechPrompt {
    private static final String SPOKEN = "Control";
    private static final String WHITESPACE = "\\s\\p{Z}\\u0085";
    private static final Pattern ABBREVIATION = Pattern.compile(
            "(?<![^" + WHITESPACE + "])[\\[(]?(ctrl)[\\])]?[.,;:!?]?(?![^" + WHITESPACE
                    + "]|[" + WHITESPACE + "]*\\+)", Pattern.CASE_INSENSITIVE);

    record Edit(int outputStart, int sourceLength, int outputLength) {}

    record Result(String text, List<Edit> edits) {
        int sourceStart(int outputOffset) { return sourceOffset(outputOffset, false); }
        int sourceEnd(int outputOffset) { return sourceOffset(outputOffset, true); }

        private int sourceOffset(int outputOffset, boolean end) {
            int added = 0;
            for (Edit edit : edits) {
                int offset = outputOffset - edit.outputStart();
                if (offset < 0) break;
                if (offset < edit.outputLength()) {
                    // A named character can generate several words, none of which maps to part of the glyph.
                    return edit.outputStart() - added + (end && offset != 0 ? edit.sourceLength() : 0);
                }
                added += edit.outputLength() - edit.sourceLength();
            }
            return outputOffset - added;
        }
    }

    static Result prepare(String text, Locale locale, boolean trackOffsets) {
        if ("fr".equals(locale.getLanguage()) && text.length() >= 7 && text.length() <= 96) {
            var position = FrenchPosition.prepare(text, trackOffsets);
            if (position != null) return position;
        }
        String spelling = SpellingPrompts.name(text, locale);
        if (spelling != null) {
            List<Edit> edits = trackOffsets ? List.of(new Edit(0, text.length(), spelling.length())) : List.of();
            return new Result(spelling, edits);
        }
        if (!"en".equals(locale.getLanguage())) return KoreanEmoji.expand(text, trackOffsets, locale.getLanguage());
        var matches = ABBREVIATION.matcher(text);
        if (!matches.find()) return new Result(text, List.of());
        var speech = new StringBuilder(text.length());
        List<Edit> edits = trackOffsets ? new ArrayList<>() : List.of();
        int end = 0;
        do {
            speech.append(text, end, matches.start(1));
            end = matches.end(1);
            if (trackOffsets) edits.add(new Edit(speech.length(), end - matches.start(1), SPOKEN.length()));
            speech.append(SPOKEN);
        } while (matches.find());
        return new Result(speech.append(text, end, text.length()).toString(), edits);
    }

    private SpeechPrompt() {}
}
