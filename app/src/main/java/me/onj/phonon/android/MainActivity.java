package me.onj.phonon.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.LocaleSpan;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.MenuItem;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toolbar;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.nio.file.Files;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int PICK_VOICE = 110;
    private static final String INTERFACE = "interfaceLanguage";
    private static final String EDITED_SAMPLE = "editedSample";
    private static final List<String> APP_LANGUAGES = List.of(
            "ar", "de", "en", "es", "fi", "fr", "hi", "it", "ja", "ko", "nb", "nl", "pl", "pt", "sv");
    private static final String GRADIUM_URL = "https://gradium.ai/";
    private static final String SOFTWARE_URL = "https://onj.me/software/";
    private static final String AUTOPLAY = "playOnVoiceChange";
    private final ExecutorService background = Executors.newSingleThreadExecutor();
    private final Map<String, String> groups = new LinkedHashMap<>();
    private final List<VoiceCatalog.Entry> voices = new ArrayList<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable packChanges = this::watchPackChanges;
    private long packRevision;
    private TextToSpeech tts;
    private boolean connected;
    private boolean ready;
    private Button languageButton, voiceButton, play, stop, updates;
    private Button previousLanguage, nextLanguage, previousVoice, nextVoice;
    private Button resetSample;
    private Button pauseLength;
    private Button readingFallback;
    private String preparationStatus;
    private String announcedPreparationStatus;
    private Button manageVoices;
    private TextView status, systemVoice;
    private EditText text;
    private PreviewSample preview;
    private boolean changingSample;
    private SharedPreferences preferences;
    private String group;
    private VoiceCatalog.Entry voice;
    private int sequence;
    private File pendingUpdate;
    private Uri pendingVoiceFile;
    private boolean loadingVoiceFile;
    private AlertDialog voiceImportForm;

    @Override protected void attachBaseContext(Context base) {
        // On older phones localise only the activity, never the speech service.
        if (Build.VERSION.SDK_INT < 33) {
            String language = base.getSharedPreferences("interface", MODE_PRIVATE).getString(INTERFACE, "");
            if (APP_LANGUAGES.contains(language)) {
                Configuration config = new Configuration(base.getResources().getConfiguration());
                config.setLocale(Locale.forLanguageTag(language));
                base = base.createConfigurationContext(config);
            }
        }
        super.attachBaseContext(base);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences("phonon", MODE_PRIVATE);
        loadVoiceCatalog();
        packRevision = LanguagePackJobs.snapshot().revision();
        group = preferences.getString("language", "en-GB");
        if (!groups.containsKey(group)) group = groups.keySet().iterator().next();
        voice = VoiceCatalog.named(this, preferences.getString("voice", "phonon-en-GB-freya"));
        if (voice == null || !key(voice).equals(group)) voice = inGroup().get(0);

        LinearLayout frame = new LinearLayout(this);
        frame.setOrientation(LinearLayout.VERTICAL);
        Toolbar toolbar = new Toolbar(this);
        toolbar.setTitle("Phonon");
        MenuItem help = toolbar.getMenu().add(getString(R.string.help));
        help.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        help.setOnMenuItemClickListener(item -> { showHelp(); return true; });
        frame.addView(toolbar);
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = paddedPage(scroll);
        frame.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(frame);
        frame.setOnApplyWindowInsetsListener((view, insets) -> {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars());
                frame.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            }
            return insets;
        });
        heading(page, "Phonon " + BuildConfig.VERSION_NAME, 24);
        preparationStatus = getString(R.string.preparing_voices_progress);
        status = heading(page, preparationStatus, 16);
        status.setAccessibilityHeading(false);
        Button appLanguage = button(page, getString(R.string.app_language_value, languageName(interfaceLocale())),
                this::chooseAppLanguage);
        appLanguage.setContentDescription(appLanguage.getText() + ". " + getString(R.string.app_language_hint));
        heading(page, getString(R.string.voice), 20);
        previousLanguage = button(page, getString(R.string.previous_language), () -> stepLanguage(-1));
        languageButton = button(page, getString(R.string.language), () -> chooseLanguage());
        nextLanguage = button(page, getString(R.string.next_language), () -> stepLanguage(1));
        previousVoice = button(page, getString(R.string.previous_voice), () -> stepVoice(-1));
        voiceButton = button(page, getString(R.string.voice), () -> chooseVoice());
        nextVoice = button(page, getString(R.string.next_voice), () -> stepVoice(1));
        button(page, getString(R.string.use_this_voice_for_system), this::useForSystem);
        systemVoice = heading(page, "", 16);
        systemVoice.setAccessibilityHeading(false);
        systemVoice.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        refreshNames();
        refreshSystemVoice();
        button(page, getString(R.string.manage_languages), () -> new ManageLanguagesDialog(this, this::watchPackChanges).show());
        manageVoices = button(page, getString(R.string.manage_imported_voices), this::manageImportedVoices);
        manageVoices.setEnabled(false);
        readingFallback = button(page, getString(R.string.fallback_button), this::chooseReadingFallback);
        refreshReadingFallback();
        pauseLength = button(page, getString(R.string.pause_value, getString(PauseLength.selected(this).label)), this::choosePauseLength);
        CheckBox volumeBoost = new CheckBox(this);
        volumeBoost.setText(getString(R.string.volume_boost));
        volumeBoost.setChecked(preferences.getBoolean(VolumeBoost.KEY, false));
        volumeBoost.setOnCheckedChangeListener((view, checked) ->
                preferences.edit().putBoolean(VolumeBoost.KEY, checked).apply());
        page.addView(volumeBoost);
        CheckBox ignorePitch = new CheckBox(this);
        ignorePitch.setText(R.string.ignore_system_pitch);
        SharedPreferences speech = BootStorage.speechPreferences(this);
        ignorePitch.setChecked(speech.getBoolean(BootStorage.IGNORE_SYSTEM_PITCH, false));
        ignorePitch.setOnCheckedChangeListener((view, checked) ->
                speech.edit().putBoolean(BootStorage.IGNORE_SYSTEM_PITCH, checked).apply());
        page.addView(ignorePitch);
        heading(page, getString(R.string.preview), 20);
        CheckBox autoPlay = new CheckBox(this);
        autoPlay.setText(getString(R.string.play_when_voice_changes));
        autoPlay.setChecked(preferences.getBoolean(AUTOPLAY, false));
        autoPlay.setOnCheckedChangeListener((view, checked) -> preferences.edit().putBoolean(AUTOPLAY, checked).apply());
        page.addView(autoPlay);
        text = new EditText(this);
        text.setHint(getString(R.string.test_text));
        preview = new PreviewSample(voice.language());
        text.setText(preview.reset());
        text.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) {
                if (!changingSample) {
                    preview.edit();
                    resetSample.setVisibility(View.VISIBLE);
                }
            }
            @Override public void afterTextChanged(Editable value) { }
        });
        text.setMinLines(3);
        text.setMaxLines(8);
        page.addView(text);
        play = button(page, getString(R.string.test_voice), this::speak);
        resetSample = button(page, getString(R.string.reset_sample), () -> {
            stop();
            replaceSample(preview.reset());
            resetSample.setVisibility(View.GONE);
        });
        resetSample.setVisibility(View.GONE);
        if (state != null && state.containsKey(EDITED_SAMPLE)) text.setText(state.getString(EDITED_SAMPLE));
        stop = button(page, getString(R.string.stop), this::stop);
        play.setEnabled(false);
        stop.setEnabled(false);
        heading(page, getString(R.string.system), 20);
        button(page, getString(R.string.open_text_to_speech_settings), this::openSpeechSettings);
        CheckBox highlighting = new CheckBox(this);
        highlighting.setText(getString(R.string.word_highlighting_experimental));
        highlighting.setChecked(preferences.getBoolean(WordHighlight.KEY, false));
        highlighting.setOnCheckedChangeListener((view, checked) ->
                preferences.edit().putBoolean(WordHighlight.KEY, checked).apply());
        page.addView(highlighting);
        updates = button(page, getString(R.string.check_for_updates), this::checkUpdates);
        heading(page, getString(R.string.about), 20);
        button(page, getString(R.string.uses_gradium_phonon_gradium_ai), () -> openWebsite(GRADIUM_URL));
        button(page, getString(R.string.andre_s_software_catalogue), () -> openWebsite(SOFTWARE_URL));

        tts = new TextToSpeech(this, result -> runOnUiThread(() -> {
            if (isDestroyed()) return;
            connected = result == TextToSpeech.SUCCESS;
            play.setEnabled(ready && connected);
            if (!connected && ready) showStatus(getString(R.string.preview_connection_error));
        }), getPackageName());
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { }
            @Override public void onDone(String id) { finishPreview(id, false); }
            @Override public void onError(String id) { finishPreview(id, true); }
        });
        background.execute(() -> {
            try {
                ModelFiles.prepare(getApplicationContext());
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    ready = true;
                    setPreparationStatus(readyStatus());
                    manageVoices.setEnabled(true);
                    play.setEnabled(connected);
                    openPendingVoiceFile();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (!isDestroyed()) setPreparationStatus(getString(R.string.preparation_failure));
                });
            }
        });
        if (state == null) receiveVoiceIntent(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        receiveVoiceIntent(intent);
    }

    private void receiveVoiceIntent(Intent intent) {
        if (intent == null) return;
        Uri uri;
        try {
            if (Intent.ACTION_VIEW.equals(intent.getAction())) {
                uri = intent.getData();
            } else if (Intent.ACTION_SEND.equals(intent.getAction())) {
                Object stream = intent.getParcelableExtra(Intent.EXTRA_STREAM);
                var clip = intent.getClipData();
                uri = clip != null && clip.getItemCount() > 1 ? null : stream instanceof Uri ? (Uri) stream
                        : (clip != null && clip.getItemCount() == 1 ? clip.getItemAt(0).getUri() : null);
            } else return;
        } catch (RuntimeException invalid) { uri = null; }
        if (uri == null || !"content".equals(uri.getScheme())) {
            information(getString(R.string.file_from_files));
            return;
        }
        pendingVoiceFile = uri;
        openPendingVoiceFile();
    }

    private void openPendingVoiceFile() {
        if (!ready || loadingVoiceFile || voiceImportForm != null || pendingVoiceFile == null || isDestroyed()) return;
        Uri uri = pendingVoiceFile;
        pendingVoiceFile = null;
        openVoiceFile(uri, true);
    }

    private void setPreparationStatus(String message) {
        preparationStatus = message;
        if (hasWindowFocus()) announcePreparationStatus();
        else showStatus(message);
    }

    private void announcePreparationStatus() {
        if (status == null || preparationStatus.equals(announcedPreparationStatus)) return;
        announcedPreparationStatus = preparationStatus;
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        if (!preparationStatus.contentEquals(status.getText())) {
            status.setText(preparationStatus);
        } else {
            // An already-visible initial status has no setText event when focus arrives.
            AccessibilityManager manager = getSystemService(AccessibilityManager.class);
            if (manager == null || !manager.isEnabled()) return;
            var event = android.view.accessibility.AccessibilityEvent.obtain(
                    android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
            event.setContentChangeTypes(android.view.accessibility.AccessibilityEvent.CONTENT_CHANGE_TYPE_TEXT);
            try {
                status.sendAccessibilityEventUnchecked(event);
            } catch (IllegalStateException error) {
                // Accessibility may have been switched off between the check and dispatch.
                if (manager.isEnabled()) throw error;
            }
        }
    }

    private void showStatus(String message) {
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_NONE);
        if (!message.contentEquals(status.getText())) status.setText(message);
    }

    private LinearLayout paddedPage(ScrollView scroll) {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int padding = Math.round(getResources().getDisplayMetrics().density * 16);
        page.setPadding(padding, padding, padding, padding);
        scroll.addView(page);
        return page;
    }

    private void showHelp() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = paddedPage(scroll);
        helpSection(page, getString(R.string.whats_new, BuildConfig.VERSION_NAME), getString(R.string.help_2014));
        helpSection(page, getString(R.string.whats_new, "2.0.13"), getString(R.string.help_2013));
        helpSection(page, getString(R.string.whats_new, "2.0.12"), getString(R.string.help_2012));
        helpSection(page, getString(R.string.whats_new, "2.0.11"), getString(R.string.help_current));
        helpSection(page, getString(R.string.whats_new, "2.0.10"), getString(R.string.help_changes));
        helpSection(page, getString(R.string.use_with_talkback), getString(R.string.help_talkback));
        helpSection(page, getString(R.string.voices_and_controls), getString(R.string.help_controls));
        helpSection(page, getString(R.string.ignore_system_pitch), getString(R.string.help_ignore_system_pitch));
        helpSection(page, getString(R.string.reading_fallback), getString(R.string.help_fallback));
        helpSection(page, getString(R.string.downloadable_languages), getString(R.string.help_packs));
        helpSection(page, getString(R.string.word_highlighting), getString(R.string.help_highlighting));
        helpSection(page, getString(R.string.imported_voices), getString(R.string.help_imports));
        helpSection(page, getString(R.string.privacy), getString(R.string.help_privacy));
        helpSection(page, getString(R.string.credits_and_licence), getString(R.string.help_credits));
        button(page, "Gradium · gradium.ai", () -> openWebsite(GRADIUM_URL));
        button(page, getString(R.string.phonon_source_and_model_information), () -> openWebsite("https://github.com/gradium-ai/xn-ptts"));
        new AlertDialog.Builder(this).setTitle(getString(R.string.phonon_help)).setView(scroll)
                .setPositiveButton(getString(R.string.done), null).show();
    }

    private void helpSection(LinearLayout page, String title, String content) {
        heading(page, title, 20);
        TextView paragraph = new TextView(this);
        paragraph.setText(content);
        paragraph.setTextSize(16);
        page.addView(paragraph);
    }

    private void openWebsite(String address) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(address)));
        } catch (android.content.ActivityNotFoundException e) {
            information(getString(R.string.no_browser_is_available));
        }
    }

    private TextView heading(LinearLayout page, String name, int size) {
        TextView view = new TextView(this);
        view.setText(name);
        view.setTextSize(size);
        view.setAccessibilityHeading(true);
        page.addView(view);
        return view;
    }

    private Button button(LinearLayout page, String name, Runnable action) {
        Button button = new Button(this);
        button.setText(name);
        button.setAllCaps(false);
        button.setOnClickListener(view -> action.run());
        page.addView(button);
        return button;
    }

    private static String key(VoiceCatalog.Entry e) { return e.character() ? "characters" : e.locale().toLanguageTag(); }

    private void loadVoiceCatalog() {
        voices.clear();
        voices.addAll(VoiceCatalog.entries(this));
        groups.clear();
        for (VoiceCatalog.Entry entry : voices) {
            groups.putIfAbsent(key(entry), entry.character() ? getString(R.string.english_character_voices) : entry.locale().getDisplayName(interfaceLocale()));
        }
    }

    private Locale interfaceLocale() {
        return getResources().getConfiguration().getLocales().get(0);
    }

    private String readyStatus() {
        int count = (int) voices.stream().filter(e -> e.importFile() != null).count();
        int downloaded = (int) voices.stream().filter(e -> e.pack() != null).count();
        String names = String.join(", ", voices.stream().filter(e -> e.pack() != null)
                .map(e -> e.pack().locale().getDisplayLanguage(interfaceLocale())).distinct().sorted(java.text.Collator.getInstance(interfaceLocale()))
                .collect(java.util.stream.Collectors.toList()));
        int stock = voices.size() - count - downloaded;
        var number = java.text.NumberFormat.getIntegerInstance(interfaceLocale());
        String counts = getResources().getQuantityString(R.plurals.builtin_count, stock, number.format(stock))
                + ". " + getResources().getQuantityString(R.plurals.import_count, count, number.format(count)) + ".";
        return getString(R.string.ready_value, counts) + (names.isEmpty() ? "" : " " + getString(R.string.downloaded_languages, names));
    }

    private void watchPackChanges() {
        main.removeCallbacks(packChanges);
        if (isDestroyed()) return;
        var current = LanguagePackJobs.snapshot();
        if (current.revision() != packRevision) {
            packRevision = current.revision();
            loadVoiceCatalog();
            if (VoiceCatalog.named(this, voice.id()) == null) {
                VoiceCatalog.Entry fallback = VoiceCatalog.stockPreferred(this, voice.language(), voice.locale().getCountry());
                group = key(fallback);
                choose(fallback);
            } else {
                refreshNames();
                if (ready && !stop.isEnabled()) {
                    String announcement = current.announcement(this);
                    status.setText(hasWindowFocus() && !announcement.isEmpty()
                            ? announcement + " " + readyStatus() : readyStatus());
                }
            }
            refreshSystemVoice();
        }
        if (current.busy()) main.postDelayed(packChanges, 500);
    }

    private void manageImportedVoices() {
        List<VoiceCatalog.Entry> imports = VoiceCatalog.importedEntries(this);
        var available = VoiceCatalog.importLocales(this);
        AlertDialog.Builder dialog = new AlertDialog.Builder(this).setTitle(getString(R.string.manage_imported_voices))
                .setPositiveButton(getString(R.string.add_voice), (d, which) -> pickVoiceFile())
                .setNegativeButton(getString(R.string.done), null);
        if (imports.isEmpty()) dialog.setMessage(getString(R.string.no_imported_voices));
        else {
            String[] labels = imports.stream().map(e -> available.contains(e.locale()) ? e.name() + ", " + e.locale().getDisplayName(interfaceLocale())
                    : getString(R.string.unavailable_language, e.name() + ", " + e.locale().getDisplayName(interfaceLocale())))
                    .toArray(String[]::new);
            dialog.setItems(labels, (d, which) -> manageImportedVoice(imports.get(which)));
        }
        dialog.show();
    }

    private void manageImportedVoice(VoiceCatalog.Entry entry) {
        boolean playable = VoiceCatalog.named(this, entry.id()) != null;
        String[] actions = playable ? new String[]{getString(R.string.select_for_preview), getString(R.string.change_language), getString(R.string.remove)}
                : new String[]{getString(R.string.change_language), getString(R.string.remove)};
        new AlertDialog.Builder(this).setTitle(entry.name())
                .setItems(actions, (d, which) -> {
                    switch (playable ? which : which + 1) {
                        case 0 -> { group = key(entry); chooseManually(entry); }
                        case 1 -> editImportedVoice(entry);
                        case 2 -> confirmVoiceRemoval(entry);
                    }
                })
                .setNegativeButton(getString(R.string.back), (d, which) -> manageImportedVoices()).show();
    }

    private void editImportedVoice(VoiceCatalog.Entry entry) {
        background.execute(() -> {
            try (InputStream input = Files.newInputStream(entry.importFile().toPath())) {
                byte[] bytes = ImportedVoices.read(input);
                runOnUiThread(() -> { if (!isDestroyed()) showImportForm(bytes, entry.name(), entry); });
            } catch (IOException error) {
                runOnUiThread(() -> { if (!isDestroyed()) information(getString(R.string.could_not_read_this_imported)); });
            }
        });
    }

    private void confirmVoiceRemoval(VoiceCatalog.Entry entry) {
        new AlertDialog.Builder(this).setTitle(getString(R.string.remove_named_voice, entry.name()))
                .setMessage(getString(R.string.this_removes_only_phonon_s))
                .setNegativeButton(getString(R.string.cancel), (d, which) -> manageImportedVoices())
                .setPositiveButton(getString(R.string.remove), (d, which) -> {
                    boolean selected = voice.id().equals(entry.id());
                    if (selected) stop();
                    background.execute(() -> {
                        try {
                            VoiceCatalog.removeImport(getApplicationContext(), entry);
                            runOnUiThread(() -> {
                                if (isDestroyed()) return;
                                loadVoiceCatalog();
                                if (voice.id().equals(entry.id())) choose(inGroup().get(0));
                                refreshSystemVoice();
                                status.setText(readyStatus());
                                manageImportedVoices();
                            });
                        } catch (IOException error) {
                            runOnUiThread(() -> { if (!isDestroyed()) information(getString(R.string.could_not_remove_this_voice)); });
                        }
                    });
                }).show();
    }

    private void pickVoiceFile() {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE);
        // Providers differ on how they label SafeTensors; validate contents after selection.
        pick.setType("*/*");
        try { startActivityForResult(pick, PICK_VOICE); }
        catch (android.content.ActivityNotFoundException e) { information(getString(R.string.no_files_app_is_available)); }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_VOICE || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        openVoiceFile(data.getData(), false);
    }

    private void openVoiceFile(Uri uri, boolean external) {
        loadingVoiceFile = true;
        background.execute(() -> {
            try {
                String name = importName(uri, external);
                byte[] bytes;
                try (InputStream input = getContentResolver().openInputStream(uri)) {
                    if (input == null) throw new IOException(getString(R.string.could_not_open_the_selected));
                    bytes = ImportedVoices.read(input);
                }
                runOnUiThread(() -> {
                    loadingVoiceFile = false;
                    if (!isDestroyed()) showImportForm(bytes, name, null);
                });
            } catch (IOException | RuntimeException error) {
                runOnUiThread(() -> {
                    loadingVoiceFile = false;
                    if (!isDestroyed()) {
                        AlertDialog errorDialog = new AlertDialog.Builder(this).setTitle("Phonon")
                                .setMessage(getString(R.string.invalid_file))
                                .setPositiveButton(getString(R.string.ok), null).create();
                        errorDialog.setOnDismissListener(d -> openPendingVoiceFile());
                        errorDialog.show();
                    }
                });
            }
        });
    }

    private String importName(Uri uri, boolean requireExtension) throws IOException {
        String fileName = null;
        try (var result = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (result != null && result.moveToFirst()) {
                fileName = result.getString(0);
            }
        } catch (RuntimeException ignored) { }
        if (requireExtension && (fileName == null || !fileName.toLowerCase(Locale.ROOT).endsWith(".safetensors"))) {
            throw new IOException(getString(R.string.choose_file));
        }
        if (fileName != null) {
            String stem = fileName.replaceFirst("(?i)\\.safetensors$", "");
            int length = Math.min(stem.codePointCount(0, stem.length()), 80);
            try { return ImportedVoices.checkedName(stem.substring(0, stem.offsetByCodePoints(0, length))); }
            catch (IOException unnameable) { /* Use an editable default. */ }
        }
        return getString(R.string.imported_voice);
    }

    private void showImportForm(byte[] bytes, String suggestedName, VoiceCatalog.Entry editing) {
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = paddedPage(scroll);
        EditText name = new EditText(this);
        name.setSingleLine(true);
        name.setId(View.generateViewId());
        name.setText(suggestedName);
        if (editing == null) {
            heading(page, getString(R.string.voice_name), 16).setLabelFor(name.getId());
            page.addView(name);
        }
        Spinner picker = new Spinner(this);
        picker.setId(View.generateViewId());
        heading(page, getString(R.string.spoken_language), 16).setLabelFor(picker.getId());
        List<Locale> locales = new ArrayList<>(VoiceCatalog.importLocales(this));
        List<String> labels = new ArrayList<>();
        labels.add(getString(R.string.choose_a_language));
        for (Locale locale : locales) labels.add(locale.getDisplayName(interfaceLocale()));
        ArrayAdapter<String> choices = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, labels);
        choices.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        picker.setAdapter(choices);
        if (editing != null) picker.setSelection(locales.indexOf(editing.locale()) + 1);
        page.addView(picker);
        TextView previewStatus = new TextView(this);
        previewStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        Button previewButton = button(page, getString(R.string.preview_voice), () -> {
            if (!connected || !ready) { previewStatus.setText(getString(R.string.preview_is_not_ready)); return; }
            int position = picker.getSelectedItemPosition() - 1;
            Locale locale = position < 0 ? Locale.US : locales.get(position);
            String token = UUID.randomUUID().toString();
            PhononService.setDraft(new PhononService.Draft(token, bytes, locale));
            Bundle parameters = new Bundle();
            parameters.putString(PhononService.draftKey(this), token);
            draftStatus = previewStatus;
            String id = Integer.toString(++sequence);
            if (tts.speak(PreviewSample.forLanguage(locale.getLanguage()), TextToSpeech.QUEUE_FLUSH,
                    parameters, id) == TextToSpeech.SUCCESS) previewStatus.setText(getString(R.string.playing_preview));
            else finishPreview(id, true);
        });
        previewButton.setEnabled(connected && ready);
        button(page, getString(R.string.stop_preview), () -> {
            stopDraft();
            previewStatus.setText(getString(R.string.preview_stopped));
        });
        page.addView(previewStatus);
        String title = editing == null ? getString(R.string.import_voice) : getString(R.string.change_language_for, editing.name());
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(title).setView(scroll)
                .setPositiveButton(editing == null ? getString(R.string.import_action) : getString(R.string.save), null).setNegativeButton(getString(R.string.cancel), null).create();
        voiceImportForm = dialog;
        dialog.setOnDismissListener(d -> {
            voiceImportForm = null;
            stopDraft();
            main.post(this::openPendingVoiceFile);
        });
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String clean;
            try { clean = ImportedVoices.checkedName(name.getText().toString()); }
            catch (IOException e) { name.setError(getString(R.string.invalid_name)); name.requestFocus(); return; }
            int position = picker.getSelectedItemPosition() - 1;
            if (position < 0) {
                picker.requestFocus();
                picker.announceForAccessibility(getString(R.string.select_spoken_language));
                return;
            }
            Locale locale = locales.get(position);
            dialog.dismiss();
            background.execute(() -> {
                try {
                    VoiceCatalog.Entry added = editing == null
                            ? VoiceCatalog.addImport(getApplicationContext(), bytes, clean, locale)
                            : VoiceCatalog.changeLanguage(getApplicationContext(), editing, locale);
                    runOnUiThread(() -> {
                        if (isDestroyed()) return;
                        loadVoiceCatalog();
                        if (editing == null || voice.id().equals(added.id())) {
                            group = key(added);
                            choose(added);
                        }
                        refreshSystemVoice();
                        status.setText(readyStatus());
                        if (editing != null) manageImportedVoices();
                    });
                } catch (IOException error) {
                    runOnUiThread(() -> { if (!isDestroyed()) information(getString(R.string.could_not_save_the_voice)); });
                }
            });
        }));
        dialog.show();
    }

    private List<VoiceCatalog.Entry> inGroup() {
        List<VoiceCatalog.Entry> result = new ArrayList<>();
        for (VoiceCatalog.Entry e : voices) if (key(e).equals(group)) result.add(e);
        return result;
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (resetSample.getVisibility() == View.VISIBLE) {
            state.putString(EDITED_SAMPLE, text.getText().toString());
        }
    }

    private static String languageName(Locale locale) {
        return locale.getDisplayLanguage(locale);
    }

    private String selectedAppLanguage() {
        if (Build.VERSION.SDK_INT >= 33) {
            LocaleList languages = getSystemService(android.app.LocaleManager.class).getApplicationLocales();
            return languages.isEmpty() ? "" : languages.get(0).getLanguage();
        }
        return getSharedPreferences("interface", MODE_PRIVATE).getString(INTERFACE, "");
    }

    private void chooseAppLanguage() {
        String selected = selectedAppLanguage();
        CharSequence[] labels = new CharSequence[APP_LANGUAGES.size() + 1];
        labels[0] = getString(R.string.system_default);
        for (int i = 0; i < APP_LANGUAGES.size(); i++) {
            Locale locale = Locale.forLanguageTag(APP_LANGUAGES.get(i));
            SpannableString name = new SpannableString(languageName(locale));
            name.setSpan(new LocaleSpan(locale), 0, name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            labels[i + 1] = name;
        }
        new AlertDialog.Builder(this).setTitle(R.string.app_language)
                .setSingleChoiceItems(labels, APP_LANGUAGES.indexOf(selected) + 1, (dialog, position) -> {
                    dialog.dismiss();
                    String choice = position == 0 ? "" : APP_LANGUAGES.get(position - 1);
                    if (selected.equals(choice)) return;
                    stop();
                    if (Build.VERSION.SDK_INT >= 33) {
                        getSystemService(android.app.LocaleManager.class).setApplicationLocales(
                                LocaleList.forLanguageTags(choice));
                    } else {
                        getSharedPreferences("interface", MODE_PRIVATE).edit().putString(INTERFACE, choice).apply();
                        recreate();
                    }
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void chooseLanguage() {
        List<String> tags = new ArrayList<>(groups.keySet());
        new AlertDialog.Builder(this).setTitle(getString(R.string.language))
                .setSingleChoiceItems(groups.values().toArray(new String[0]), tags.indexOf(group), (dialog, item) -> {
                    chooseGroup(tags.get(item));
                    dialog.dismiss();
                }).setNegativeButton(getString(R.string.cancel), null).show();
    }

    private void chooseGroup(String tag) {
        if (tag == null || tag.equals(group)) return;
        group = tag;
        chooseManually(inGroup().get(0));
    }

    private void stepLanguage(int direction) {
        chooseGroup(SelectionStep.adjacent(new ArrayList<>(groups.keySet()), group, direction));
    }

    private void stepVoice(int direction) {
        VoiceCatalog.Entry target = SelectionStep.adjacent(inGroup(), voice, direction);
        if (target != null) chooseManually(target);
    }

    private void choosePauseLength() {
        PauseLength[] choices = PauseLength.values();
        String[] labels = new String[choices.length];
        for (int i = 0; i < labels.length; ++i) labels[i] = getString(choices[i].label);
        new AlertDialog.Builder(this).setTitle(getString(R.string.pause_length))
                .setSingleChoiceItems(labels, PauseLength.selected(this).ordinal(), (dialog, item) -> {
                    stop();
                    choices[item].save(this);
                    pauseLength.setText(getString(R.string.pause_value, getString(choices[item].label)));
                    dialog.dismiss();
                }).setNegativeButton(getString(R.string.cancel), null).show();
    }

    private void refreshReadingFallback() {
        String id = preferences.getString(ReadingFallback.KEY, "");
        VoiceCatalog.Entry entry = id.isEmpty() ? null : VoiceCatalog.named(this, id);
        readingFallback.setText(getString(R.string.fallback_value, entry != null ? entry.name()
                : id.isEmpty() ? getString(R.string.no_fallback) : getString(R.string.unavailable_saved_voice)));
    }

    private void chooseReadingFallback() {
        var languages = VoiceCatalog.entries(this).stream().filter(voice -> !voice.character())
                .map(VoiceCatalog.Entry::language).distinct()
                .sorted(java.util.Comparator.comparing(code -> java.util.Locale.forLanguageTag(code).getDisplayLanguage(interfaceLocale())))
                .collect(java.util.stream.Collectors.toList());
        var labelsByLanguage = new String[languages.size() + 1];
        labelsByLanguage[0] = getString(R.string.no_fallback);
        for (int i = 0; i < languages.size(); i++) {
            labelsByLanguage[i + 1] = java.util.Locale.forLanguageTag(languages.get(i)).getDisplayLanguage(interfaceLocale());
        }
        new AlertDialog.Builder(this).setTitle(getString(R.string.reading_fallback_language))
                .setItems(labelsByLanguage, (dialog, item) -> {
                    if (item == 0) { saveReadingFallback(""); return; }
                    String language = languages.get(item - 1);
                    List<VoiceCatalog.Entry> choices = VoiceCatalog.matching(this, language).stream()
                            .filter(voice -> !voice.character()).collect(java.util.stream.Collectors.toList());
                    if (choices.isEmpty()) {
                        new AlertDialog.Builder(this).setTitle(getString(R.string.no_voices_installed))
                                .setMessage("Install voices for this language in Manage languages.")
                                .setPositiveButton(getString(R.string.ok), null).show();
                        return;
                    }
                    String selected = preferences.getString(ReadingFallback.KEY, "");
                    String[] labels = new String[choices.size()];
                    int checked = -1;
                    for (int i = 0; i < choices.size(); i++) {
                        var voice = choices.get(i);
                        labels[i] = voice.name() + ", " + voice.locale().getDisplayName(interfaceLocale());
                        if (voice.id().equals(selected)) checked = i;
                    }
                    new AlertDialog.Builder(this).setTitle(getString(R.string.fallback_button))
                            .setSingleChoiceItems(labels, checked, (picker, index) -> {
                                saveReadingFallback(choices.get(index).id());
                                picker.dismiss();
                            }).setNegativeButton(getString(R.string.cancel), null).show();
                }).setNegativeButton(getString(R.string.cancel), null).show();
    }

    private void saveReadingFallback(String id) {
        stop();
        preferences.edit().putString(ReadingFallback.KEY, id).apply();
        refreshReadingFallback();
    }

    private void chooseVoice() {
        List<VoiceCatalog.Entry> list = inGroup();
        String[] labels = new String[list.size()];
        for (int i = 0; i < labels.length; ++i) labels[i] = list.get(i).name();
        new AlertDialog.Builder(this).setTitle(getString(R.string.voice))
                .setSingleChoiceItems(labels, list.indexOf(voice), (dialog, item) -> {
                    dialog.dismiss();
                    chooseManually(list.get(item));
                }).setNegativeButton(getString(R.string.cancel), null).show();
    }

    private void choose(VoiceCatalog.Entry next) {
        stop();
        voice = next;
        String sample = preview.follow(voice.language());
        if (sample != null) replaceSample(sample);
        preferences.edit().putString("language", group).putString("voice", voice.id()).apply();
        refreshNames();
    }

    private void chooseManually(VoiceCatalog.Entry next) {
        boolean changed = !next.id().equals(voice.id());
        choose(next);
        if (changed && preferences.getBoolean(AUTOPLAY, false)) speak();
    }

    private void replaceSample(String sample) {
        if (sample.contentEquals(text.getText())) return;
        changingSample = true;
        try {
            text.setText(sample);
        } finally {
            changingSample = false;
        }
    }

    private void refreshNames() {
        languageButton.setText(getString(R.string.language_value, groups.get(group)));
        voiceButton.setText(getString(R.string.voice_value, voice.name()));
        List<String> tags = new ArrayList<>(groups.keySet());
        List<VoiceCatalog.Entry> current = inGroup();
        updateStep(previousLanguage, groups.get(SelectionStep.adjacent(tags, group, -1)));
        updateStep(nextLanguage, groups.get(SelectionStep.adjacent(tags, group, 1)));
        VoiceCatalog.Entry before = SelectionStep.adjacent(current, voice, -1);
        VoiceCatalog.Entry after = SelectionStep.adjacent(current, voice, 1);
        updateStep(previousVoice, before == null ? null : before.name());
        updateStep(nextVoice, after == null ? null : after.name());
    }

    private static void updateStep(Button control, String destination) {
        control.setEnabled(destination != null);
        String name = destination == null ? control.getText().toString() : control.getText() + ": " + destination;
        if (!name.contentEquals(control.getContentDescription() == null ? "" : control.getContentDescription()))
            control.setContentDescription(name);
    }

    private void useForSystem() {
        android.speech.tts.Voice currentDefault = connected ? tts.getDefaultVoice() : null;
        Locale phone = Locale.getDefault();
        Locale locale = currentDefault == null
                ? VoiceCatalog.preferred(this, phone.getLanguage(), phone.getCountry()).locale()
                : currentDefault.getLocale();
        VoiceCatalog.useForSystem(this, voice, locale);
        refreshSystemVoice();
        String engine = android.provider.Settings.Secure.getString(
                getContentResolver(), android.provider.Settings.Secure.TTS_DEFAULT_SYNTH);
        if (!getPackageName().equals(engine)) openSpeechSettings();
    }

    private void refreshSystemVoice() {
        VoiceCatalog.Entry saved = VoiceCatalog.savedSystemVoice(this);
        systemVoice.setText(saved == null ? getString(R.string.system_voice_auto) :
                getString(R.string.system_voice_value, saved.name() + ", " + groups.get(key(saved))));
        if (readingFallback != null) refreshReadingFallback();
    }

    private void speak() {
        if (!connected || !ready || text.length() == 0) return;
        String id = Integer.toString(++sequence);
        if (tts.setVoice(VoiceCatalog.systemVoice(voice)) == TextToSpeech.SUCCESS
                && tts.speak(text.getText().toString(), TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.SUCCESS) {
            showStatus(getString(R.string.speaking_with, voice.name()));
            stop.setEnabled(true);
        } else finishPreview(id, true);
    }

    private void finishPreview(String id, boolean error) {
        runOnUiThread(() -> {
            if (isDestroyed() || !Integer.toString(sequence).equals(id)) return;
            if (draftStatus != null) {
                draftStatus.setText(error ? getString(R.string.preview_failure) : getString(R.string.preview_finished));
                draftStatus = null;
                PhononService.setDraft(null);
                return;
            }
            stop.setEnabled(false);
            showStatus(error ? getString(R.string.preview_failure) : readyStatus());
        });
    }

    private TextView draftStatus;

    private void stopDraft() {
        if (draftStatus == null) return;
        draftStatus = null;
        PhononService.setDraft(null);
        stop();
    }

    private void stop() {
        sequence++;
        if (tts != null) tts.stop();
        stop.setEnabled(false);
        if (ready) showStatus(readyStatus());
    }

    private void openSpeechSettings() {
        try { startActivity(new Intent("com.android.settings.TTS_SETTINGS")); }
        catch (android.content.ActivityNotFoundException e) { startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
    }

    private void checkUpdates() {
        if (BuildConfig.UPDATE_KEY.isEmpty()) {
            information(getString(R.string.test_update_disabled));
            return;
        }
        updates.setEnabled(false);
        background.execute(() -> {
            try {
                UpdateClient.Candidate update = UpdateClient.check(BuildConfig.VERSION_NAME);
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    updates.setEnabled(true);
                    if (update == null) information(getString(R.string.phonon_is_up_to_date));
                    else new AlertDialog.Builder(this).setTitle("Phonon " + update.version)
                            .setMessage(getString(R.string.an_update_is_available_download))
                            .setPositiveButton(getString(R.string.download), (dialog, item) -> download(update))
                            .setNegativeButton(getString(R.string.not_now), null).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> updateError(getString(R.string.update_check_error), e));
            }
        });
    }

    private void download(UpdateClient.Candidate candidate) {
        updates.setEnabled(false);
        status.setText(getString(R.string.downloading_update));
        background.execute(() -> {
            try {
                File apk = UpdateClient.downloadAndVerify(getApplicationContext(), candidate, (count, size) -> { });
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    updates.setEnabled(true);
                    status.setText(getString(R.string.update_verified));
                    if (UpdateClient.canInstallPackages(this)) UpdateClient.openInstaller(this, apk);
                    else new AlertDialog.Builder(this).setTitle(getString(R.string.allow_update_installation))
                            .setMessage(getString(R.string.update_permission))
                            .setPositiveButton(getString(R.string.open_settings), (dialog, item) -> {
                                pendingUpdate = apk;
                                startActivity(UpdateClient.unknownSourcesSettingsIntent(this));
                            }).setNegativeButton(getString(R.string.cancel), null).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> updateError(getString(R.string.update_download_error), e));
            }
        });
    }

    @Override protected void onResume() {
        super.onResume();
        watchPackChanges();
        if (pendingUpdate != null && UpdateClient.canInstallPackages(this)) {
            File apk = pendingUpdate;
            pendingUpdate = null;
            UpdateClient.openInstaller(this, apk);
        }
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) announcePreparationStatus();
    }

    @Override protected void onStop() {
        main.removeCallbacks(packChanges);
        super.onStop();
    }

    private void updateError(String message, Exception failure) {
        if (isDestroyed()) return;
        updates.setEnabled(true);
        status.setText(message);
        android.util.Log.w("Phonon", message, failure);
        information(message);
    }

    private void information(String message) {
        new AlertDialog.Builder(this).setTitle("Phonon").setMessage(message).setPositiveButton(getString(R.string.ok), null).show();
    }

    @Override protected void onDestroy() {
        stopDraft();
        if (tts != null) tts.shutdown();
        background.shutdownNow();
        super.onDestroy();
    }
}
