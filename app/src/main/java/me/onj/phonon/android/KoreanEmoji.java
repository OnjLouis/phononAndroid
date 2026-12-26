package me.onj.phonon.android;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class KoreanEmoji {
    // Load only on the first request per language containing a possible emoji.
    private static final class Names {
        final Map<String, String> values;
        final int longest;
        Names(String language) {
            values = load(language);
            longest = values.keySet().stream().mapToInt(String::length).max().orElse(0);
        }

        private static Map<String, String> load(String language) {
            var stream = KoreanEmoji.class.getResourceAsStream("/phonon-" + language + "-emoji.tsv");
            if (stream == null) return Map.of();
            var names = new HashMap<String, String>();
            try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    int tab = line.indexOf('\t');
                    if (tab > 0) names.put(line.substring(0, tab), line.substring(tab + 1));
                }
            } catch (IOException failure) {
                return Map.of();
            }
            return names;
        }
    }

    private static final class AR { static final Names table = new Names("ar"); }
    private static final class FI { static final Names table = new Names("fi"); }
    private static final class HI { static final Names table = new Names("hi"); }
    private static final class IT { static final Names table = new Names("it"); }
    private static final class JA { static final Names table = new Names("ja"); }
    private static final class KO { static final Names table = new Names("ko"); }
    private static final class NL { static final Names table = new Names("nl"); }
    private static final class NO { static final Names table = new Names("no"); }
    private static final class PL { static final Names table = new Names("pl"); }
    private static final class SV { static final Names table = new Names("sv"); }

    private static Names names(String language) {
        switch (language) {
            case "ar": return AR.table;
            case "fi": return FI.table;
            case "hi": return HI.table;
            case "it": return IT.table;
            case "ja": return JA.table;
            case "ko": return KO.table;
            case "nl": return NL.table;
            case "nb": case "no": return NO.table;
            case "pl": return PL.table;
            case "sv": return SV.table;
            default: return null;
        }
    }

    static SpeechPrompt.Result expand(String text, boolean trackOffsets, String language) {
        Names table = null;
        StringBuilder output = null;
        List<SpeechPrompt.Edit> edits = trackOffsets ? new ArrayList<>() : List.of();
        int copied = 0;
        for (int start = 0; start < text.length();) {
            int point = text.codePointAt(start);
            int next = start + Character.charCount(point);
            boolean decorated = next < text.length() && (text.charAt(next) == '\ufe0f' || text.charAt(next) == '\u20e3');
            if ((point < 0x2000 && !decorated) || (point >= 0xac00 && point <= 0xd7a3)) {
                start = next;
                continue;
            }
            // Prefer an entire flag, skin tone or joined sequence to its individual parts.
            if (table == null) {
                table = names(language);
                if (table == null) return new SpeechPrompt.Result(text, List.of());
            }
            int end = Math.min(text.length(), start + table.longest);
            String name = null;
            while (end >= next) {
                name = table.values.get(text.substring(start, end));
                if (name != null) break;
                end--;
            }
            if (name == null || (end < text.length() && text.charAt(end) == '\ufe0e')) {
                start = next;
                continue;
            }
            if (output == null) output = new StringBuilder(text.length());
            output.append(text, copied, start);
            int outputStart = output.length();
            if (outputStart > 0 && !Character.isWhitespace(output.charAt(outputStart - 1))) output.append(' ');
            output.append(name);
            if (end < text.length() && !Character.isWhitespace(text.charAt(end))) output.append(' ');
            if (trackOffsets) edits.add(new SpeechPrompt.Edit(outputStart, end - start, output.length() - outputStart));
            copied = start = end;
        }
        return output == null ? new SpeechPrompt.Result(text, List.of())
                : new SpeechPrompt.Result(output.append(text, copied, text.length()).toString(), edits);
    }

    private KoreanEmoji() {}
}
