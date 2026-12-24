package me.onj.phonon.android;

/** Request-local PCM headroom; never delay a stream waiting for a timer. */
final class SpeechLead {
    interface Sink { boolean send(byte[] pcm, int length); }
    // 24 kHz, mono, 16-bit. Android normally waits for about 170 ms itself.
    private static final int BYTES_PER_MS = 48;
    private static final int CHECKPOINT = 100 * BYTES_PER_MS;
    private static final int LIMIT = 320 * BYTES_PER_MS;
    private final Sink sink;
    private byte[] pending = new byte[LIMIT];
    private int used;
    private int firstLength;
    private long start;
    private boolean waiting = true;
    private boolean failed;

    SpeechLead(Sink sink) { this.sink = sink; }

    boolean push(byte[] pcm, int length, long nowMs) {
        if (failed || length == 0) return !failed;
        if (pending != null) {
            if (used == 0) {
                start = nowMs;
                firstLength = length;
            }
            if (length > LIMIT - used) return finish() && send(pcm, length);
            System.arraycopy(pcm, 0, pending, used, length);
            used += length;
            if (waiting && used >= CHECKPOINT) {
                waiting = false;
                // Fast starts can stream normally. A slow start needs a reserve.
                if (used == firstLength || (nowMs - start) * BYTES_PER_MS * 4 < (used - firstLength) * 3) {
                    return finish();
                }
            }
            return used < LIMIT || finish();
        }
        return send(pcm, length);
    }

    boolean finish() {
        byte[] first = pending;
        pending = null;
        return !failed && (first == null || used == 0 || send(first, used));
    }

    private boolean send(byte[] pcm, int length) {
        failed = !sink.send(pcm, length);
        return !failed;
    }
}
