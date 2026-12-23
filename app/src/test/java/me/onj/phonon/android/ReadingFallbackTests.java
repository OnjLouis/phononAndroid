package me.onj.phonon.android;

import java.util.List;

final class ReadingFallbackTests {
    private static void installedLanguagesCanRouteDifferentScriptsWithoutGuessingLatin() {
        for (String[] test : new String[][] {
                {"\u3053\u3093\u306B\u3061\u306F", "sv", "ja"},
                {"\u0928\u092E\u0938\u094D\u0924\u0947", "fr", "hi"},
                {"\uC548\uB155\uD558\uC138\uC694", "pl", "ko"}}) {
            expect(test[0], test[1], test[2], List.of(new ReadingFallback.Run(test[0], 0, true)));
        }
        expect("Guten Morgen", "en", "de", List.of(new ReadingFallback.Run("Guten Morgen", 0, false)));
        String prefix = "\uD83D\uDCD6 Hello, ";
        String german = "Guten Morgen";
        var tagged = ReadingFallback.runs(prefix + german + " again.", "en", "de",
                List.of(new ReadingFallback.LanguageSpan(prefix.length(), prefix.length() + german.length(), "de-DE")));
        if (!tagged.get(1).usesFallback() || tagged.get(1).offset() != prefix.length()) {
            throw new AssertionError("Same-script tag or UTF-16 offset was lost: " + tagged);
        }
        if (ReadingFallback.supports("nb-NO", "no")) throw new AssertionError("Norwegian aliases split themselves");
    }
    public static void main(String[] args) {
        String prefix = "\uD83D\uDCD6 Hello, ";
        String arabic = "\u0633\u064E\u0644\u064E\u0627\u0645\u060C ";
        expect(prefix + arabic + "Windows.", "en", "ar", List.of(
                new ReadingFallback.Run(prefix, 0, false),
                new ReadingFallback.Run(arabic, prefix.length(), true),
                new ReadingFallback.Run("Windows.", prefix.length() + arabic.length(), false)));
        expect("\u0623", "en", "ar", List.of(new ReadingFallback.Run("\u0623", 0, true)));
        expect("A", "ar", "en", List.of(new ReadingFallback.Run("A", 0, true)));
        for (String neutral : List.of("42!", "", "\u05E9\u05DC\u05D5\u05DD")) {
            expect(neutral, "en", "ar", List.of(new ReadingFallback.Run(neutral, 0, false)));
        }
        expect(arabic, "en", "nl", List.of(new ReadingFallback.Run(arabic, 0, false)));
        String alternating = ("x \u0623 ").repeat(40);
        expect(alternating, "en", "ar", List.of(new ReadingFallback.Run(alternating, 0, false)));
        installedLanguagesCanRouteDifferentScriptsWithoutGuessingLatin();
        System.out.println("Reading fallback cases passed");
    }

    private static void expect(String text, String primary, String fallback, List<ReadingFallback.Run> expected) {
        var actual = ReadingFallback.runs(text, primary, fallback);
        if (!actual.equals(expected)) throw new AssertionError(actual + " != " + expected);
    }
}
