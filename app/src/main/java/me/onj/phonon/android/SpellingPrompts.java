package me.onj.phonon.android;

import java.text.Normalizer;
import java.util.Locale;

final class SpellingPrompts {
    private static final int MAX_CHARACTER_UTF16_LENGTH = 3;

    private static final String[] ARABIC_MARKS = {
        "تَنْوِين الفَتْح", "تَنْوِين الضَّمّ", "تَنْوِين الكَسْر", "فَتْحَة",
        "ضَمَّة", "كَسْرَة", "شَدَّة", "سُكُون"
    };

    private static String arabic(String text) {
        if (text.isEmpty() || text.length() > 4) return null;
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFC);
        int first = 0;
        var words = new java.util.StringJoiner(" ");
        char initial = normalized.charAt(0);
        if (initial < '\u064b' || initial > '\u0652') {
            if (initial < '\u0600' || initial > '\u06ff') return null;
            if (initial == 'ر') words.add("رَاء");
            else if (initial == 'ب') words.add("بَاء");
            else {
                String name = SpellingData.lookup("ar", initial);
                if (name == null) return null;
                words.add(name.substring(0, name.length() - 1));
            }
            first = 1;
        }
        if (normalized.indexOf('\u0651') >= 0) words.add("شَدَّة");
        for (int i = first; i < normalized.length(); i++) {
            char mark = normalized.charAt(i);
            if (mark < '\u064b' || mark > '\u0652') return null;
            if (mark != '\u0651') words.add(ARABIC_MARKS[mark - '\u064b']);
        }
        return words + "!";
    }

    static String name(String text, Locale locale) {
        if ("ar".equals(locale.getLanguage()) && (text.equals("ر") || text.length() > 1
                || (!text.isEmpty() && text.charAt(0) >= '\u064b' && text.charAt(0) <= '\u0652'))) {
            return arabic(text);
        }
        // TalkBack can send a bare character with no spelling hint. Do not rewrite sentences,
        // abbreviations, or numbers with more than one digit.
        if (text.isEmpty() || text.length() > MAX_CHARACTER_UTF16_LENGTH) return null;
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFC);
        int point = normalized.codePointAt(0);
        if (normalized.length() != Character.charCount(point)) return null;

        String language = locale.getLanguage();
        if (language.equals("nb")) language = "no";
        if (Character.isDigit(point)) {
            return SpellingData.lookup(language, (char) ('0' + Character.digit(point, 10)));
        }
        if (!Character.isLetter(point)) return null;
        String key = Normalizer.normalize(normalized, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        if (key.length() != 1) return null;
        char letter = key.charAt(0);
        if (letter == 'z' && language.equals("en") && locale.getCountry().equals("US")) return "zee!";
        return SpellingData.lookup(language, letter);
    }

    private SpellingPrompts() {}
}
