package me.onj.phonon.android;

import java.io.ByteArrayOutputStream;
import java.util.LinkedHashMap;

// Accessed under the synthesis lock. Never retain arbitrary requests or write audio to disk.
final class CueCache {
    private static final int MAX_ENTRIES = 48;
    private static final int MAX_CUE_BYTES = 2 * 24000 * 2; // Two seconds at 24 kHz, 16-bit mono.
    private static final int MAX_TOTAL_BYTES = 2 * 1024 * 1024;

    record Key(String voice, String cue, int rate, int pitch, int pause) {}

    static boolean allowed(String text) {
        if (text.length() == 1 && Character.isLetter(text.charAt(0))) return true;
        return switch (text) {
            case "Space", "space", "Blank", "blank", "Button", "button", "Back", "Next",
                    "Previous", "Next item.", "Selected", "Not selected", "Checked", "Not checked",
                    "مسافة", "زر", "رجوع", "التالي", "السابق", "스페이스", "공백", "버튼", "뒤로",
                    "다음", "이전", "Espace", "espace", "Bouton", "bouton", "Leerzeichen", "Taste",
                    "Espacio", "Botón", "Espaço", "Botão", "Välilyönti", "Spazio", "スペース",
                    "ボタン", "Spatie", "Mellomrom", "Spacja", "Mellanslag", "स्पेस" -> true;
            default -> false;
        };
    }

    static final class Capture {
        private ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        void append(byte[] pcm, int length) {
            if (bytes == null) return;
            if (length > MAX_CUE_BYTES - bytes.size()) bytes = null;
            else bytes.write(pcm, 0, length);
        }
    }

    private final LinkedHashMap<Key, byte[]> entries = new LinkedHashMap<>(MAX_ENTRIES, .75f, true);
    private int used;

    byte[] get(Key key) {
        byte[] pcm = entries.get(key);
        // Volume boost modifies its input, so playback must own its buffer.
        return pcm == null ? null : pcm.clone();
    }

    void put(Key key, Capture capture) {
        if (capture.bytes == null || capture.bytes.size() == 0) return;
        byte[] pcm = capture.bytes.toByteArray();
        byte[] old = entries.put(key, pcm);
        used += pcm.length - (old == null ? 0 : old.length);
        while (used > MAX_TOTAL_BYTES || entries.size() > MAX_ENTRIES) {
            var oldest = entries.entrySet().iterator();
            used -= oldest.next().getValue().length;
            oldest.remove();
        }
    }

    void clear() {
        entries.clear();
        used = 0;
    }
}
