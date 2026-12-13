package me.onj.phonon.android;

import android.content.Context;
import android.util.Log;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

final class LanguagePackJobs {
    enum Stage { QUEUED, DOWNLOADING, REMOVING, COMPLETE, CANCELLED, FAILED }
    record Item(Stage stage, int percent, String detail) {}
    record Snapshot(boolean busy, boolean removing, long revision, Map<String, Item> items, String lastReady) {}

    private static boolean busy;
    private static boolean removing;
    private static long revision;
    private static String lastReady = "";
    private static final Map<String, Item> ITEMS = new HashMap<>();
    private static final AtomicBoolean CANCEL = new AtomicBoolean();

    static Path root(Context context) { return context.getNoBackupFilesDir().toPath().resolve("language-packs"); }

    static synchronized Snapshot snapshot() {
        return new Snapshot(busy, removing, revision, Collections.unmodifiableMap(new HashMap<>(ITEMS)), lastReady);
    }

    static void cancel() { CANCEL.set(true); }

    static synchronized boolean start(Context context, List<LanguagePacks.Pack> packs, boolean remove) {
        if (busy || packs.isEmpty() || !BootStorage.unlocked(context)) return false;
        busy = true;
        removing = remove;
        lastReady = "";
        ++revision;
        CANCEL.set(false);
        ITEMS.clear();
        for (LanguagePacks.Pack item : packs) put(item, Stage.QUEUED, 0, "");
        Context app = context.getApplicationContext();
        List<LanguagePacks.Pack> batch = new ArrayList<>(packs);
        new Thread(() -> run(app, batch, remove), "Phonon language packs").start();
        return true;
    }

    private static void run(Context app, List<LanguagePacks.Pack> packs, boolean remove) {
        try {
            Path root = root(app);
            try { LanguagePacks.discardInterrupted(root); }
            catch (IOException error) { Log.w("Phonon", "Could not remove interrupted language staging", error); }
            for (LanguagePacks.Pack item : packs) {
                if (CANCEL.get()) { put(item, Stage.CANCELLED, 0, ""); continue; }
                put(item, remove ? Stage.REMOVING : Stage.DOWNLOADING, 0, "");
                boolean downloaded = false;
                try {
                    if (remove) LanguagePacks.remove(root, item);
                    else LanguagePacks.download(root, item, CANCEL::get, bytes ->
                            put(item, Stage.DOWNLOADING, (int) Math.min(99, bytes * 100 / item.size()), ""));
                    put(item, Stage.COMPLETE, 100, "");
                    downloaded = !remove;
                } catch (IOException error) {
                    Log.w("Phonon", "Optional language operation failed: " + item.code(), error);
                    if (CANCEL.get()) put(item, Stage.CANCELLED, 0, "");
                    else if (error instanceof java.net.SocketTimeoutException) put(item, Stage.FAILED, 0, "Connection timed out.");
                    else if (error instanceof java.net.UnknownHostException) put(item, Stage.FAILED, 0, "Could not reach the download server.");
                    else if (error.getClass() == IOException.class) put(item, Stage.FAILED, 0, error.getMessage());
                    else put(item, Stage.FAILED, 0, "Check available storage and try again.");
                }
                VoiceCatalog.packsChanged(app, remove);
                synchronized (LanguagePackJobs.class) {
                    if (downloaded) lastReady = item.locale().getDisplayLanguage() + " is ready.";
                    ++revision;
                }
            }
        } finally {
            synchronized (LanguagePackJobs.class) { busy = false; }
        }
    }

    private static synchronized void put(LanguagePacks.Pack pack, Stage stage, int percent, String detail) {
        ITEMS.put(pack.code(), new Item(stage, percent, detail));
    }
}
