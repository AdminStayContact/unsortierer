package de.qomen.unsortierer.update;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.zip.ZipFile;

/** Fixed-channel update metadata and verification. URLs never come from chat arguments. */
public record UpdateRelease(String version, URI url, String sha256, long size) {
    public static final URI CHANNEL = URI.create("https://raw.githubusercontent.com/AdminStayContact/unsortierer/updates/latest.json");
    public static final long MAX_JAR_BYTES = 16 * 1024 * 1024;
    public static UpdateRelease parse(String json) {
        JsonObject data = JsonParser.parseString(json).getAsJsonObject();
        if (data.get("schemaVersion").getAsInt() != 1
                || !data.get("modId").getAsString().equals("unsortierer")
                || !data.get("minecraft").getAsString().equals("26.3")) {
            throw new IllegalArgumentException("Unpassende Update-Metadaten");
        }
        String version = data.get("version").getAsString();
        versionParts(version);
        URI url = URI.create(data.get("url").getAsString());
        requireTrustedUrl(url);
        String hash = data.get("sha256").getAsString().toLowerCase(java.util.Locale.ROOT);
        long size = data.get("size").getAsLong();
        if (!hash.matches("[a-f0-9]{64}") || size < 1 || size > MAX_JAR_BYTES) {
            throw new IllegalArgumentException("Ungültige Prüfsumme oder Dateigröße");
        }
        return new UpdateRelease(version, url, hash, size);
    }

    public boolean newerThan(String current) { return compare(version, current) > 0; }
    public static int compare(String a, String b) {
        int[] first = versionParts(a), second = versionParts(b);
        for (int i = 0; i < 3; i++) {
            int result = Integer.compare(first[i], second[i]);
            if (result != 0) return result;
        }
        return 0;
    }
    private static int[] versionParts(String value) {
        if (value == null || !value.matches("[0-9]{1,8}\\.[0-9]{1,8}\\.[0-9]{1,8}")) {
            throw new IllegalArgumentException("Ungültige Release-Version");
        }
        String[] parts = value.split("\\.");
        return new int[]{Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2])};
    }
    public static void requireTrustedUrl(URI url) {
        String host = url.getHost();
        if (!"https".equalsIgnoreCase(url.getScheme()) || host == null || url.getUserInfo() != null
                || url.getFragment() != null || (url.getPort() != -1 && url.getPort() != 443)
                || !(host.equals("github.com") || host.equals("api.github.com")
                || host.equals("raw.githubusercontent.com") || host.endsWith(".githubusercontent.com"))) {
            throw new IllegalArgumentException("Keine freigegebene GitHub-Updateadresse");
        }
    }
    public static String hash(Path file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream stream = Files.newInputStream(file)) {
                byte[] buffer = new byte[32 * 1024];
                int count;
                while ((count = stream.read(buffer)) != -1) digest.update(buffer, 0, count);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
    public JsonObject verifyJar(Path file) throws IOException {
        if (Files.size(file) != size || !hash(file).equals(sha256)) throw new IOException("Die Update-Datei ist beschädigt");
        try (ZipFile zip = new ZipFile(file.toFile())) {
            var entry = zip.getEntry("fabric.mod.json");
            if (entry == null || entry.getSize() > 65_536) throw new IOException("Keine gültige Mod-Datei");
            byte[] metadata;
            try (var stream = zip.getInputStream(entry)) { metadata = stream.readNBytes(65_537); }
            if (metadata.length > 65_536) throw new IOException("Mod-Metadaten zu groß");
            JsonObject data = JsonParser.parseString(new String(metadata, StandardCharsets.UTF_8)).getAsJsonObject();
            if (!data.get("id").getAsString().equals("unsortierer")
                    || !data.get("version").getAsString().equals(version)
                    || !data.getAsJsonObject("depends").get("minecraft").getAsString().equals("26.3")) {
                throw new IOException("Das Update ist nicht für diese Mod und Minecraft-Version");
            }
            return data;
        } catch (RuntimeException error) {
            throw new IOException("Die Mod-Metadaten sind ungültig", error);
        }
    }
}
