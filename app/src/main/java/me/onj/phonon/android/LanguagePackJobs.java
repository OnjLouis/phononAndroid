package me.onj.phonon.android;

import android.content.Context;
import android.util.Log;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

final class LanguagePackJobs {
    enum Stage { QUEUED, DOWNLOADING, REMOVING, COMPLETE, CANCELLED, FAILED }
    record Item(Stage stage, int percent, int detail) {}
    record Snapshot(boolean busy, boolean removing, long revision, Map<String, Item> items, Locale lastReady) {
        String announcement(Context context) {
            if (lastReady == null) return "";
            Locale locale = context.getResources().getConfiguration().getLocales().get(0);
            return context.getString(R.string.language_ready, lastReady.getDisplayLanguage(locale));
        }
    }

    private static boolean busy;
    private static boolean removing;
    private static long revision;
    private static Locale lastReady;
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
        lastReady = null;
        ++revision;
        CANCEL.set(false);
        ITEMS.clear();
        for (LanguagePacks.Pack item : packs) put(item, Stage.QUEUED, 0, 0);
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
                if (CANCEL.get()) { put(item, Stage.CANCELLED, 0, 0); continue; }
                put(item, remove ? Stage.REMOVING : Stage.DOWNLOADING, 0, 0);
                boolean downloaded = false;
                try {
                    if (remove) PhononService.removePack(root, item);
                    else LanguagePacks.download(root, item, CANCEL::get, bytes ->
                            put(item, Stage.DOWNLOADING, (int) Math.min(99, bytes * 100 / item.size()), 0));
                    put(item, Stage.COMPLETE, 100, 0);
                    downloaded = !remove;
                } catch (IOException error) {
                    Log.w("Phonon", "Optional language operation failed: " + item.code(), error);
                    if (CANCEL.get()) put(item, Stage.CANCELLED, 0, 0);
                    else if (error instanceof java.net.SocketTimeoutException) put(item, Stage.FAILED, 0, R.string.connection_timed_out);
                    else if (error instanceof java.net.UnknownHostException) put(item, Stage.FAILED, 0, R.string.could_not_reach_the_download);
                    else if (error.getClass() == IOException.class) put(item, Stage.FAILED, 0, R.string.pack_install_error);
                    else put(item, Stage.FAILED, 0, R.string.check_available_storage_and_try);
                }
                VoiceCatalog.packsChanged(app, remove);
                synchronized (LanguagePackJobs.class) {
                    if (downloaded) lastReady = item.locale();
                    ++revision;
                }
            }
        } finally {
            synchronized (LanguagePackJobs.class) { busy = false; }
        }
    }

    private static synchronized void put(LanguagePacks.Pack pack, Stage stage, int percent, int detail) {
        ITEMS.put(pack.code(), new Item(stage, percent, detail));
    }
}
