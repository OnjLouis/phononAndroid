package me.onj.phonon.android;

final class VolumeBoost {
    static final String KEY = "volumeBoost";
    private static final int KNEE = 19660;
    private static final int CEILING = 29204;
    private static final int SPAN = CEILING - KNEE;

    private VolumeBoost() {}

    static short sample(short input) {
        int magnitude = Math.abs((int) input) * 3 / 2;
        if (magnitude > KNEE) {
            int extra = magnitude - KNEE;
            magnitude = KNEE + extra * SPAN / (extra + SPAN);
        }
        return (short) (input < 0 ? -magnitude : magnitude);
    }

    static void apply(byte[] pcm, int length) {
        for (int i = 0; i + 1 < length; i += 2) {
            short output = sample((short) ((pcm[i] & 0xFF) | (pcm[i + 1] << 8)));
            pcm[i] = (byte) output;
            pcm[i + 1] = (byte) (output >> 8);
        }
    }
}
