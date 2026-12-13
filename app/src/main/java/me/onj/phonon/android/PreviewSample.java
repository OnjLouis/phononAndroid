package me.onj.phonon.android;

import java.util.Locale;

final class PreviewSample {
    private String language;
    private boolean edited;

    PreviewSample(String language) {
        this.language = language;
    }

    void edit() {
        edited = true;
    }

    String follow(String nextLanguage) {
        language = nextLanguage;
        return edited ? null : forLanguage(language);
    }

    String reset() {
        edited = false;
        return forLanguage(language);
    }

    static String forLanguage(String language) {
        String code = language == null ? "" : Locale.forLanguageTag(language.replace('_', '-')).getLanguage();
        return switch (code) {
            case "de", "deu", "ger" -> "Guten Tag! So klingt Phonon auf Deutsch.";
            case "fr", "fra", "fre" -> "Bonjour ! Voici un aper\u00e7u de Phonon en fran\u00e7ais.";
            case "es", "spa" -> "\u00a1Hola! As\u00ed suena Phonon en espa\u00f1ol.";
            case "pt", "por" -> "Ol\u00e1! Este \u00e9 um exemplo da voz do Phonon em portugu\u00eas.";
            case "ar", "ara" -> "\u0645\u0631\u062d\u0628\u064b\u0627! \u0647\u0630\u0627 \u0645\u062b\u0627\u0644 \u0639\u0644\u0649 \u0635\u0648\u062a \u0641\u0648\u0646\u0648\u0646 \u0628\u0627\u0644\u0639\u0631\u0628\u064a\u0629.";
            case "fi", "fin" -> "Hei! T\u00e4lt\u00e4 Phonon kuulostaa suomeksi.";
            case "hi", "hin" -> "\u0928\u092e\u0938\u094d\u0924\u0947! \u092f\u0939 \u0939\u093f\u0902\u0926\u0940 \u092e\u0947\u0902 \u092b\u094b\u0928\u0949\u0928 \u0915\u0940 \u0906\u0935\u093e\u091c\u093c \u0939\u0948\u0964";
            case "it", "ita" -> "Ciao! Ecco come suona Phonon in italiano.";
            case "ja", "jpn" -> "\u3053\u3093\u306b\u3061\u306f\u3002\u3053\u308c\u306f\u65e5\u672c\u8a9e\u306e\u97f3\u58f0\u30b5\u30f3\u30d7\u30eb\u3067\u3059\u3002";
            case "ko", "kor" -> "\uc548\ub155\ud558\uc138\uc694. \ud55c\uad6d\uc5b4 \uc74c\uc131 \uc608\uc81c\uc785\ub2c8\ub2e4.";
            case "nb", "no", "nob", "nor" -> "Hei! Slik h\u00f8res Phonon ut p\u00e5 norsk bokm\u00e5l.";
            case "nl", "nld", "dut" -> "Hallo! Zo klinkt Phonon in het Nederlands.";
            case "pl", "pol" -> "Dzie\u0144 dobry! Tak brzmi Phonon po polsku.";
            case "sv", "swe" -> "Hej! S\u00e5 h\u00e4r l\u00e5ter Phonon p\u00e5 svenska.";
            default -> "Hello. This is Phonon speaking on Android.";
        };
    }
}
