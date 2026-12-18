package me.onj.phonon.android;

import java.text.Normalizer;
import java.util.Locale;

final class SpellingPrompts {
    private static final int MAX_CHARACTER_UTF16_LENGTH = 3;

    static String name(String text, Locale locale) {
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
