package me.onj.phonon.android;

final class WordHighlight {
    static final String KEY = "previewWordHighlight";
    static final int MAX_TEXT_LENGTH = 1024;
    private final String text;
    private int nextOffset;
    private int lastFrame = -1;

    WordHighlight(String text) { this.text = text; }

    static boolean compatible(int rate, int pitch, boolean defaultPause) {
        // This preview uses the unmodified model's sample clock.
        return rate == 100 && pitch == 100 && defaultPause;
    }

    boolean accept(int frame, int start, int end) {
        if (frame <= lastFrame || start < nextOffset || end <= start || end > text.length()
                || splitsSurrogate(start) || splitsSurrogate(end)) return false;
        lastFrame = frame;
        nextOffset = end;
        return true;
    }

    private boolean splitsSurrogate(int offset) {
        return offset > 0 && offset < text.length()
                && Character.isLowSurrogate(text.charAt(offset))
                && Character.isHighSurrogate(text.charAt(offset - 1));
    }
}
