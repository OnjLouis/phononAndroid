package me.onj.phonon.android;

import java.util.Locale;

public final class SpeechPromptTests {
    public static void main(String[] args) {
        Locale arabic = Locale.forLanguageTag("ar-SA");
        String name = "\u0647\u064e\u0645\u0652\u0632\u064e\u0629 \u0641\u064e\u0648\u0652\u0642\u064e \u0627\u0644\u0623\u064e\u0644\u0650\u0641!";
        for (String input : new String[] {"\u0623", "\u0627\u0654"}) {
            var result = SpeechPrompt.prepare(input, arabic, true);
            check(result.text().equals(name), "Hamza name");
            check(result.sourceStart(0) == 0 && result.sourceEnd(name.length()) == input.length(), "Original range");
            check(SpeechPrompt.prepare(input, Locale.ENGLISH, true).text().equals(input), "Other locale");
        }
        String prose = "\u0623\u0633\u062a\u0627\u0630 \u0623";
        check(SpeechPrompt.prepare(prose, arabic, true).text().equals(prose), "Arabic prose");
        String[][] forms = {
                {"\u0629", "\u062a\u064e\u0627\u0621\u0652 \u0645\u064e\u0631\u0652\u0628\u064f\u0648\u0637\u064e\u0629!"},
                {"\u0649", "\u0623\u064e\u0644\u0650\u0641\u0652 \u0645\u064e\u0642\u0652\u0635\u064f\u0648\u0631\u064e\u0629!"},
                {"\u0621", "\u0647\u064e\u0645\u0652\u0632\u064e\u0629 \u0639\u064e\u0644\u064e\u0649 \u0627\u0644\u0633\u0651\u064e\u0637\u0652\u0631!"}
        };
        for (String[] form : forms) {
            expect(form[0], arabic, form[1]);
            expect(form[0], Locale.ENGLISH, form[0]);
            String word = "\u0645\u0639" + form[0];
            expect(word, arabic, word);
            var marker = SpeechPrompt.prepare(form[0], arabic, true);
            check(marker.sourceStart(0) == 0 && marker.sourceEnd(form[1].length()) == 1, "Original letter range");
        }
        var ctrl = SpeechPrompt.prepare("Press Ctrl now", Locale.ENGLISH, true);
        check(ctrl.text().equals("Press Control now") && ctrl.sourceEnd(13) == 10, "Existing Ctrl mapping");
        check(ctrl.sourceStart(14) == 11 && ctrl.sourceEnd(17) == 14, "Following word mapping");

        Locale polish = Locale.forLanguageTag("pl-PL");
        String[] digits = {"zero!", "jeden!", "dwa!", "trzy!", "cztery!", "pi\u0119\u0107!",
                "sze\u015b\u0107!", "siedem!", "osiem!", "dziewi\u0119\u0107!"};
        for (int i = 0; i < digits.length; i++) {
            expect(Integer.toString(i), polish, digits[i]);
        }
        expect("\u0104", polish, "'\u0105?");
        expect("a\u0328", polish, "'\u0105?");
        var accented = SpeechPrompt.prepare("e\u0328", polish, true);
        check(accented.sourceStart(2) == 0 && accented.sourceEnd(4) == 2, "Whole decomposed character");
        var range = new WordHighlight("e\u0328");
        check(range.accept(0, accented.sourceStart(0), accented.sourceEnd(1)), "First marker covers the whole character");
        check(!range.accept(1, accented.sourceStart(2), accented.sourceEnd(3)), "Duplicate expansion marker rejected");
        expect("\u0119", polish, "e z ogonkiem!");
        expect("\u0144", polish, "e\u0144!!");
        expect("I", polish, "i!");
        expect("\u017a", polish, "ziet!");
        expect("\u0667", polish, "siedem!");
        expect("\ud835\udfdf", polish, "siedem!");
        var wideDigit = SpeechPrompt.prepare("\ud835\udfdf", polish, true);
        check(wideDigit.sourceStart(0) == 0 && wideDigit.sourceEnd(6) == 2, "Whole supplementary digit");
        expect("G", Locale.US, "jee!");
        expect("u", Locale.UK, "you!");
        expect("Z", Locale.UK, "zed!");
        expect("z", Locale.US, "zee!");
        expect("6", Locale.forLanguageTag("nb-NO"), "seks!!");
        expect("\u062f", arabic, "\u062f\u064e\u0627\u0644\u0652!");
        for (String text : new String[] {"Ch-101", "12", "1.", "1,5", "Na ulicy numer 7.", "!", "\u00b2", " ", "\uD83C\uDFB5"}) {
            expect(text, polish, text);
        }
        expect("\u0105", Locale.US, "\u0105");
    }

    private static void check(boolean passed, String description) {
        if (!passed) throw new AssertionError(description);
    }

    private static void expect(String text, Locale language, String expected) {
        var untracked = SpeechPrompt.prepare(text, language, false);
        check(untracked.text().equals(expected) && untracked.edits().isEmpty(), "Spelling: " + language + " " + text);
        check(SpeechPrompt.prepare(text, language, true).text().equals(expected), "Spelling with markers: " + language + " " + text);
    }
}
