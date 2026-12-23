// SPDX-License-Identifier: MIT
// Shared Phonon spelling prompts. Some names are adapted from Gradium xn-ptts 0.8.5 (MIT or Apache-2.0).
// The Polish prompts incorporate Hubert Meyer's tests in OnjLouis/phononNVDA#10.
package me.onj.phonon.android;

import java.util.HashMap;
import java.util.Map;

final class SpellingData {
    private static final Map<String, Map<Character, String>> TABLES = new HashMap<>();

    static {
        TABLES.put("ar", table(
            "0", "\u0635\u0641\u0631!", "1", "\u0648\u0627\u062d\u062f!", "2", "\u0627\u062b\u0646\u0627\u0646!",
            "3", "\u062b\u0644\u0627\u062b\u0629!", "4", "\u0623\u0631\u0628\u0639\u0629!", "5", "\u062e\u0645\u0633\u0629!",
            "6", "\u0633\u062a\u0629!", "7", "\u0633\u0628\u0639\u0629!", "8", "\u062b\u0645\u0627\u0646\u064a\u0629!",
            "9", "\u062a\u0633\u0639\u0629!", "a", "\u0625\u064a\u0647!", "b", "\u0628\u064a!",
            "c", "\u0633\u064a!", "d", "\u062f\u064a!", "e", "\u0625\u064a!",
            "f", "\u0625\u0641!", "g", "\u062c\u064a!", "h", "\u0625\u062a\u0634!",
            "i", "\u0622\u064a!", "j", "\u062c\u064a\u0647!", "k", "\u0643\u064a\u0647!",
            "l", "\u0625\u0644!", "m", "\u0625\u0645!", "n", "\u0625\u0646!",
            "o", "\u0623\u0648!", "p", "\u0628\u064a!", "q", "\u0643\u064a\u0648!",
            "r", "\u0622\u0631!", "s", "\u0625\u0633!", "t", "\u062a\u064a!",
            "u", "\u064a\u0648!", "v", "\u0641\u064a!", "w", "\u062f\u0628\u0644\u064a\u0648!",
            "x", "\u0625\u0643\u0633!", "y", "\u0648\u0627\u064a!", "z", "\u0632\u062f!",
            "\u0623", "\u0647\u064e\u0645\u0652\u0632\u064e\u0629 \u0641\u064e\u0648\u0652\u0642\u064e \u0627\u0644\u0623\u064e\u0644\u0650\u0641!", "\u0627", "\u0623\u0644\u0641!", "\u0628", "\u0628\u0627\u0621!",
            "\u0621", "\u0647\u064e\u0645\u0652\u0632\u064e\u0629 \u0639\u064e\u0644\u064e\u0649 \u0627\u0644\u0633\u0651\u064e\u0637\u0652\u0631!",
            "\u0629", "\u062a\u064e\u0627\u0621\u0652 \u0645\u064e\u0631\u0652\u0628\u064f\u0648\u0637\u064e\u0629!",
            "\u062a", "\u062a\u0627\u0621!", "\u062b", "\u062b\u0627\u0621!", "\u062c", "\u062c\u064a\u0645!",
            "\u062d", "\u062d\u0627\u0621!", "\u062e", "\u062e\u0627\u0621!", "\u062f", "\u062f\u064e\u0627\u0644\u0652!",
            "\u0630", "\u0630\u0627\u0644!", "\u0631", "\u0631\u0627\u0621!", "\u0632", "\u0632\u0627\u064a!",
            "\u0633", "\u0633\u064a\u0646!", "\u0634", "\u0634\u064a\u0646!", "\u0635", "\u0635\u0627\u062f!",
            "\u0636", "\u0636\u0627\u062f!", "\u0637", "\u0637\u0627\u0621!", "\u0638", "\u0638\u0627\u0621!",
            "\u0639", "\u0639\u064a\u0646!", "\u063a", "\u063a\u064a\u0646!", "\u0641", "\u0641\u0627\u0621!",
            "\u0642", "\u0642\u0627\u0641!", "\u0643", "\u0643\u0627\u0641!", "\u0644", "\u0644\u0627\u0645!",
            "\u0645", "\u0645\u0650\u064a\u0645\u0652!", "\u0646", "\u0646\u0648\u0646!", "\u0647", "\u0647\u0627\u0621!",
            "\u0648", "\u0648\u0627\u0648!",
            "\u0649", "\u0623\u064e\u0644\u0650\u0641\u0652 \u0645\u064e\u0642\u0652\u0635\u064f\u0648\u0631\u064e\u0629!",
            "\u064a", "\u064a\u0627\u0621!"));
        TABLES.put("de", table(
            "0", "null!", "1", "eins!", "2", "zwei!",
            "3", "drei!", "4", "vier!", "5", "f\u00fcnf!",
            "6", "sechs!", "7", "sieben!", "8", "acht!",
            "9", "neun!", "a", "ah!", "b", "beh!",
            "c", "zeh!", "d", "deh!", "e", "eh!",
            "f", "eff!", "g", "geh!", "h", "hah!",
            "i", "ih!", "j", "jott!", "k", "kah!",
            "l", "ell!", "m", "emm!", "n", "enn!",
            "o", "oh!", "p", "peh!", "q", "kuh!",
            "r", "err!", "s", "ess!", "t", "tee!",
            "u", "u!", "v", "fau!", "w", "weh!",
            "x", "iks!", "y", "ypsilon!", "z", "zett!",
            "\u00df", "Eszett!", "\u00e4", "a Umlaut!", "\u00f6", "o Umlaut!",
            "\u00fc", "u Umlaut!"));
        TABLES.put("en", table(
            "0", "zero!", "1", "one!", "2", "two!",
            "3", "three!", "4", "four!", "5", "five!",
            "6", "six!", "7", "seven!", "8", "eight!",
            "9", "nine!", "a", "A!", "b", "bee!",
            "c", "see!", "d", "dee!", "e", "ee!",
            "f", "eff!", "g", "jee!", "h", "aitch!",
            "i", "eye!", "j", "jay!", "k", "kay!",
            "l", "ell!", "m", "em!", "n", "en!",
            "o", "oh!", "p", "pee!", "q", "cue!",
            "r", "ar!", "s", "ess!", "t", "tee!",
            "u", "you!", "v", "vee!", "w", "double you!",
            "x", "ex!", "y", "why!", "z", "zed!"));
        TABLES.put("es", table(
            "0", "cero!", "1", "uno!", "2", "dos!",
            "3", "tres!", "4", "cuatro!", "5", "cinco!",
            "6", "seis!", "7", "siete!", "8", "ocho!",
            "9", "nueve!", "a", "a!", "b", "be!",
            "c", "ce!", "d", "de!", "e", "e!",
            "f", "efe!", "g", "ge!", "h", "hache!",
            "i", "i!", "j", "jota!", "k", "ka!",
            "l", "ele!", "m", "eme!", "n", "ene!",
            "o", "o!", "p", "pe!", "q", "cu!",
            "r", "erre!", "s", "ese!", "t", "te!",
            "u", "u!", "v", "uve!", "w", "uve doble!",
            "x", "equis!", "y", "ye!", "z", "zeta!",
            "\u00f1", "e\u00f1e!"));
        TABLES.put("fi", table(
            "0", "nolla!", "1", "yksi!", "2", "kaksi!",
            "3", "kolme!", "4", "nelj\u00e4!", "5", "viisi!",
            "6", "kuusi!", "7", "seitsem\u00e4n!", "8", "kahdeksan!",
            "9", "yhdeks\u00e4n!", "a", "aa!", "b", "be!",
            "c", "see!", "d", "dee!", "e", "e-kirjain!",
            "f", "\u00e4ff\u00e4!", "g", "gee?", "h", "hoo!",
            "i", "i-kirjain!", "j", "ji!", "k", "koo!",
            "l", "\u00e4l!", "m", "\u00e4m!", "n", "\u00e4n!",
            "o", "o-kirjain!", "p", "pee!", "q", "kuu!",
            "r", "\u00e4r!", "s", "\u00e4s!", "t", "tee!",
            "u", "u-kirjain!", "v", "vee!", "w", "kaksoisvee!",
            "x", "\u00e4ks!", "y", "y-kirjain!", "z", "tset!",
            "\u00e4", "\u00e4\u00e4!", "\u00e5", "ruotsalainen oo!", "\u00f6", "\u00f6\u00f6!"));
        TABLES.put("fr", table(
            "0", "z\u00e9ro!", "1", "un!", "2", "deux!",
            "3", "trois!", "4", "quatre!", "5", "cinq!",
            "6", "six!", "7", "sept!", "8", "huit!",
            "9", "neuf!", "a", "a!", "b", "b\u00e9!",
            "c", "c\u00e9!", "d", "d\u00e9!", "e", "euh!",
            "f", "effe!", "g", "g\u00e9!", "h", "ache!",
            "i", "i!", "j", "ji!", "k", "ka!",
            "l", "elle!", "m", "emme!", "n", "enne!",
            "o", "o!", "p", "p\u00e9!", "q", "ku!",
            "r", "erre!", "s", "esse!", "t", "t\u00e9!",
            "u", "u!", "v", "v\u00e9!", "w", "double v\u00e9!",
            "x", "iks!", "y", "i grec!", "z", "z\u00e8de!",
            "\u00e7", "c c\u00e9dille!", "\u00e8", "e accent grave!", "\u00e9", "e accent aigu!",
            "\u00ea", "e accent circonflexe!"));
        TABLES.put("hi", table(
            "0", "\u0936\u0942\u0928\u094d\u092f!", "1", "\u090f\u0915!", "2", "\u0926\u094b!",
            "3", "\u0924\u0940\u0928!", "4", "\u091a\u093e\u0930!", "5", "\u092a\u093e\u0901\u091a!",
            "6", "\u091b\u0939!", "7", "\u0938\u093e\u0924!", "8", "\u0906\u0920!",
            "9", "\u0928\u094c!", "a", "\u090f!", "b", "\u092c\u0940!",
            "c", "\u0938\u0940!", "d", "\u0921\u0940!", "e", "\u0908!",
            "f", "\u090f\u092b\u093c!", "g", "\u091c\u0940!", "h", "\u090f\u091a!",
            "i", "\u0906\u0908!", "j", "\u091c\u0947!", "k", "\u0915\u0947!",
            "l", "\u090f\u0932!", "m", "\u090f\u092e!", "n", "\u090f\u0928!",
            "o", "\u0913!", "p", "\u092a\u0940!", "q", "\u0915\u094d\u092f\u0942!",
            "r", "\u0906\u0930!", "s", "\u090f\u0938!", "t", "\u091f\u0940!",
            "u", "\u092f\u0942!", "v", "\u0935\u0940!", "w", "\u0921\u092c\u094d\u0932\u094d\u092f\u0942!",
            "x", "\u090f\u0915\u094d\u0938!", "y", "\u0935\u093e\u0908!", "z", "\u091c\u093c\u0947\u0921!",
            "\u0905", "\u0905!", "\u0906", "\u0906!", "\u0907", "\u0907!",
            "\u0908", "\u0908!", "\u0909", "\u0909!", "\u090a", "\u090a!",
            "\u090b", "\u090b!", "\u090f", "\u090f!", "\u0910", "\u0910!",
            "\u0913", "\u0913!", "\u0914", "\u0914!"));
        TABLES.put("it", table(
            "0", "zero!", "1", "uno!", "2", "due!",
            "3", "tre!", "4", "quattro!", "5", "cinque!",
            "6", "sei!", "7", "sette!", "8", "otto!",
            "9", "nove!", "a", "a!", "b", "bi!",
            "c", "ci!", "d", "di!", "e", "e!",
            "f", "effe!", "g", "gi!", "h", "acca!",
            "i", "i!", "j", "i lunga!", "k", "cappa!",
            "l", "elle!", "m", "emme!", "n", "enne!",
            "o", "o!", "p", "pi!", "q", "cu!",
            "r", "erre!", "s", "esse!", "t", "ti!",
            "u", "u!", "v", "vu!", "w", "doppia vu!",
            "x", "ics!", "y", "ipsilon!", "z", "zeta!"));
        TABLES.put("ja", table(
            "0", "\u30bc\u30ed!", "1", "\u3044\u3061!", "2", "\u306b!",
            "3", "\u3055\u3093!", "4", "\u3088\u3093!", "5", "\u3054!",
            "6", "\u308d\u304f!", "7", "\u306a\u306a!", "8", "\u306f\u3061!",
            "9", "\u304d\u3085\u3046!", "a", "\u30a8\u30fc!", "b", "\u30d3\u30fc!",
            "c", "\u30b7\u30fc!", "d", "\u30c7\u30a3\u30fc!", "e", "\u30a4\u30fc!",
            "f", "\u30a8\u30d5!", "g", "\u30b8\u30fc!", "h", "\u30a8\u30a4\u30c1!",
            "i", "\u30a2\u30a4!", "j", "\u30b8\u30a7\u30fc!", "k", "\u30b1\u30fc!",
            "l", "\u30a8\u30eb!", "m", "\u30a8\u30e0!", "n", "\u30a8\u30cc!",
            "o", "\u30aa\u30fc!", "p", "\u30d4\u30fc!", "q", "\u30ad\u30e5\u30fc!",
            "r", "\u30a2\u30fc\u30eb\u3002", "s", "\u30a8\u30b9!", "t", "\u30c6\u30a3\u30fc!",
            "u", "\u30e6\u30fc!", "v", "\u30d6\u30a4!", "w", "\u30c0\u30d6\u30ea\u30e5\u30fc!",
            "x", "\u30a8\u30c3\u30af\u30b9!", "y", "\u30ef\u30a4!", "z", "\u30bc\u30c3\u30c8!"));
        TABLES.put("ko", table(
            "0", "\uacf5!", "1", "\uc77c!", "2", "\uc774!",
            "3", "\uc0bc!", "4", "\uc0ac!", "5", "\uc624!",
            "6", "\uc721!", "7", "\uce60!", "8", "\ud314!",
            "9", "\uad6c!", "a", "\uc5d0\uc774!", "b", "\ube44!",
            "c", "\uc528!", "d", "\ub514!", "e", "\uc774!",
            "f", "\uc5d0\ud504!", "g", "\uc9c0!", "h", "\uc5d0\uc774\uce58!",
            "i", "\uc544\uc774!", "j", "\uc81c\uc774!", "k", "\ucf00\uc774!",
            "l", "\uc5d8!", "m", "\uc5e0!", "n", "\uc5d4!",
            "o", "\uc624!", "p", "\ud53c!", "q", "\ud050!",
            "r", "\uc54c!", "s", "\uc5d0\uc2a4!", "t", "\ud2f0!",
            "u", "\uc720!", "v", "\ube0c\uc774!", "w", "\ub354\ube14\uc720!",
            "x", "\uc5d1\uc2a4!", "y", "\uc640\uc774!", "z", "\uc81c\ud2b8!",
            "\u1100", "\uae30\uc5ed!", "\u1101", "\uc30d\uae30\uc5ed!", "\u1102", "\ub2c8\uc740!",
            "\u1103", "\ub514\uadff!", "\u1104", "\uc30d\ub514\uadff!", "\u1105", "\ub9ac\uc744!",
            "\u1106", "\ubbf8\uc74c!", "\u1107", "\ube44\uc74d!", "\u1108", "\uc30d\ube44\uc74d!",
            "\u1109", "\uc2dc\uc637!", "\u110a", "\uc30d\uc2dc\uc637!", "\u110b", "\uc774\uc751!",
            "\u110c", "\uc9c0\uc752!", "\u110d", "\uc30d\uc9c0\uc752!", "\u110e", "\uce58\uc753!",
            "\u110f", "\ud0a4\uc754!", "\u1110", "\ud2f0\uc755!", "\u1111", "\ud53c\uc756!",
            "\u1112", "\ud788\uc757!"));
        TABLES.put("nl", table(
            "0", "nul!", "1", "een!", "2", "twee!",
            "3", "drie!", "4", "vier!", "5", "vijf!",
            "6", "zes!", "7", "zeven!", "8", "acht!",
            "9", "negen!", "a", "aa!", "b", "bee!",
            "c", "cee!", "d", "dee!", "e", "ee!",
            "f", "ef!", "g", "gee!", "h", "haa!",
            "i", "ie!", "j", "jee!", "k", "kaa!",
            "l", "el!", "m", "em!", "n", "en!",
            "o", "oo!", "p", "pee!", "q", "kuu!",
            "r", "er!", "s", "es!", "t", "tee!",
            "u", "uu!", "v", "vee!", "w", "wee!",
            "x", "iks!", "y", "griekse ij!", "z", "zet!"));
        TABLES.put("no", table(
            "0", "null!", "1", "en!", "2", "to!",
            "3", "tre!", "4", "fire!", "5", "fem!",
            "6", "seks!!", "7", "sju!", "8", "\u00e5tte!",
            "9", "ni!", "a", "a!", "b", "be!",
            "c", "se!", "d", "de!", "e", "e!",
            "f", "eff!", "g", "ge!", "h", "h\u00e5!",
            "i", "i!!", "j", "j\u00e5dd!", "k", "k\u00e5!",
            "l", "ell!", "m", "emm!", "n", "enn!",
            "o", "o!", "p", "pe!", "q", "ku!",
            "r", "\u00e6rr!", "s", "ess!", "t", "te!",
            "u", "u!", "v", "ve!", "w", "dobbelt ve!",
            "x", "eks!", "y", "y!", "z", "sett!",
            "\u00e5", "\u00e5!", "\u00e6", "\u00e6!", "\u00f8", "\u00f8!"));
        TABLES.put("pl", table(
            "0", "zero!", "1", "jeden!", "2", "dwa!",
            "3", "trzy!", "4", "cztery!", "5", "pi\u0119\u0107!",
            "6", "sze\u015b\u0107!", "7", "siedem!", "8", "osiem!",
            "9", "dziewi\u0119\u0107!", "a", "a!!", "b", "be!",
            "c", "ce!", "d", "de!!", "e", "e!!",
            "f", "ef!", "g", "gie!", "h", "ha!",
            "i", "i!", "j", "jot!", "k", "ka!!",
            "l", "el!!", "m", "em!!", "n", "en!",
            "o", "o!!", "p", "pe!!", "q", "ku!",
            "r", "er!!", "s", "es!", "t", "te!!",
            "u", "u!!", "v", "fau!", "w", "wu!",
            "x", "iks!", "y", "igrek!", "z", "zet!",
            "\u00f3", "'\u00f3!", "\u0105", "'\u0105?", "\u0107", "cie!",
            "\u0119", "e z ogonkiem!", "\u0142", "e\u0142!!", "\u0144", "e\u0144!!",
            "\u015b", "e\u015b!!", "\u017a", "ziet!", "\u017c", "\u017cet!"));
        TABLES.put("pt", table(
            "0", "zero!", "1", "um!", "2", "dois!",
            "3", "tr\u00eas!", "4", "quatro!", "5", "cinco!",
            "6", "seis!", "7", "sete!", "8", "oito!",
            "9", "nove!", "a", "\u00e1!", "b", "b\u00ea!",
            "c", "c\u00ea!", "d", "d\u00ea!", "e", "\u00e9!",
            "f", "efe!", "g", "g\u00ea!", "h", "ag\u00e1!",
            "i", "i!", "j", "jota!", "k", "c\u00e1!",
            "l", "ele!", "m", "eme!", "n", "ene!",
            "o", "\u00f3!", "p", "p\u00ea!", "q", "qu\u00ea!",
            "r", "erre!", "s", "esse!", "t", "t\u00ea!",
            "u", "u!", "v", "v\u00ea!", "w", "d\u00e1blio!",
            "x", "xis!", "y", "\u00edpsilon!", "z", "z\u00ea!",
            "\u00e3", "a til!", "\u00e7", "c\u00ea cedilha!", "\u00f5", "o til!"));
        TABLES.put("sv", table(
            "0", "noll!", "1", "ett!", "2", "tv\u00e5!",
            "3", "tre!", "4", "fyra!", "5", "fem!",
            "6", "sex!", "7", "sju?", "8", "\u00e5tta!",
            "9", "nio!", "a", "a!", "b", "be!",
            "c", "se!", "d", "de!", "e", "e!",
            "f", "eff!", "g", "ge!", "h", "h\u00e5!",
            "i", "bokstaven i!", "j", "ji!", "k", "k\u00e5!",
            "l", "ell?", "m", "emm!", "n", "enn!",
            "o", "o!", "p", "pe!", "q", "ku!",
            "r", "\u00e4rr!", "s", "ess!", "t", "te!",
            "u", "u?", "v", "ve!", "w", "dubbel ve!",
            "x", "eks!", "y", "y!", "z", "s\u00e4ta!",
            "\u00e4", "\u00e4!", "\u00e5", "\u00e5!", "\u00f6", "\u00f6!"));
    }

    private static Map<Character, String> table(String... entries) {
        var result = new HashMap<Character, String>();
        for (int i = 0; i < entries.length; i += 2) result.put(entries[i].charAt(0), entries[i + 1]);
        return result;
    }

    static String lookup(String language, char glyph) {
        var table = TABLES.get(language);
        return table == null ? null : table.get(glyph);
    }

    private SpellingData() {}
}
