package de.qomen.unsortierer;

import com.google.gson.JsonObject;
import de.qomen.unsortierer.update.UpdateRelease;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class UpdateReleaseTest {
    @TempDir Path temp;
    private Path jar(String id, String version, String minecraft) throws Exception {
        Path file = Files.createTempFile(temp, "mod-", ".jar");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            zip.putNextEntry(new ZipEntry("fabric.mod.json"));
            zip.write(("{\"id\":\"" + id + "\",\"version\":\"" + version
                    + "\",\"depends\":{\"minecraft\":\"" + minecraft + "\"}}").getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return file;
    }
    private String manifest(Path file, String version) throws Exception {
        JsonObject data = new JsonObject();
        data.addProperty("schemaVersion", 1);
        data.addProperty("modId", "unsortierer");
        data.addProperty("minecraft", "26.3");
        data.addProperty("version", version);
        data.addProperty("url", "https://github.com/AdminStayContact/unsortierer/releases/download/v" + version + "/mod.jar");
        data.addProperty("sha256", UpdateRelease.hash(file));
        data.addProperty("size", Files.size(file));
        return data.toString();
    }

    @Test
    void verifiesExactBytesIdentityVersionAndMinecraftTarget() throws Exception {
        Path file = jar("unsortierer", "1.2.3", "26.3");
        var release = UpdateRelease.parse(manifest(file, "1.2.3"));
        assertEquals("unsortierer", release.verifyJar(file).get("id").getAsString());
        assertTrue(release.newerThan("1.2.2"));
        assertFalse(release.newerThan("1.2.3"));
        assertFalse(release.newerThan("1.2.4"));
    }

    @Test
    void invalidOrForeignJarIsRejectedEvenWithAMatchingDownloadHash() throws Exception {
        for (String[] values : new String[][]{{"othermod","1.2.3","26.3"},{"unsortierer","1.2.2","26.3"},{"unsortierer","1.2.3","26.4"}}) {
            Path file = jar(values[0], values[1], values[2]);
            var release = UpdateRelease.parse(manifest(file, "1.2.3"));
            assertThrows(java.io.IOException.class, () -> release.verifyJar(file));
        }
    }

    @Test
    void truncatedOrCorruptedDownloadsAreNotAccepted() throws Exception {
        Path file = jar("unsortierer", "1.2.3", "26.3");
        var release = UpdateRelease.parse(manifest(file, "1.2.3"));
        byte[] bytes = Files.readAllBytes(file);
        bytes[bytes.length / 2] ^= 1;
        Files.write(file, bytes);
        assertThrows(java.io.IOException.class, () -> release.verifyJar(file));
        Files.write(file, new byte[4]);
        assertThrows(java.io.IOException.class, () -> release.verifyJar(file));
    }

    @Test
    void onlyHttpsGithubAddressesAndSaneReleaseMetadataAreAccepted() throws Exception {
        Path file = jar("unsortierer", "1.2.3", "26.3");
        String base = manifest(file, "1.2.3");
        for (String url : new String[]{"http://github.com/a.jar", "https://github.com.evil.example/a.jar",
                "https://evil.example/a.jar", "file:///tmp/mod.jar", "https://user:pass@github.com/a.jar",
                "https://github.com:444/a.jar"}) {
            JsonObject data = com.google.gson.JsonParser.parseString(base).getAsJsonObject();
            data.addProperty("url", url);
            assertThrows(IllegalArgumentException.class, () -> UpdateRelease.parse(data.toString()));
        }
        for (String version : new String[]{"../evil", "v1.2.3", "1.2", "1.2.3+anything", "99999999999.0.0"}) {
            assertThrows(IllegalArgumentException.class, () -> UpdateRelease.compare(version, "1.2.3"));
        }
        assertTrue(UpdateRelease.compare("1.2.10", "1.2.9") > 0);
    }
}
