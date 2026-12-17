package me.onj.phonon.android;

import java.util.Locale;

public final class ControlPromptTests {
    public static void main(String[] args) {
        Locale arabic = Locale.forLanguageTag("ar-SA");
        String name = "\u0647\u064e\u0645\u0652\u0632\u064e\u0629 \u0641\u064e\u0648\u0652\u0642\u064e \u0627\u0644\u0623\u064e\u0644\u0650\u0641!";
        for (String input : new String[] {"\u0623", "\u0627\u0654"}) {
            var result = ControlPrompt.prepare(input, arabic, true);
            check(result.text().equals(name), "Hamza name");
            check(result.sourceOffset(0) == 0 && result.sourceOffset(name.length()) == input.length(), "Original range");
            check(ControlPrompt.prepare(input, Locale.ENGLISH, true).text().equals(input), "Other locale");
        }
        String prose = "\u0623\u0633\u062a\u0627\u0630 \u0623";
        check(ControlPrompt.prepare(prose, arabic, true).text().equals(prose), "Arabic prose");
        var ctrl = ControlPrompt.prepare("Press Ctrl now", Locale.ENGLISH, true);
        check(ctrl.text().equals("Press Control now") && ctrl.sourceOffset(13) == 10, "Existing Ctrl mapping");
    }

    private static void check(boolean passed, String description) {
        if (!passed) throw new AssertionError(description);
    }
}
