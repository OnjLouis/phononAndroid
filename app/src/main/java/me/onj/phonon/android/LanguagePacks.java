package me.onj.phonon.android;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.net.ssl.HttpsURLConnection;

final class LanguagePacks {
    private static final String DOWNLOAD = "https://github.com/OnjLouis/phononNVDA/releases/download/language-packs-v1/";
    private static final long MAX_EXPANDED = 160L * 1024 * 1024;
    private static final String MARKER = ".pack-sha256";
    private static final LinkOption NO_LINKS = LinkOption.NOFOLLOW_LINKS;
    private static final String[] COMMON = {"config.json", "tokenizer.json", "model.safetensors", "default-voice.safetensors",
            "NOTICE.txt", "LICENSE-model.txt", "LICENSE-voices.txt"};

    record Pack(String code, String tag, String sha256, long size, List<String> names) {
        Locale locale() { return Locale.forLanguageTag(tag); }
        String filename() { return "phonon-" + code + ".zip"; }
        String directory() { return code + "-" + sha256; }
        Set<String> members() {
            Set<String> files = new HashSet<>(Arrays.asList(COMMON));
            for (String name : names) files.add("voices/" + name + ".safetensors");
            return files;
        }
    }

    private static Pack pack(String code, String tag, String digest, long size, String... names) {
        return new Pack(code, tag, digest, size, Collections.unmodifiableList(Arrays.asList(names)));
    }

    static final List<Pack> CATALOGUE = Collections.unmodifiableList(Arrays.asList(
        pack("ar", "ar", "ffa63f9eb6c6b9aeefd621bb8b0d2e3daa4c26d27fafeae54f62c798849a2ae2", 105007720, "Asma", "Zainab", "Tala", "Ammar", "Bilal", "Suhaib"),
        pack("fi", "fi-FI", "4e3c27dc9849b5849af4609ab0e31bc3b389d064cfac6c34b45c866ccef754d2", 104755239, "Emmi", "Aino", "Sami", "Petri", "Juha"),
        pack("hi", "hi-IN", "28e2d464bd29b8da21355158048a3c16186f3f40de78b5a0cc1af94f71dcc76d", 105004256, "Neha", "Priya", "Shreya", "Siddharth", "Aditya", "Rahul"),
        pack("it", "it-IT", "71f14e2eef76833c97525aa16ccf06afe7dd541e507aeb126d42768bbcd79336", 104829570, "Giulia", "Martina", "Francesca", "Luca", "Matteo", "Corrado"),
        pack("ja", "ja-JP", "df8744099cdb01569e80cb9bf37afe557b934ca4ee10ca7f5d66e6443701f7d2", 104985227, "Yui", "Rina", "Haruka", "Kenji", "Takumi", "Haruto"),
        pack("ko", "ko-KR", "11c3a4e13e67b3e6bb0a79849d54421eee3ebb4aa48295443b7663c34180dd0f", 104990532, "Yerin", "Mijin", "Hyesun", "Hyunwoo", "Jinwoo", "Kyungmin"),
        pack("nl", "nl-NL", "bf954884f1149aa8a9834a888be7834e9a4a5f066b350fcedf7cf920abb46fe7", 104916131, "Ingrid", "Eva", "Annemiek", "Thijs", "Rutger", "Maarten"),
        pack("no", "nb-NO", "f4c4f50003ce893b8a3e6bcb2d226d9e5424bbdbd063873927fd897c74288940", 104745431, "Hanne", "Marte", "Eirik", "Morten", "Kjetil"),
        pack("pl", "pl-PL", "6c9638c57c7ffd0a27f4bbf9b4882170c95eddab205ba038933aea9b5255ba83", 104999166, "Karolina", "Marta", "Natalia", "Pawe\u0142", "\u0141ukasz", "Micha\u0142"),
        pack("sv", "sv-SE", "e8b6f8cc672672e957573a95bffe0a0cacf673aa83dbe083c8ed5da28fdf3cd7", 104998197, "Mattias", "Gustav", "Fredrik", "Lovisa", "Maja", "Saga")
    ));

