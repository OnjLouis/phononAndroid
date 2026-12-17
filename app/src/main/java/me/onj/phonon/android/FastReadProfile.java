package me.onj.phonon.android;

final class FastReadProfile {
    private static final int MIN_PASSAGE_LENGTH = 300;
    static final float MAX_ANDROID_RATE = 3f;
    static final float MODEL_DELTA = -.3f;
    static final float FREYA_SONIC_RATE = 2.4669f;

    private FastReadProfile() {}

    static boolean applies(float rate, VoiceCatalog.Entry voice, int textLength) {
        return rate == MAX_ANDROID_RATE && textLength >= MIN_PASSAGE_LENGTH
                && voice.importFile() == null && voice.language().equals("en")
                && voice.name().equals("Freya");
    }
}
