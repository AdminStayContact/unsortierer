package de.qomen.unsortierer.update;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class UpdateDownload {
    private UpdateDownload() { }
    private static HttpURLConnection connect(URI initial) throws IOException {
        URI url = initial;
        for (int redirect = 0; redirect < 6; redirect++) {
            UpdateRelease.requireTrustedUrl(url);
            HttpURLConnection connection = (HttpURLConnection) url.toURL().openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(15_000);
            connection.setRequestProperty("User-Agent", "Unsortierer-Fabric-Updater");
            connection.setRequestProperty("Cache-Control", "no-cache");
            int code = connection.getResponseCode();
            if (code == 200) return connection;
            if (code >= 300 && code <= 399) {
                String location = connection.getHeaderField("Location");
                connection.disconnect();
                if (location == null) throw new IOException("Update-Weiterleitung ohne Ziel");
                url = url.resolve(location);
            } else {
                connection.disconnect();
                throw new IOException("Update-Server antwortet mit HTTP " + code);
            }
        }
        throw new IOException("Zu viele Weiterleitungen");
    }
    public static UpdateRelease latest() throws IOException {
        HttpURLConnection connection = connect(UpdateRelease.CHANNEL);
        try (InputStream input = connection.getInputStream()) {
            byte[] json = input.readNBytes(65_537);
            if (json.length > 65_536) throw new IOException("Update-Metadaten zu groß");
            return UpdateRelease.parse(new String(json, StandardCharsets.UTF_8));
        } finally { connection.disconnect(); }
    }
    public static void download(UpdateRelease release, Path target) throws IOException {
        HttpURLConnection connection = connect(release.url());
        try (InputStream input = connection.getInputStream(); var output = Files.newOutputStream(target)) {
            long total = 0;
            byte[] bytes = new byte[32 * 1024];
            int count;
            while ((count = input.read(bytes)) != -1) {
                total += count;
                if (total > release.size() || total > UpdateRelease.MAX_JAR_BYTES) throw new IOException("Update-Datei ist zu groß");
                output.write(bytes, 0, count);
            }
            if (total != release.size()) throw new IOException("Update wurde nicht vollständig geladen");
        } finally { connection.disconnect(); }
    }
}
