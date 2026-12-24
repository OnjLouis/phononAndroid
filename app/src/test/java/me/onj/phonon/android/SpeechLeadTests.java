package me.onj.phonon.android;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;

final class SpeechLeadTests {
    public static void main(String[] args) {
        byte[] input = new byte[19200];
        for (int i = 0; i < input.length; i++) input[i] = (byte) i;
        var sink = new ByteArrayOutputStream();
        var lead = new SpeechLead((pcm, length) -> { sink.write(pcm, 0, length); return true; });
        for (int i = 0; i < input.length; i += 1920) {
            check(lead.push(Arrays.copyOfRange(input, i, i + 1920), 1920, i / 48));
            if (i < 13440) check(sink.size() == 0);
        }
        check(lead.finish() && Arrays.equals(input, sink.toByteArray()));
        sink.reset();
        var fast = new SpeechLead((pcm, length) -> { sink.write(pcm, 0, length); return true; });
        check(fast.push(input, 5760, 10) && sink.size() == 5760);
        sink.reset();
        var shortTail = new SpeechLead((pcm, length) -> { sink.write(pcm, 0, length); return true; });
        check(shortTail.push(input, 190, 0) && shortTail.finish() && sink.size() == 190);
        check(shortTail.finish() && sink.size() == 190);
        var cancelled = new SpeechLead((pcm, length) -> false);
        check(cancelled.push(input, 1920, 0) && !cancelled.finish());
        check(!cancelled.push(input, 1920, 100) && !cancelled.finish());
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
}
