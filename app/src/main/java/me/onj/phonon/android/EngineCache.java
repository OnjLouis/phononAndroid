package me.onj.phonon.android;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.function.Consumer;

// The service serializes access, including eviction, with its synthesis lock.
final class EngineCache<T> {
    interface Loader<T> { T open(File path) throws IOException; }
    private static final int CAPACITY = 2;
    private final LinkedHashMap<File, T> engines = new LinkedHashMap<>(CAPACITY, 0.75f, true);
    private final Loader<T> loader;
    private final Consumer<T> close;
    private File primary;

    EngineCache(Loader<T> loader, Consumer<T> close) {
        this.loader = loader;
        this.close = close;
    }

    T primary(File path) throws IOException {
        T engine = open(path);
        primary = path;
        return engine;
    }

    T fallback(File path) throws IOException {
        // A fallback can be requested midway through a sentence. Never evict its primary.
        if (primary != null) engines.get(primary);
        return open(path);
    }

    private T open(File path) throws IOException {
        T cached = engines.get(path);
        if (cached != null) return cached;
        if (engines.size() == CAPACITY) remove(engines.keySet().iterator().next());
        T engine = loader.open(path);
        engines.put(path, engine);
        return engine;
    }

    void remove(File path) {
        T old = engines.remove(path);
        if (path.equals(primary)) primary = null;
        if (old != null) close.accept(old);
    }

    void trim() {
        var it = engines.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            if (entry.getKey().equals(primary)) continue;
            T engine = entry.getValue();
            it.remove();
            close.accept(engine);
        }
    }

    void clear() {
        primary = null;
        trim();
    }
}
