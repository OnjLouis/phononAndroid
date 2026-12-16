package me.onj.phonon.android;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

final class ControlPrompt {
    private static final String SPOKEN = "Control";
    private static final String WHITESPACE = "\\s\\p{Z}\\u0085";
    private static final Pattern ABBREVIATION = Pattern.compile(
            "(?<![^" + WHITESPACE + "])[\\[(]?(ctrl)[\\])]?[.,;:!?]?(?![^" + WHITESPACE
                    + "]|[" + WHITESPACE + "]*\\+)", Pattern.CASE_INSENSITIVE);

    record Edit(int outputStart, int sourceLength) {}

    record Result(String text, List<Edit> edits) {
        int sourceOffset(int outputOffset) {
            int added = 0;
            for (Edit edit : edits) {
                int offset = outputOffset - edit.outputStart();
                if (offset < 0) break;
                // Native markers refer to the expanded text; Android expects the original UTF-16 offsets.
                if (offset <= SPOKEN.length()) {
                    return edit.outputStart() - added + offset * edit.sourceLength() / SPOKEN.length();
                }
                added += SPOKEN.length() - edit.sourceLength();
            }
            return outputOffset - added;
        }
    }

    static Result prepare(String text, Locale locale, boolean trackOffsets) {
        if (!"en".equals(locale.getLanguage())) return new Result(text, List.of());
        var matches = ABBREVIATION.matcher(text);
        if (!matches.find()) return new Result(text, List.of());
        var speech = new StringBuilder(text.length());
        List<Edit> edits = trackOffsets ? new ArrayList<>() : List.of();
        int end = 0;
        do {
            speech.append(text, end, matches.start(1));
            end = matches.end(1);
            if (trackOffsets) edits.add(new Edit(speech.length(), end - matches.start(1)));
            speech.append(SPOKEN);
        } while (matches.find());
        return new Result(speech.append(text, end, text.length()).toString(), edits);
    }

    private ControlPrompt() {}
}