    static Path installed(Path root, Pack item) {
        if (!Files.isDirectory(root, NO_LINKS)) return null;
        Path pack = root.resolve(item.directory());
        Path marker = pack.resolve(MARKER);
        if (!Files.isDirectory(pack, NO_LINKS) || !Files.isDirectory(pack.resolve("voices"), NO_LINKS)
                || !Files.isRegularFile(marker, NO_LINKS)) return null;
        try (InputStream input = Files.newInputStream(marker, NO_LINKS)) {
            byte[] expected = item.sha256().getBytes(StandardCharsets.US_ASCII);
            if (Files.size(marker) != expected.length) return null;
            for (byte b : expected) if (input.read() != (b & 255)) return null;
            if (input.read() != -1) return null;
            for (String name : item.members()) if (!Files.isRegularFile(pack.resolve(name), NO_LINKS)) return null;
            return pack;
        } catch (IOException invalid) { return null; }
    }

    static void download(Path root, Pack item, BooleanSupplier cancelled, LongConsumer progress) throws IOException {
        if (installed(root, item) != null) return;
        URL url = new URL(DOWNLOAD + item.filename());
        for (int redirect = 0; redirect < 4; redirect++) {
            checkCancelled(cancelled);
            if (!"https".equals(url.getProtocol()) || url.getUserInfo() != null || url.getPort() != -1
                    || !(url.getHost().equals("github.com") || url.getHost().equals("release-assets.githubusercontent.com")
                        || url.getHost().equals("objects.githubusercontent.com"))) {
                throw new IOException("Unexpected language download server.");
            }
            HttpsURLConnection connection = (HttpsURLConnection) url.openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(15_000);
            connection.setReadTimeout(15_000);
            connection.setRequestProperty("User-Agent", "Phonon Android language packs");
            try {
                int status = connection.getResponseCode();
                if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                    String location = connection.getHeaderField("Location");
                    if (location == null) throw new IOException("Invalid download redirect.");
                    url = new URL(url, location);
                    continue;
                }
                if (status != 200) throw new IOException("The download server returned HTTP " + status + ".");
                try (InputStream input = connection.getInputStream()) { install(root, item, input, cancelled, progress); }
                return;
            } finally { connection.disconnect(); }
        }
        throw new IOException("Too many download redirects.");
    }

    static Path install(Path root, Pack item, InputStream input, BooleanSupplier cancelled, LongConsumer progress) throws IOException {
        Files.createDirectories(root);
        if (!Files.isDirectory(root, NO_LINKS)) throw new IOException("The language folder is unavailable.");
        Path already = installed(root, item);
        if (already != null) return already;
        if (root.toFile().getUsableSpace() < item.size() + MAX_EXPANDED) throw new IOException("Not enough free storage.");
        Path target = root.resolve(item.directory());
        if (Files.exists(target, NO_LINKS)) throw new IOException("Remove the damaged language pack before retrying.");
        Path stage = Files.createTempDirectory(root, ".incoming-");
        try {
            byte[] buffer = new byte[128 * 1024];
            Path zip = stage.resolve("model.zip.part");
            MessageDigest hash = sha256();
            long bytes = 0;
            try (OutputStream output = Files.newOutputStream(zip, StandardOpenOption.CREATE_NEW)) {
                while (true) {
                    checkCancelled(cancelled);
                    int count = input.read(buffer);
                    if (count == -1) break;
                    bytes += count;
                    if (bytes > item.size()) throw new IOException("The download exceeded its expected size.");
                    output.write(buffer, 0, count);
                    hash.update(buffer, 0, count);
                    progress.accept(bytes);
                }
            }
            if (bytes != item.size() || !item.sha256().equals(hex(hash.digest()))) {
                throw new IOException("The download failed verification.");
            }
            Path files = Files.createDirectory(stage.resolve("files"));
            Files.createDirectory(files.resolve("voices"));
            Set<String> remaining = item.members();
            long expanded = 0;
            try (ZipInputStream archive = new ZipInputStream(new BufferedInputStream(Files.newInputStream(zip)))) {
                for (ZipEntry entry; (entry = archive.getNextEntry()) != null;) {
                    checkCancelled(cancelled);
                    if (entry.isDirectory() || !remaining.remove(entry.getName())) throw new IOException("Unexpected files in this pack.");
                    long written = 0;
                    try (OutputStream output = Files.newOutputStream(files.resolve(entry.getName()), StandardOpenOption.CREATE_NEW)) {
                        for (int count; (count = archive.read(buffer)) != -1;) {
                            checkCancelled(cancelled);
                            expanded += count;
                            written += count;
                            if (expanded > MAX_EXPANDED) throw new IOException("The language pack is too large.");
                            output.write(buffer, 0, count);
                        }
                    }
                    if (written == 0) throw new IOException("The language pack contains empty files.");
                }
            }
            if (!remaining.isEmpty()) throw new IOException("Language pack files are missing.");
            checkCancelled(cancelled);
            Files.write(files.resolve(MARKER), item.sha256().getBytes(StandardCharsets.US_ASCII), StandardOpenOption.CREATE_NEW);
            Files.move(files, target, StandardCopyOption.ATOMIC_MOVE);
            return target;
        } finally { clearStage(stage); }
    }

    static boolean hasFiles(Path root, Pack item) {
        return Files.isDirectory(root, NO_LINKS) && (Files.isDirectory(root.resolve(item.directory()), NO_LINKS)
                || Files.isDirectory(retired(root, item), NO_LINKS));
    }

    static void remove(Path root, Pack item) throws IOException {
        if (!Files.isDirectory(root, NO_LINKS)) throw new IOException("The language folder is unavailable.");
        Path retired = retired(root, item);
        if (!Files.exists(retired, NO_LINKS)) {
            Path target = root.resolve(item.directory());
            checkContents(target, item);
            Files.move(target, retired, StandardCopyOption.ATOMIC_MOVE);
        }
        checkContents(retired, item);
        for (String filename : item.members()) Files.deleteIfExists(retired.resolve(filename));
        Files.deleteIfExists(retired.resolve(MARKER));
        Files.deleteIfExists(retired.resolve("voices"));
        Files.delete(retired);
    }

    private static Path retired(Path root, Pack item) { return root.resolve(".removing-" + item.directory()); }

    private static void checkContents(Path root, Pack item) throws IOException {
        if (!Files.isDirectory(root, NO_LINKS)) throw new IOException("This language pack is not installed.");
        Set<String> known = item.members();
        known.add(MARKER);
        try (var entries = Files.newDirectoryStream(root)) {
            for (Path child : entries) {
                String name = child.getFileName().toString();
                if (name.equals("voices") && Files.isDirectory(child, NO_LINKS)) {
                    try (var voices = Files.newDirectoryStream(child)) {
                        for (Path voice : voices) checkMember(voice, "voices/" + voice.getFileName(), known);
                    }
                } else checkMember(child, name, known);
            }
        }
    }

    private static void checkMember(Path file, String name, Set<String> known) throws IOException {
        if (!known.contains(name) || !Files.isRegularFile(file, NO_LINKS)) throw new IOException("The folder contains unexpected files.");
    }

    private static void clearStage(Path dir) throws IOException {
        if (Files.isDirectory(dir, NO_LINKS)) {
            try (var children = Files.newDirectoryStream(dir)) {
                for (Path child : children) clearStage(child);
            }
        }
        Files.deleteIfExists(dir);
    }

    static void discardInterrupted(Path root) throws IOException {
        if (!Files.isDirectory(root, NO_LINKS)) return;
        try (var entries = Files.newDirectoryStream(root, ".incoming-*")) {
            for (Path entry : entries) clearStage(entry);
        }
    }

    private static void checkCancelled(BooleanSupplier cancelled) throws InterruptedIOException {
        if (cancelled.getAsBoolean()) throw new InterruptedIOException("Cancelled.");
    }

    private static MessageDigest sha256() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException absent) { throw new IllegalStateException(absent); }
    }

    private static String hex(byte[] bytes) {
        StringBuilder result = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            result.append(Character.forDigit((value >> 4) & 15, 16)).append(Character.forDigit(value & 15, 16));
        }
        return result.toString();
    }
}
