package me.onj.phonon.android;

import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

final class EngineCacheTests {
    private static final File STOCK = new File("stock");
    private static final File ARABIC = new File("ar");
    private static final File DUTCH = new File("nl");
    private static final class Handle {
        final File path;
        boolean closed;
        Handle(File path) { this.path = path; }
    }

    private final Set<Handle> live = new HashSet<>();
    private boolean fail;
    private int openings;
    private final EngineCache<Handle> cache = new EngineCache<>(path -> {
        if (fail) throw new IOException("load failed");
        check(live.size() < 2, "third engine loaded before eviction");
        var handle = new Handle(path);
        live.add(handle);
        openings++;
        return handle;
    }, handle -> {
        check(live.remove(handle) && !handle.closed, "double close");
        handle.closed = true;
    });

    private static void check(boolean success, String message) {
        if (!success) throw new AssertionError(message);
    }

    private void exercise() throws IOException {
        var first = cache.primary(STOCK);
        check(live.size() == 1, "eager load");
        var arabic = cache.primary(ARABIC);
        for (int i = 0; i < 12; i++) {
            check(cache.primary(STOCK) == first, "stock reopened");
            check(cache.primary(ARABIC) == arabic, "Arabic reopened");
        }
        check(openings == 2, "unnecessary load");
        cache.primary(STOCK);
        var dutch = cache.primary(DUTCH);
        check(arabic.closed && !first.closed, "wrong model evicted");
        cache.primary(STOCK);
        check(cache.fallback(DUTCH) == dutch, "fallback not reused");
        cache.trim();
        check(dutch.closed && !first.closed && live.size() == 1, "trim closed primary");
        arabic = cache.fallback(ARABIC);
        check(!first.closed && !arabic.closed, "fallback displaced primary");
        cache.remove(ARABIC);
        check(arabic.closed && !first.closed, "removed pack retained");
        arabic = cache.primary(ARABIC);
        cache.remove(ARABIC);
        check(arabic.closed && cache.primary(STOCK) == first, "stale active pack");
        fail = true;
        try {
            cache.fallback(DUTCH);
            throw new AssertionError("loader error not propagated");
        } catch (IOException expected) {
            check(!first.closed && live.size() == 1, "failure discarded primary");
        }
        fail = false;
        cache.clear();
        cache.clear();
        check(live.isEmpty(), "shutdown leak");
        System.out.println("Engine cache checks passed");
    }

    public static void main(String[] args) throws IOException { new EngineCacheTests().exercise(); }
}
