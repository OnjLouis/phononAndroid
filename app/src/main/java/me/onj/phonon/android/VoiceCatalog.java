package me.onj.phonon.android;

import android.content.Context;
import android.content.SharedPreferences;
import android.speech.tts.Voice;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.io.File;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class VoiceCatalog {
    private static final String DEFAULT_PREFIX = "phonon-default-";
    private static final String PREFS = "phonon";
    private static final String SYSTEM_VOICE = "systemVoice";
    private static final String SYSTEM_LANGUAGE = "systemVoiceRequestLanguage";

    record Entry(String id, String name, String modelName, Locale locale, boolean character, File importFile,
                 LanguagePacks.Pack pack) {
        Entry(String id, String name, String modelName, Locale locale, boolean character, File importFile) {
            this(id, name, modelName, locale, character, importFile, null);
        }
        String language() { return locale.getLanguage(); }
        String engineLanguage() {
            if (pack != null) return pack.code();
            return language().equals("en") && locale.getCountry().equals("GB") ? "en-gb" : language();
        }
    }
    private static List<Entry> stock;
    private static List<Entry> installed;
    private static Set<Locale> stockLocales;

    private static String voiceId(Locale locale, String name) {
        String stem = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
        return "phonon-" + locale.toLanguageTag() + "-" + stem;
    }

    private static String packVoiceId(LanguagePacks.Pack pack, String name) {
        return "pack-" + voiceId(pack.locale(), name);
    }

    static synchronized List<Entry> entries(Context context) {
        if (!BootStorage.unlocked(context)) return stock(context);
        if (installed != null) return installed;
        List<Entry> entries = new ArrayList<>(stock(context));
        ImportedVoices.cleanInterruptedWrites(context);
        Set<Locale> importable = importLocales(context);
        for (Entry imported : importedEntries(context)) if (importable.contains(imported.locale())) entries.add(imported);
        for (LanguagePacks.Pack pack : LanguagePacks.CATALOGUE) {
            if (LanguagePacks.installed(LanguagePackJobs.root(context), pack) == null) continue;
            for (String name : pack.names()) {
                entries.add(new Entry(packVoiceId(pack, name), name, name, pack.locale(), false, null, pack));
            }
        }
        sort(entries);
        return installed = Collections.unmodifiableList(entries);
    }

    private static synchronized List<Entry> stock(Context context) {
        if (stock != null) return stock;
        try (InputStream stream = context.getAssets().open("voices.json")) {
            JSONArray json = new JSONArray(readText(stream));
            List<Entry> items = new ArrayList<>();
            Set<String> ids = new LinkedHashSet<>();
            for (int i = 0; i < json.length(); ++i) {
                JSONObject voice = json.getJSONObject(i);
                String name = voice.getString("name");
                String modelName = voice.optString("modelName", name);
                String tag = voice.getString("locale");
                boolean character = tag.equals("characters");
                Locale locale = Locale.forLanguageTag(character ? "en-US" : tag);
                String id = voiceId(locale, name);
                if (!ids.add(id)) throw new IOException("Duplicate voice identifier");
                items.add(new Entry(id, name, modelName, locale, character, null));
            }
            sort(items);
            Set<Locale> locales = new LinkedHashSet<>();
            for (Entry entry : items) locales.add(entry.locale());
            stockLocales = Collections.unmodifiableSet(locales);
            return stock = Collections.unmodifiableList(items);
        } catch (Exception e) {
            throw new IllegalStateException("Bundled voice list is invalid", e);
        }
    }

    private static void sort(List<Entry> items) {
        items.sort(Comparator.comparing((Entry e) -> e.locale().toLanguageTag())
                .thenComparing(Entry::character).thenComparing(Entry::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Entry::id));
    }

    static synchronized Entry addImport(Context context, byte[] bytes, String name, Locale locale) throws IOException {
        ImportedVoices.Entry imported = ImportedVoices.add(context, bytes, name, locale);
        installed = null;
        return named(context, imported.id());
    }

    static synchronized void removeImport(Context context, Entry entry) throws IOException {
        ImportedVoices.remove(context, entry.id());
        if (entry.id().equals(preferences(context).getString(SYSTEM_VOICE, null))) {
            preferences(context).edit().remove(SYSTEM_VOICE).remove(SYSTEM_LANGUAGE).apply();
        }
        installed = null;
        syncBootSelection(context);
    }

    static synchronized Entry changeLanguage(Context context, Entry entry, Locale locale) throws IOException {
        ImportedVoices.changeLanguage(context, entry.id(), locale);
        installed = null;
        syncBootSelection(context);
        return named(context, entry.id());
    }

    static List<Entry> matching(Context context, String lang) {
        if (lang == null) return Collections.emptyList();
        List<Entry> result = new ArrayList<>();
        for (Entry e : entries(context)) {
            if (e.language().equalsIgnoreCase(lang) || e.locale().getISO3Language().equalsIgnoreCase(lang)) result.add(e);
        }
        return result;
    }

    static Entry named(Context context, String id) {
        for (Entry e : entries(context)) if (e.id().equals(id)) return e;
        return null;
    }

    static Entry preferred(Context context, String lang, String country) {
        List<Entry> choices = matching(context, lang);
        for (Entry e : choices) if (e.importFile() == null && !e.character() && hasCountry(e, country)) return e;
        for (Entry e : choices) if (e.importFile() == null && !e.character()) return e;
        return stockPreferred(context, lang, country);
    }

    static Entry stockPreferred(Context context, String lang, String country) {
        Entry languageMatch = null;
        for (Entry e : stock(context)) {
            if (e.character() || !(e.language().equalsIgnoreCase(lang) || e.locale().getISO3Language().equalsIgnoreCase(lang))) continue;
            if (hasCountry(e, country)) return e;
            if (languageMatch == null) languageMatch = e;
        }
        if (languageMatch != null) return languageMatch;
        for (Entry e : stock(context)) if (e.name().equals("Freya")) return e;
        return stock(context).get(0);
    }

    static boolean hasCountry(Entry e, String country) {
        return e.locale().getCountry().equalsIgnoreCase(country) || e.locale().getISO3Country().equalsIgnoreCase(country);
    }

    static Voice systemVoice(Entry e) {
        return new Voice(e.id(), e.locale(), Voice.QUALITY_HIGH, Voice.LATENCY_NORMAL, false, Collections.emptySet());
    }

    static String defaultName(Locale locale) { return DEFAULT_PREFIX + locale.toLanguageTag(); }

    static LanguagePacks.Pack packFor(Locale locale) {
        for (LanguagePacks.Pack pack : LanguagePacks.CATALOGUE) if (pack.locale().equals(locale)) return pack;
        return null;
    }

    static synchronized boolean knownImportLocale(Context context, Locale locale) {
        stock(context);
        return stockLocales.contains(locale) || packFor(locale) != null;
    }

    static synchronized Set<Locale> importLocales(Context context) {
        stock(context);
        Set<Locale> locales = new LinkedHashSet<>(stockLocales);
        if (BootStorage.unlocked(context)) {
            for (LanguagePacks.Pack pack : LanguagePacks.CATALOGUE) {
                if (LanguagePacks.installed(LanguagePackJobs.root(context), pack) != null) locales.add(pack.locale());
            }
        }
        return locales;
    }

    static List<Entry> importedEntries(Context context) {
        List<Entry> imports = new ArrayList<>();
        for (ImportedVoices.Entry entry : ImportedVoices.entries(context)) {
            imports.add(new Entry(entry.id(), entry.name(), "", entry.locale(), false, entry.file(), packFor(entry.locale())));
        }
        sort(imports);
        return imports;
    }

    static Set<Locale> locales(Context context) {
        Set<Locale> locales = new LinkedHashSet<>();
        for (Entry entry : entries(context)) locales.add(entry.locale());
        return locales;
    }

    static Locale optionalVoiceLocale(String id) {
        if (id == null) return null;
        for (LanguagePacks.Pack pack : LanguagePacks.CATALOGUE) {
            if (defaultName(pack.locale()).equals(id)) return pack.locale();
            if (id.startsWith("pack-phonon-" + pack.tag() + "-")) {
                for (String name : pack.names()) if (packVoiceId(pack, name).equals(id)) return pack.locale();
            }
        }
        return null;
    }

    static synchronized void packsChanged(Context context, boolean removal) {
        installed = null;
        if (removal) {
            SharedPreferences prefs = preferences(context);
            String id = prefs.getString(SYSTEM_VOICE, null);
            if (optionalVoiceLocale(id) != null && named(context, id) == null) {
                prefs.edit().remove(SYSTEM_VOICE).remove(SYSTEM_LANGUAGE).apply();
            }
            syncBootSelection(context);
        }
    }

    static Locale defaultLocale(Context context, String id) {
        if (id == null || !id.startsWith(DEFAULT_PREFIX)) return null;
        Locale locale = Locale.forLanguageTag(id.substring(DEFAULT_PREFIX.length()));
        return defaultName(locale).equals(id) && locales(context).contains(locale) ? locale : null;
    }

    static Voice defaultVoice(Locale locale) {
        return new Voice(defaultName(locale), locale, Voice.QUALITY_HIGH, Voice.LATENCY_NORMAL, false, Collections.emptySet());
    }

    static Entry savedSystemVoice(Context context) {
        return named(context, preferences(context).getString(SYSTEM_VOICE, null));
    }

    static synchronized void useForSystem(Context context, Entry voice, Locale currentDefaultLocale) {
        preferences(context).edit().putString(SYSTEM_VOICE, voice.id())
                .putString(SYSTEM_LANGUAGE, currentDefaultLocale.getLanguage()).apply();
        syncBootSelection(context);
    }

    static synchronized void syncBootSelection(Context context) {
        if (!BootStorage.unlocked(context)) return;
        Entry selected = savedSystemVoice(context);
        SharedPreferences.Editor boot = BootStorage.speechPreferences(context).edit();
        if (selected == null) {
            boot.remove(SYSTEM_VOICE).remove(SYSTEM_LANGUAGE).apply();
            return;
        }
        // The boot preferences contain only a stock voice, never an imported identifier.
        Entry available = selected.importFile() == null && selected.pack() == null ? selected
                : stockPreferred(context, selected.language(), selected.locale().getCountry());
        boot.putString(SYSTEM_VOICE, available.id())
                .putString(SYSTEM_LANGUAGE, preferences(context).getString(SYSTEM_LANGUAGE, "")).apply();
    }

    static Entry forRequest(Context context, String id, String lang, String country) {
        Entry explicit = named(context, id);
        if (explicit != null) return explicit;
        Locale alias = defaultLocale(context, id);
        Locale optional = optionalVoiceLocale(id);
        if (optional != null && alias == null) return stockPreferred(context, optional.getLanguage(), optional.getCountry());
        Entry fallback = alias == null ? preferred(context, lang, country)
                : preferred(context, alias.getLanguage(), alias.getCountry());
        Entry selected = savedSystemVoice(context);
        String requested = fallback.language();
        // Android clients cache the default ID. Resolve it at synthesis time, not when they bind.
        if (selected != null && (requested.equals(selected.language())
                || requested.equals(preferences(context).getString(SYSTEM_LANGUAGE, "")))) return selected;
        return fallback;
    }

    private static SharedPreferences preferences(Context context) {
        if (!BootStorage.unlocked(context)) return BootStorage.speechPreferences(context);
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static String readText(InputStream stream) throws IOException {
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int count;
        while ((count = stream.read(buffer)) != -1) {
            if (result.size() + count > 128 * 1024) throw new IOException("Bundled JSON is too large");
            result.write(buffer, 0, count);
        }
        return result.toString(StandardCharsets.UTF_8.name());
    }
}
