package me.onj.phonon.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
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
    private String preparationStatus = "Preparing voices...";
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
        MenuItem help = toolbar.getMenu().add("Help");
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
        status = heading(page, preparationStatus, 16);
        status.setAccessibilityHeading(false);
        heading(page, "Voice", 20);
        previousLanguage = button(page, "Previous language", () -> stepLanguage(-1));
        languageButton = button(page, "Language", () -> chooseLanguage());
        nextLanguage = button(page, "Next language", () -> stepLanguage(1));
        previousVoice = button(page, "Previous voice", () -> stepVoice(-1));
        voiceButton = button(page, "Voice", () -> chooseVoice());
        nextVoice = button(page, "Next voice", () -> stepVoice(1));
        button(page, "Use this voice for system speech", this::useForSystem);
        systemVoice = heading(page, "", 16);
        systemVoice.setAccessibilityHeading(false);
        systemVoice.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        refreshNames();
        refreshSystemVoice();
        button(page, "Manage languages", () -> new ManageLanguagesDialog(this, this::watchPackChanges).show());
        manageVoices = button(page, "Manage imported voices", this::manageImportedVoices);
        manageVoices.setEnabled(false);
        readingFallback = button(page, "Reading fallback voice", this::chooseReadingFallback);
        refreshReadingFallback();
        pauseLength = button(page, "Pause length: " + PauseLength.selected(this).label, this::choosePauseLength);
        CheckBox volumeBoost = new CheckBox(this);
        volumeBoost.setText("Volume boost");
        volumeBoost.setChecked(preferences.getBoolean(VolumeBoost.KEY, false));
        volumeBoost.setOnCheckedChangeListener((view, checked) ->
                preferences.edit().putBoolean(VolumeBoost.KEY, checked).apply());
        page.addView(volumeBoost);
        heading(page, "Preview", 20);
        CheckBox autoPlay = new CheckBox(this);
        autoPlay.setText("Play when voice changes");
        autoPlay.setChecked(preferences.getBoolean(AUTOPLAY, false));
        autoPlay.setOnCheckedChangeListener((view, checked) -> preferences.edit().putBoolean(AUTOPLAY, checked).apply());
        page.addView(autoPlay);
        text = new EditText(this);
        text.setHint("Test text");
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
        play = button(page, "Test Voice", this::speak);
        resetSample = button(page, "Reset Sample", () -> {
            stop();
            replaceSample(preview.reset());
            resetSample.setVisibility(View.GONE);
        });
        resetSample.setVisibility(View.GONE);
        stop = button(page, "Stop", this::stop);
        play.setEnabled(false);
        stop.setEnabled(false);
        heading(page, "System", 20);
        button(page, "Open text-to-speech settings", this::openSpeechSettings);
        CheckBox highlighting = new CheckBox(this);
        highlighting.setText("Word highlighting (experimental)");
        highlighting.setChecked(preferences.getBoolean(WordHighlight.KEY, false));
        highlighting.setOnCheckedChangeListener((view, checked) ->
                preferences.edit().putBoolean(WordHighlight.KEY, checked).apply());
        page.addView(highlighting);
        updates = button(page, "Check for updates", this::checkUpdates);
        heading(page, "About", 20);
        button(page, "Uses Gradium Phonon · gradium.ai", () -> openWebsite(GRADIUM_URL));
        button(page, "Andre's software catalogue", () -> openWebsite(SOFTWARE_URL));

        tts = new TextToSpeech(this, result -> runOnUiThread(() -> {
            if (isDestroyed()) return;
            connected = result == TextToSpeech.SUCCESS;
            play.setEnabled(ready && connected);
            if (!connected && ready) showStatus("Preview could not connect to Phonon. Reopen the app to try again.");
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
                    if (!isDestroyed()) setPreparationStatus("Could not prepare the voices. Check available storage and reopen Phonon.");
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
            information("Choose one .safetensors voice file from Files.");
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
            var event = android.view.accessibility.AccessibilityEvent.obtain(
                    android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
            event.setContentChangeTypes(android.view.accessibility.AccessibilityEvent.CONTENT_CHANGE_TYPE_TEXT);
            status.sendAccessibilityEventUnchecked(event);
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
        helpSection(page, "What's new in " + BuildConfig.VERSION_NAME,
                "English voices distinguish scores from times, read fractions in context, "
                        + "and spell out durations such as 1m 39s and units such as mAh and kWh. "
                        + "Longer passages can build up a small audio buffer when speech starts slowly.");
        helpSection(page, "Use with TalkBack",
                "Set Phonon as the preferred engine in Android text-to-speech settings. "
                        + "Choose a voice and tap Use this voice for system speech to use it in TalkBack. "
                        + "Previewing other voices does not change your system voice.");
        helpSection(page, "Voices and controls",
                "Phonon includes voices in English, French, German, Spanish and Portuguese. "
                        + "Use Android text-to-speech settings for speaking rate and pitch. "
                        + "Changing languages preserves your preview text. Tap Reset Sample for the built-in text. "
                        + "Pause length adjusts quiet gaps in both previews and system speech. Default leaves those gaps unchanged.");
        helpSection(page, "Reading fallback",
                "Choose one language and voice, or leave it set to None. Phonon follows language tags when "
                        + "the reading app supplies them and can switch between distinct scripts, such as English and Arabic. "
                        + "It does not guess between untagged languages that share a script or change the preferred speech engine.");
        helpSection(page, "Downloadable languages",
                "Open Manage languages to see pack sizes. Installed languages appear first when you open the dialog. "
                        + "Select individual packs or Select all, then choose Download selected or Remove selected. "
                        + "Downloads continue when you close this dialog while the app is running. "
                        + "Phonon announces when each pack is ready. Downloaded voices work offline. "
                        + "Optional languages: Arabic, Dutch, Finnish, Hindi, Italian, Japanese, Korean, Norwegian Bokmal, Polish and Swedish.");
        helpSection(page, "Word highlighting",
                "Turn on Word highlighting (experimental), then select Phonon in a compatible reading app. "
                        + "Use normal rate and pitch and leave Pause length at Default. "
                        + "Word positions are estimates. Other settings and very long requests still speak without highlighting.");
        helpSection(page, "Imported voices",
                "Open a compatible .safetensors file with Phonon, share it to Phonon from Files, "
                        + "or choose Add voice in Manage imported voices. "
                        + "Preview the voice, enter a name and choose a supported spoken language. "
                        + "Use Change language to correct an import later. Imports stay on this device; "
                        + "they do not add new languages to the model. Removing the system voice returns to automatic selection.");
        helpSection(page, "Privacy",
                "Speech runs on your device. Phonon does not send text or audio to a server. "
                        + "Language downloads and update checks contact GitHub. External links open in your browser.");
        helpSection(page, "Credits and licence",
                "Uses Gradium Phonon. Created by Andre Louis with development assistance from OpenAI Codex. "
                        + "The multilingual model is licensed for non-commercial use. Third-party notices are included.");
        button(page, "Gradium · gradium.ai", () -> openWebsite(GRADIUM_URL));
        button(page, "Phonon source and model information", () -> openWebsite("https://github.com/gradium-ai/xn-ptts"));
        new AlertDialog.Builder(this).setTitle("Phonon Help").setView(scroll)
                .setPositiveButton("Done", null).show();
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
            information("No browser is available to open " + address);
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
            groups.putIfAbsent(key(entry), entry.character() ? "English character voices" : entry.locale().getDisplayName());
        }
    }

    private String readyStatus() {
        int count = (int) voices.stream().filter(e -> e.importFile() != null).count();
        int downloaded = (int) voices.stream().filter(e -> e.pack() != null).count();
        String names = String.join(", ", voices.stream().filter(e -> e.pack() != null)
                .map(e -> e.pack().locale().getDisplayLanguage()).distinct().sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(java.util.stream.Collectors.toList()));
        return "Ready: " + (voices.size() - count - downloaded) + " built-in voices, "
                + count + (count == 1 ? " imported voice." : " imported voices.")
                + (names.isEmpty() ? "" : " Downloaded languages: " + names + ".");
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
                    status.setText(hasWindowFocus() && !current.lastReady().isEmpty()
                            ? current.lastReady() + " " + readyStatus() : readyStatus());
                }
            }
            refreshSystemVoice();
        }
        if (current.busy()) main.postDelayed(packChanges, 500);
    }

    private void manageImportedVoices() {
        List<VoiceCatalog.Entry> imports = VoiceCatalog.importedEntries(this);
        var available = VoiceCatalog.importLocales(this);
        AlertDialog.Builder dialog = new AlertDialog.Builder(this).setTitle("Manage imported voices")
                .setPositiveButton("Add voice", (d, which) -> pickVoiceFile())
                .setNegativeButton("Done", null);
        if (imports.isEmpty()) dialog.setMessage("No imported voices.");
        else {
            String[] labels = imports.stream().map(e -> e.name() + ", " + e.locale().getDisplayName()
                            + (available.contains(e.locale()) ? "" : ", language pack not installed"))
                    .toArray(String[]::new);
            dialog.setItems(labels, (d, which) -> manageImportedVoice(imports.get(which)));
        }
        dialog.show();
    }

    private void manageImportedVoice(VoiceCatalog.Entry entry) {
        boolean playable = VoiceCatalog.named(this, entry.id()) != null;
        String[] actions = playable ? new String[]{"Select for preview", "Change language", "Remove"}
                : new String[]{"Change language", "Remove"};
        new AlertDialog.Builder(this).setTitle(entry.name())
                .setItems(actions, (d, which) -> {
                    switch (playable ? which : which + 1) {
                        case 0 -> { group = key(entry); chooseManually(entry); }
                        case 1 -> editImportedVoice(entry);
                        case 2 -> confirmVoiceRemoval(entry);
                    }
                })
                .setNegativeButton("Back", (d, which) -> manageImportedVoices()).show();
    }

    private void editImportedVoice(VoiceCatalog.Entry entry) {
        background.execute(() -> {
            try (InputStream input = Files.newInputStream(entry.importFile().toPath())) {
                byte[] bytes = ImportedVoices.read(input);
                runOnUiThread(() -> { if (!isDestroyed()) showImportForm(bytes, entry.name(), entry); });
            } catch (IOException error) {
                runOnUiThread(() -> { if (!isDestroyed()) information("Could not read this imported voice."); });
            }
        });
    }

    private void confirmVoiceRemoval(VoiceCatalog.Entry entry) {
        new AlertDialog.Builder(this).setTitle("Remove " + entry.name() + "?")
                .setMessage("This removes only Phonon’s copy. If it is your selected system voice, Phonon returns to automatic selection.")
                .setNegativeButton("Cancel", (d, which) -> manageImportedVoices())
                .setPositiveButton("Remove", (d, which) -> {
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
                            runOnUiThread(() -> { if (!isDestroyed()) information("Could not remove this voice."); });
                        }
                    });
                }).show();
    }

    private void pickVoiceFile() {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE);
        // Providers differ on how they label SafeTensors; validate contents after selection.
        pick.setType("*/*");
        try { startActivityForResult(pick, PICK_VOICE); }
        catch (android.content.ActivityNotFoundException e) { information("No Files app is available."); }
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
                    if (input == null) throw new IOException("Could not open the selected file.");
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
                                .setMessage("Could not read a compatible Phonon .safetensors file.")
                                .setPositiveButton("OK", null).create();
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
            throw new IOException("Choose a .safetensors file.");
        }
        if (fileName != null) {
            String stem = fileName.replaceFirst("(?i)\\.safetensors$", "");
            int length = Math.min(stem.codePointCount(0, stem.length()), 80);
            try { return ImportedVoices.checkedName(stem.substring(0, stem.offsetByCodePoints(0, length))); }
            catch (IOException unnameable) { /* Use an editable default. */ }
        }
        return "Imported Voice";
    }

    private void showImportForm(byte[] bytes, String suggestedName, VoiceCatalog.Entry editing) {
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = paddedPage(scroll);
        EditText name = new EditText(this);
        name.setSingleLine(true);
        name.setId(View.generateViewId());
        name.setText(suggestedName);
        if (editing == null) {
            heading(page, "Voice name", 16).setLabelFor(name.getId());
            page.addView(name);
        }
        Spinner picker = new Spinner(this);
        picker.setId(View.generateViewId());
        heading(page, "Spoken language", 16).setLabelFor(picker.getId());
        List<Locale> locales = new ArrayList<>(VoiceCatalog.importLocales(this));
        List<String> labels = new ArrayList<>();
        labels.add("Choose a language");
        for (Locale locale : locales) labels.add(locale.getDisplayName());
        ArrayAdapter<String> choices = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, labels);
        choices.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        picker.setAdapter(choices);
        if (editing != null) picker.setSelection(locales.indexOf(editing.locale()) + 1);
        page.addView(picker);
        TextView previewStatus = new TextView(this);
        previewStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        Button previewButton = button(page, "Preview voice", () -> {
            if (!connected || !ready) { previewStatus.setText("Preview is not ready."); return; }
            int position = picker.getSelectedItemPosition() - 1;
            Locale locale = position < 0 ? Locale.US : locales.get(position);
            String token = UUID.randomUUID().toString();
            PhononService.setDraft(new PhononService.Draft(token, bytes, locale));
            Bundle parameters = new Bundle();
            parameters.putString(PhononService.draftKey(this), token);
            draftStatus = previewStatus;
            String id = Integer.toString(++sequence);
            if (tts.speak(PreviewSample.forLanguage(locale.getLanguage()), TextToSpeech.QUEUE_FLUSH,
                    parameters, id) == TextToSpeech.SUCCESS) previewStatus.setText("Playing preview.");
            else finishPreview(id, true);
        });
        previewButton.setEnabled(connected && ready);
        button(page, "Stop preview", () -> {
            stopDraft();
            previewStatus.setText("Preview stopped.");
        });
        page.addView(previewStatus);
        String title = editing == null ? "Import voice" : "Change language: " + editing.name();
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(title).setView(scroll)
                .setPositiveButton(editing == null ? "Import" : "Save", null).setNegativeButton("Cancel", null).create();
        voiceImportForm = dialog;
        dialog.setOnDismissListener(d -> {
            voiceImportForm = null;
            stopDraft();
            main.post(this::openPendingVoiceFile);
        });
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String clean;
            try { clean = ImportedVoices.checkedName(name.getText().toString()); }
            catch (IOException e) { name.setError(e.getMessage()); name.requestFocus(); return; }
            int position = picker.getSelectedItemPosition() - 1;
            if (position < 0) {
                picker.requestFocus();
                picker.announceForAccessibility("Choose a spoken language.");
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
                    runOnUiThread(() -> { if (!isDestroyed()) information(error.getMessage()); });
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

    private void chooseLanguage() {
        List<String> tags = new ArrayList<>(groups.keySet());
        new AlertDialog.Builder(this).setTitle("Language")
                .setSingleChoiceItems(groups.values().toArray(new String[0]), tags.indexOf(group), (dialog, item) -> {
                    chooseGroup(tags.get(item));
                    dialog.dismiss();
                }).setNegativeButton("Cancel", null).show();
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
        for (int i = 0; i < labels.length; ++i) labels[i] = choices[i].label;
        new AlertDialog.Builder(this).setTitle("Pause length")
                .setSingleChoiceItems(labels, PauseLength.selected(this).ordinal(), (dialog, item) -> {
                    stop();
                    choices[item].save(this);
                    pauseLength.setText("Pause length: " + choices[item].label);
                    dialog.dismiss();
                }).setNegativeButton("Cancel", null).show();
    }

    private void refreshReadingFallback() {
        String id = preferences.getString(ReadingFallback.KEY, "");
        VoiceCatalog.Entry entry = id.isEmpty() ? null : VoiceCatalog.named(this, id);
        readingFallback.setText("Reading fallback voice: " + (entry != null ? entry.name()
                : id.isEmpty() ? "None" : "Unavailable saved voice"));
    }

    private void chooseReadingFallback() {
        var languages = VoiceCatalog.entries(this).stream().filter(voice -> !voice.character())
                .map(VoiceCatalog.Entry::language).distinct()
                .sorted(java.util.Comparator.comparing(code -> java.util.Locale.forLanguageTag(code).getDisplayLanguage()))
                .collect(java.util.stream.Collectors.toList());
        var labelsByLanguage = new String[languages.size() + 1];
        labelsByLanguage[0] = "None";
        for (int i = 0; i < languages.size(); i++) {
            labelsByLanguage[i + 1] = java.util.Locale.forLanguageTag(languages.get(i)).getDisplayLanguage();
        }
        new AlertDialog.Builder(this).setTitle("Reading fallback language")
                .setItems(labelsByLanguage, (dialog, item) -> {
                    if (item == 0) { saveReadingFallback(""); return; }
                    String language = languages.get(item - 1);
                    List<VoiceCatalog.Entry> choices = VoiceCatalog.matching(this, language).stream()
                            .filter(voice -> !voice.character()).collect(java.util.stream.Collectors.toList());
                    if (choices.isEmpty()) {
                        new AlertDialog.Builder(this).setTitle("No voices installed")
                                .setMessage("Install voices for this language in Manage languages.")
                                .setPositiveButton("OK", null).show();
                        return;
                    }
                    String selected = preferences.getString(ReadingFallback.KEY, "");
                    String[] labels = new String[choices.size()];
                    int checked = -1;
                    for (int i = 0; i < choices.size(); i++) {
                        var voice = choices.get(i);
                        labels[i] = voice.name() + ", " + voice.locale().getDisplayName();
                        if (voice.id().equals(selected)) checked = i;
                    }
                    new AlertDialog.Builder(this).setTitle("Reading fallback voice")
                            .setSingleChoiceItems(labels, checked, (picker, index) -> {
                                saveReadingFallback(choices.get(index).id());
                                picker.dismiss();
                            }).setNegativeButton("Cancel", null).show();
                }).setNegativeButton("Cancel", null).show();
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
        new AlertDialog.Builder(this).setTitle("Voice")
                .setSingleChoiceItems(labels, list.indexOf(voice), (dialog, item) -> {
                    dialog.dismiss();
                    chooseManually(list.get(item));
                }).setNegativeButton("Cancel", null).show();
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
        languageButton.setText("Language: " + groups.get(group));
        voiceButton.setText("Voice: " + voice.name());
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
    }

    private void refreshSystemVoice() {
        VoiceCatalog.Entry saved = VoiceCatalog.savedSystemVoice(this);
        systemVoice.setText(saved == null ? "System voice: Automatic" :
                "System voice: " + saved.name() + ", " + groups.get(key(saved)));
        if (readingFallback != null) refreshReadingFallback();
    }

    private void speak() {
        if (!connected || !ready || text.length() == 0) return;
        String id = Integer.toString(++sequence);
        if (tts.setVoice(VoiceCatalog.systemVoice(voice)) == TextToSpeech.SUCCESS
                && tts.speak(text.getText().toString(), TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.SUCCESS) {
            showStatus("Speaking with " + voice.name() + ".");
            stop.setEnabled(true);
        } else finishPreview(id, true);
    }

    private void finishPreview(String id, boolean error) {
        runOnUiThread(() -> {
            if (isDestroyed() || !Integer.toString(sequence).equals(id)) return;
            if (draftStatus != null) {
                draftStatus.setText(error ? "Phonon could not speak this preview." : "Preview finished.");
                draftStatus = null;
                PhononService.setDraft(null);
                return;
            }
            stop.setEnabled(false);
            showStatus(error ? "Phonon could not speak this preview." : readyStatus());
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
            information("This test build is not connected to the public update feed yet.");
            return;
        }
        updates.setEnabled(false);
        background.execute(() -> {
            try {
                UpdateClient.Candidate update = UpdateClient.check(BuildConfig.VERSION_NAME);
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    updates.setEnabled(true);
                    if (update == null) information("Phonon is up to date.");
                    else new AlertDialog.Builder(this).setTitle("Phonon " + update.version)
                            .setMessage("An update is available. Download and verify it now?")
                            .setPositiveButton("Download", (dialog, item) -> download(update))
                            .setNegativeButton("Not now", null).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> updateError("Could not check for updates.", e));
            }
        });
    }

    private void download(UpdateClient.Candidate candidate) {
        updates.setEnabled(false);
        status.setText("Downloading update...");
        background.execute(() -> {
            try {
                File apk = UpdateClient.downloadAndVerify(getApplicationContext(), candidate, (count, size) -> { });
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    updates.setEnabled(true);
                    status.setText("Update verified.");
                    if (UpdateClient.canInstallPackages(this)) UpdateClient.openInstaller(this, apk);
                    else new AlertDialog.Builder(this).setTitle("Allow update installation")
                            .setMessage("Android requires permission for Phonon to open its verified installer.")
                            .setPositiveButton("Open settings", (dialog, item) -> {
                                pendingUpdate = apk;
                                startActivity(UpdateClient.unknownSourcesSettingsIntent(this));
                            }).setNegativeButton("Cancel", null).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> updateError("Could not download the update.", e));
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
        new AlertDialog.Builder(this).setTitle("Phonon").setMessage(message).setPositiveButton("OK", null).show();
    }

    @Override protected void onDestroy() {
        stopDraft();
        if (tts != null) tts.shutdown();
        background.shutdownNow();
        super.onDestroy();
    }
}
