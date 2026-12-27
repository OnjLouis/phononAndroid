package me.onj.phonon.android;

import static android.speech.tts.TextToSpeech.ERROR;
import static android.speech.tts.TextToSpeech.LANG_AVAILABLE;
import static android.speech.tts.TextToSpeech.LANG_COUNTRY_AVAILABLE;
import static android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED;
import static android.speech.tts.TextToSpeech.SUCCESS;

import android.app.ActivityManager;
import android.media.AudioFormat;
import android.content.Context;
import android.speech.tts.SynthesisCallback;
import android.speech.tts.SynthesisRequest;
import android.speech.tts.TextToSpeechService;
import android.speech.tts.Voice;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public final class PhononService extends TextToSpeechService {
    private final AtomicLong generation = new AtomicLong();
    // Pack jobs run in the same process but outside the TTS service lifecycle.
    private static final Object ENGINE_LOCK = new Object();
    private static final EngineCache<NativeEngine> ENGINES = new EngineCache<>(
            path -> new NativeEngine(path.getPath()), NativeEngine::close);
    private final AtomicBoolean trimPending = new AtomicBoolean();
    private final CueCache cues = new CueCache();
    private boolean lowRam;
    private File stockPath;
    private boolean unlockedPrepared;
    private volatile boolean destroyed;
    private static final String DRAFT_FILE = "draft-voice.safetensors";

    @Override public void onCreate() {
        super.onCreate();
        lowRam = getSystemService(ActivityManager.class).isLowRamDevice();
        new Thread(() -> {
            synchronized (ENGINE_LOCK) {
                if (destroyed) return;
                try { prepareStock(); }
                catch (Exception | LinkageError error) { Log.w("Phonon", "Model preload failed", error); }
            }
        }, "Phonon preload").start();
    }

    private void prepareStock() throws Exception {
        if (stockPath == null) {
            stockPath = ModelFiles.prepare(this);
            ENGINES.primary(stockPath);
            ModelFiles.discardSuperseded(this, stockPath);
        }
        if (!unlockedPrepared && BootStorage.unlocked(this)) {
            new File(getCacheDir(), DRAFT_FILE).delete();
            VoiceCatalog.syncBootSelection(this);
            PauseLength.syncBootPreference(this);
            ModelFiles.discardSuperseded(this, stockPath);
            unlockedPrepared = true;
        }
    }

    static void removePack(Path root, LanguagePacks.Pack pack) throws IOException {
        synchronized (ENGINE_LOCK) {
            ENGINES.remove(root.resolve(pack.directory()).toFile());
            LanguagePacks.remove(root, pack);
        }
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_BACKGROUND || (level >= TRIM_MEMORY_RUNNING_LOW && level < TRIM_MEMORY_UI_HIDDEN)) {
            trimSpare();
        }
    }

    @Override public void onLowMemory() {
        super.onLowMemory();
        trimSpare();
    }

    private void trimSpare() {
        if (!trimPending.compareAndSet(false, true)) return;
        // Never wait for a long utterance on Android's main thread.
        new Thread(() -> {
            synchronized (ENGINE_LOCK) {
                ENGINES.trim();
                cues.clear();
                trimPending.set(false);
            }
        }, "Phonon trim").start();
    }

    private File modelPath(VoiceCatalog.Entry voice) {
        if (voice.pack() == null) return stockPath;
        if (!BootStorage.unlocked(this)) return null;
        var path = LanguagePacks.installed(LanguagePackJobs.root(this), voice.pack());
        return path == null ? null : path.toFile();
    }

    @Override protected String[] onGetLanguage() {
        Locale l = Locale.getDefault();
        Locale available = VoiceCatalog.preferred(this, l.getLanguage(), l.getCountry()).locale();
        return new String[]{available.getISO3Language(), available.getISO3Country(), ""};
    }

    @Override protected int onIsLanguageAvailable(String lang, String country, String variant) {
        List<VoiceCatalog.Entry> voices = VoiceCatalog.matching(this, lang);
        if (voices.isEmpty()) return LANG_NOT_SUPPORTED;
        for (VoiceCatalog.Entry voice : voices) if (VoiceCatalog.hasCountry(voice, country)) return LANG_COUNTRY_AVAILABLE;
        return LANG_AVAILABLE;
    }

    @Override protected int onLoadLanguage(String lang, String country, String variant) {
        return onIsLanguageAvailable(lang, country, variant);
    }

    @Override public List<Voice> onGetVoices() {
        List<Voice> voices = new ArrayList<>();
        for (VoiceCatalog.Entry entry : VoiceCatalog.entries(this)) voices.add(VoiceCatalog.systemVoice(entry));
        for (Locale locale : VoiceCatalog.locales(this)) voices.add(VoiceCatalog.defaultVoice(locale));
        return voices;
    }

    @Override public int onIsValidVoiceName(String name) {
        // Android may cache an installed voice ID after the user removes its language.
        return VoiceCatalog.named(this, name) != null || VoiceCatalog.defaultLocale(this, name) != null
                || VoiceCatalog.optionalVoiceLocale(name) != null ? SUCCESS : ERROR;
    }

    @Override public int onLoadVoice(String name) { return onIsValidVoiceName(name); }

    @Override public String onGetDefaultVoiceNameFor(String lang, String country, String variant) {
        return VoiceCatalog.defaultName(VoiceCatalog.preferred(this, lang, country).locale());
    }

    @Override protected void onStop() { generation.incrementAndGet(); }

    private static volatile Draft draft;
    record Draft(String token, byte[] data, Locale locale) {}

    static void setDraft(Draft value) { draft = value; }
    static String draftKey(Context context) { return context.getPackageName() + ":draftVoice"; }

    private static void rejectDraft(SynthesisCallback callback) {
        // Older Android file-synthesis callbacks only report an error after start/done.
        if (callback.start(NativeEngine.SAMPLE_RATE, AudioFormat.ENCODING_PCM_16BIT, 1) == SUCCESS) {
            callback.error();
            callback.done();
        }
    }

    @Override protected void onSynthesizeText(SynthesisRequest request, SynthesisCallback callback) {
        long token = generation.get();
        CharSequence text = request.getCharSequenceText();
        synchronized (ENGINE_LOCK) {
            if (destroyed || token != generation.get()) return;
            File draftFile = null;
            try {
                prepareStock();
                String draftToken = BootStorage.unlocked(this) && request.getCallerUid() == android.os.Process.myUid()
                        ? request.getParams().getString(draftKey(this)) : null;
                VoiceCatalog.Entry voice;
                if (draftToken == null) {
                    voice = VoiceCatalog.forRequest(this, request.getVoiceName(), request.getLanguage(), request.getCountry());
                } else {
                    Draft pending = draft;
                    if (pending == null || !pending.token().equals(draftToken)) { rejectDraft(callback); return; }
                    draftFile = new File(getCacheDir(), DRAFT_FILE);
                    java.nio.file.Files.write(draftFile.toPath(), pending.data());
                    voice = new VoiceCatalog.Entry(pending.token(), "", "", pending.locale(), false, draftFile,
                            VoiceCatalog.packFor(pending.locale()));
                }
                VoiceCatalog.Entry selected = voice;
                if (destroyed || token != generation.get()) return;
                NativeEngine active = null;
                if (voice.pack() != null && BootStorage.unlocked(this)) {
                    File path = modelPath(voice);
                    if (path != null) {
                        try { active = ENGINES.primary(path); }
                        catch (IOException failure) {
                            Log.w("Phonon", "Optional model unavailable; using a built-in voice", failure);
                        }
                    }
                }
                if (active == null) {
                    if (voice.pack() != null && draftToken != null) { rejectDraft(callback); return; }
                    if (voice.pack() != null) selected = VoiceCatalog.stockPreferred(this, voice.language(), voice.locale().getCountry());
                    active = ENGINES.primary(stockPath);
                }
                if (!active.prepareVoice(selected)) {
                    if (draftToken != null) { rejectDraft(callback); return; }
                    selected = selected.pack() == null
                            ? VoiceCatalog.stockPreferred(this, voice.language(), voice.locale().getCountry())
                            : VoiceCatalog.preferred(this, voice.language(), voice.locale().getCountry());
                }
                if (token != generation.get()) return;
                if (callback.start(NativeEngine.SAMPLE_RATE, AudioFormat.ENCODING_PCM_16BIT, 1) != SUCCESS) return;
                String original = text == null ? "" : text.toString();
                PauseLength pause = PauseLength.selected(this);
                int pitch = BootStorage.speechPreferences(this).getBoolean(BootStorage.IGNORE_SYSTEM_PITCH, false)
                        ? 100 : request.getPitch();
                boolean boostVolume = BootStorage.unlocked(this)
                        && getSharedPreferences("phonon", MODE_PRIVATE).getBoolean(VolumeBoost.KEY, false);
                boolean highlight = !original.isEmpty()
                        && original.length() <= WordHighlight.MAX_TEXT_LENGTH && draftToken == null
                        && WordHighlight.compatible(request.getSpeechRate(), pitch, pause == PauseLength.DEFAULT)
                        && BootStorage.unlocked(this)
                        && getSharedPreferences("phonon", MODE_PRIVATE).getBoolean(WordHighlight.KEY, false);
                var readingVoice = draftToken == null ? readingFallback(selected) : null;
                File readingPath = readingVoice == null ? null : modelPath(readingVoice);
                var audio = new RequestAudio(request, callback, token, pause, pitch, boostVolume,
                        highlight ? new WordHighlight(original) : null);
                boolean ok = true;
                if (!original.trim().isEmpty()) {
                    var runs = ReadingFallback.runs(original, selected.language(),
                            readingPath != null ? readingVoice.language() : "",
                            readingPath != null ? languageSpans(text) : java.util.List.of());
                    for (var run : runs) {
                        if (destroyed || token != generation.get()) return;
                        if (run.usesFallback() && readingPath != null) {
                            NativeEngine alternate = null;
                            try { alternate = ENGINES.fallback(readingPath); }
                            catch (IOException failure) { Log.w("Phonon", "Could not load the reading fallback model"); }
                            if (alternate != null && alternate.prepareVoice(readingVoice)) {
                                int before = audio.frames;
                                if (audio.render(run, alternate, readingVoice)) continue;
                                if (audio.stopped || audio.frames != before) { ok = false; break; }
                            }
                            readingPath = null;
                        }
                        if (!audio.render(run, active, selected)) { ok = false; break; }
                    }
                }
                if (token != generation.get() || destroyed) return;
                if (ok && audio.finish()) callback.done(); else if (token == generation.get()) callback.error();
            } catch (Exception | LinkageError error) {
                Log.w("Phonon", "Speech request failed", error);
                if (token == generation.get() && !destroyed) callback.error();
            } finally {
                if (lowRam) ENGINES.trim();
                if (draftFile != null && !draftFile.delete()) Log.w("Phonon", "Could not clear a preview file");
            }
        }
    }

    private VoiceCatalog.Entry readingFallback(VoiceCatalog.Entry primary) {
        if (!BootStorage.unlocked(this)) return null;
        String id = getSharedPreferences("phonon", MODE_PRIVATE).getString(ReadingFallback.KEY, "");
        if (id.isEmpty()) return null;
        var voice = VoiceCatalog.named(this, id);
        return voice != null && ReadingFallback.supports(primary.language(), voice.language()) ? voice : null;
    }

    private static java.util.List<ReadingFallback.LanguageSpan> languageSpans(CharSequence text) {
        if (!(text instanceof android.text.Spanned styled)) return java.util.List.of();
        var tags = new java.util.ArrayList<ReadingFallback.LanguageSpan>();
        for (int start = 0; start < styled.length();) {
            int end = styled.nextSpanTransition(start, styled.length(), android.text.style.LocaleSpan.class);
            android.text.style.LocaleSpan mostSpecific = null;
            int size = Integer.MAX_VALUE;
            for (var span : styled.getSpans(start, end, android.text.style.LocaleSpan.class)) {
                int length = styled.getSpanEnd(span) - styled.getSpanStart(span);
                if (length > 0 && length < size && span.getLocale() != null) {
                    size = length;
                    mostSpecific = span;
                }
            }
            if (mostSpecific != null) {
                tags.add(new ReadingFallback.LanguageSpan(start, end, mostSpecific.getLocale().toLanguageTag()));
            }
            start = end;
        }
        return tags;
    }

    private final class RequestAudio {
        private static final int MIN_BUFFERED_TEXT = 32;
        private final SynthesisRequest request;
        private final SynthesisCallback callback;
        private final long token;
        private final PauseLength pause;
        private final int pitch;
        private final boolean boost;
        private final WordHighlight ranges;
        private final SpeechLead lead;
        private int frames;
        private boolean stopped;

        RequestAudio(SynthesisRequest request, SynthesisCallback callback, long token, PauseLength pause,
                     int pitch, boolean boost, WordHighlight ranges) {
            this.request = request;
            this.callback = callback;
            this.token = token;
            this.pause = pause;
            this.pitch = pitch;
            this.boost = boost;
            this.ranges = ranges;
            this.lead = ranges == null && request.getCharSequenceText() != null
                    && request.getCharSequenceText().length() >= MIN_BUFFERED_TEXT
                    ? new SpeechLead(this::send) : null;
        }

        boolean finish() {
            return lead == null || lead.finish();
        }

        boolean render(ReadingFallback.Run run, NativeEngine engine, VoiceCatalog.Entry voice) {
            var prompt = SpeechPrompt.prepare(run.text(), voice.locale(), ranges != null);
            int startFrame = frames;
            NativeEngine.MarkerSink markers = ranges == null || prompt.text().length() > WordHighlight.MAX_TEXT_LENGTH
                    ? null : (frame, start, end) -> {
                        if (destroyed || token != generation.get()) return false;
                        start = run.offset() + prompt.sourceStart(start);
                        end = run.offset() + prompt.sourceEnd(end);
                        if (ranges.accept(startFrame + frame, start, end)) callback.rangeStart(startFrame + frame, start, end);
                        return true;
                    };
            int rate = request.getSpeechRate();
            if (ranges != null || voice.importFile() != null || run.usesFallback()
                    || run.text().length() != request.getCharSequenceText().length()
                    || !CueCache.allowed(run.text()) || !BootStorage.unlocked(PhononService.this)) {
                return engine.speak(prompt.text(), voice, rate, pitch, pause, this::audio, markers);
            }
            var key = new CueCache.Key(voice.id(), run.text(), rate, pitch, pause.nativeMode);
            byte[] hit = cues.get(key);
            if (hit != null) return audio(hit, hit.length);

            var capture = new CueCache.Capture();
            boolean ok = engine.speak(prompt.text(), voice, rate, pitch, pause, (pcm, length) -> {
                capture.append(pcm, length);
                return audio(pcm, length);
            });
            if (ok && !stopped && !destroyed && token == generation.get()) cues.put(key, capture);
            return ok;
        }

        private boolean audio(byte[] pcm, int length) {
            if (destroyed || token != generation.get()) { stopped = true; return false; }
            if (lead != null) return lead.push(pcm, length, android.os.SystemClock.elapsedRealtime());
            return send(pcm, length);
        }

        private boolean send(byte[] pcm, int length) {
            int max = callback.getMaxBufferSize() & ~1;
            if (max == 0 || destroyed || token != generation.get()) { stopped = true; return false; }
            if (boost) VolumeBoost.apply(pcm, length);
            for (int offset = 0; offset < length; offset += max) {
                int bytes = Math.min(max, length - offset);
                if (token != generation.get() || callback.audioAvailable(pcm, offset, bytes) != SUCCESS) {
                    stopped = true;
                    return false;
                }
                frames += bytes / 2;
            }
            return true;
        }
    }

    @Override public void onDestroy() {
        destroyed = true;
        onStop();
        new Thread(() -> {
            synchronized (ENGINE_LOCK) {
                ENGINES.clear();
                cues.clear();
            }
        }, "Phonon shutdown").start();
        super.onDestroy();
    }
}
