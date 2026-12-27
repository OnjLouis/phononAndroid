package me.onj.phonon.android;

public final class CueCacheTests {
    private static void check(boolean result) {
        if (!result) throw new AssertionError();
    }

    public static void main(String[] args) {
        for (String cue : new String[]{"a", "Space", "Button", "مسافة", "스페이스", "ر", "é"}) {
            check(CueCache.allowed(cue));
        }
        for (String text : new String[]{"", "3", "123456", "Sue", "a b", "Home address", "Next item. ", "按钮 1"}) {
            check(!CueCache.allowed(text));
        }

        var cache = new CueCache();
        var key = new CueCache.Key("one", "a", 200, 100, 0);
        byte[] pcm = {1, 2};
        var pending = new CueCache.Capture();
        pending.append(pcm, 2);
        pcm[0] = 5;
        pending.append(pcm, 2);
        check(cache.get(key) == null);
        cache.put(key, pending);
        byte[] first = cache.get(key);
        check(first.length == 4 && first[0] == 1 && first[2] == 5);
        first[0] = 99;
        check(cache.get(key)[0] == 1);
        check(cache.get(new CueCache.Key("two", "a", 200, 100, 0)) == null);
        check(cache.get(new CueCache.Key("one", "a", 200, 110, 0)) == null);
        check(cache.get(new CueCache.Key("one", "a", 210, 100, 0)) == null);
        check(cache.get(new CueCache.Key("one", "a", 200, 100, 1)) == null);
        cache.clear();
        // Arabic and Korean single letters can exceed one second at 1.5x.
        var letter = new CueCache.Capture();
        letter.append(new byte[56000], 56000);
        cache.put(key, letter);
        check(cache.get(key) != null && cache.get(key).length == 56000);
        for (int rate = 1; rate <= 26; rate++)
            cache.put(new CueCache.Key("one", "b", rate, 100, 0), letter);
        check(cache.get(key) != null);
        for (int rate = 27; rate <= 40; rate++)
            cache.put(new CueCache.Key("one", "b", rate, 100, 0), letter);
        check(cache.get(new CueCache.Key("one", "b", 1, 100, 0)) == null);
        cache.clear();
        cache.put(key, new CueCache.Capture());
        check(cache.get(key) == null);
        var longCue = new CueCache.Capture();
        longCue.append(pcm, 2);
        longCue.append(new byte[100000], 100000);
        longCue.append(pcm, 2);
        cache.put(key, longCue);
        check(cache.get(key) == null);
        cache.put(key, pending);
        for (int rate = 1; rate <= 100; rate++)
            cache.put(new CueCache.Key("one", "a", rate, 100, 0), pending);
        check(cache.get(key) == null);
    }
}
