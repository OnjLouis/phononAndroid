package me.onj.phonon.android;

import java.util.List;
import java.util.regex.Pattern;

final class FrenchPosition {
    private static final Pattern POSITION = Pattern.compile(
            "\\h*(0|[1-9][0-9]{0,5})\\h+sur\\h+([1-9][0-9]{0,5})(\\.?)\\h*",
            Pattern.CASE_INSENSITIVE);
    private static final String[] SMALL = {
            "zéro", "un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf",
            "dix", "onze", "douze", "treize", "quatorze", "quinze", "seize"
    };
    private static final String[] TENS = {"", "", "vingt", "trente", "quarante", "cinquante", "soixante"};

    private static String words(int n, boolean beforeMille) {
        if (n < SMALL.length) return SMALL[n];
        if (n < 20) return "dix-" + SMALL[n - 10];
        if (n < 80) {
            int tens = Math.min(6, n / 10);
            int rest = n - tens * 10;
            return TENS[tens] + (rest == 0 ? "" : (rest == 1 || rest == 11 ? " et " : "-") + words(rest, false));
        }
        if (n < 100) return "quatre-vingt" + (n == 80 ? (beforeMille ? "" : "s") : "-" + words(n - 80, false));
        if (n < 1000) {
            String head = (n < 200 ? "" : SMALL[n / 100] + " ") + "cent";
            return head + (n % 100 != 0 ? " " + words(n % 100, beforeMille) : n >= 200 && !beforeMille ? "s" : "");
        }
        return (n < 2000 ? "" : words(n / 1000, true) + " ") + "mille"
                + (n % 1000 == 0 ? "" : " " + words(n % 1000, false));
    }

    static SpeechPrompt.Result prepare(String text, boolean track) {
        if (text.length() > 96) return null;
        var digits = new StringBuilder();
        text.codePoints().forEach(c -> digits.appendCodePoint(Character.isDigit(c) ? '0' + Character.digit(c, 10) : c));
        var match = POSITION.matcher(digits);
        if (!match.matches()) return null;
        int index = Integer.parseInt(match.group(1)), total = Integer.parseInt(match.group(2));
        if (index > total) return null;
        String first = words(index, false), last = words(total, false);
        String join = index >= 100 ? ", sur " : " sur ";
        String output = first + join + last + match.group(3);
        if (!track) return new SpeechPrompt.Result(output, List.of());
        int left = text.offsetByCodePoints(0, match.end(1));
        int right = text.offsetByCodePoints(0, match.start(2));
        return new SpeechPrompt.Result(output, List.of(
                new SpeechPrompt.Edit(0, left, first.length()),
                new SpeechPrompt.Edit(first.length(), right - left, join.length()),
                new SpeechPrompt.Edit(first.length() + join.length(), text.length() - right, last.length() + match.group(3).length())));
    }

    private FrenchPosition() {}
}
