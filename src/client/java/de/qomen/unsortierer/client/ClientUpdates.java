package de.qomen.unsortierer.client;

import de.qomen.unsortierer.update.UpdateDownload;
import de.qomen.unsortierer.update.UpdateRelease;
import de.qomen.unsortierer.update.RestartCommand;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

/** Downloads in a worker; a separate helper replaces this mod only after this game process exits. */
public final class ClientUpdates {
    private static final AtomicBoolean BUSY = new AtomicBoolean();
    private static volatile boolean prepared;
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(job -> {
        Thread thread = new Thread(job, "Unsortierer-Update");
        thread.setDaemon(true);
        return thread;
    });
    private ClientUpdates() { }
    public static void request(Minecraft client, boolean allowed, boolean autoRestart) {
        if (!allowed) { message(client, "Automatische Updates sind in deiner lokalen Einstellung ausgeschaltet."); return; }
        if (prepared) { message(client, "Update ist bereit. Minecraft beenden und danach neu starten."); return; }
        if (!BUSY.compareAndSet(false, true)) { message(client, "Eine Update-Prüfung läuft bereits."); return; }
        message(client, "Neue Unsortierer-Version wird auf GitHub geprüft ...");
        Object originalConnection = client.getConnection();
        var server = client.getCurrentServer();
        String serverAddress = server != null && !server.isRealm() ? server.ip : "";
        String serverName = server != null ? server.name : "Server";
        EXECUTOR.execute(() -> {
            Path stage = null;
            boolean helperStarted = false;
            try {
                var mod = FabricLoader.getInstance().getModContainer("unsortierer").orElseThrow();
                String current = mod.getMetadata().getVersion().getFriendlyString();
                UpdateRelease release = UpdateDownload.latest();
                if (!release.newerThan(current)) {
                    message(client, "Du hast bereits die aktuelle Unsortierer-Version " + current + ".");
                    return;
                }
                Path root = FabricLoader.getInstance().getGameDir().toRealPath();
                Path mods = root.resolve("mods").toRealPath();
                var paths = mod.getOrigin().getPaths();
                if (paths.size() != 1 || !Files.isRegularFile(paths.getFirst())) throw new IOException("Updates sind nur für eine installierte Mod-JAR möglich");
                Path oldJar = paths.getFirst().toRealPath();
                if (!oldJar.getParent().equals(mods)) throw new IOException("Die Mod liegt nicht direkt im mods-Ordner");
                Path directory = root.resolve(".unsortierer-updates");
                Files.createDirectories(directory);
                String newName = "unsortierer-" + release.version() + "+26.3.jar";
                if (!oldJar.getFileName().toString().equals(newName) && Files.exists(mods.resolve(newName))) {
                    throw new IOException("Die neue Version liegt bereits im mods-Ordner");
                }
                stage = Files.createTempFile(directory, "update-", ".ready");
                message(client, "Unsortierer " + release.version() + " wird heruntergeladen ...");
                UpdateDownload.download(release, stage);
                var metadata = release.verifyJar(stage);
                for (var dependency : metadata.getAsJsonObject("depends").entrySet()) {
                    String id = dependency.getKey();
                    String installed = switch (id) {
                        case "java" -> Integer.toString(Runtime.version().feature());
                        default -> FabricLoader.getInstance().getModContainer(id).map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse(null);
                    };
                    if (installed == null || !dependency.getValue().isJsonPrimitive()
                            || !VersionPredicate.parse(dependency.getValue().getAsString()).test(Version.parse(installed))) {
                        throw new IOException("Zuerst die Voraussetzung '" + id + "' aktualisieren");
                    }
                }
                Path helper = directory.resolve("installer-" + current + ".jar");
                try (var input = ClientUpdates.class.getResourceAsStream("/assets/unsortierer/update/installer.jar")) {
                    if (input == null) throw new IOException("Update-Helfer fehlt");
                    Files.copy(input, helper, StandardCopyOption.REPLACE_EXISTING);
                }
                Properties job = new Properties();
                job.setProperty("gameDir", root.toString());
                job.setProperty("oldName", oldJar.getFileName().toString());
                job.setProperty("newName", newName);
                job.setProperty("stagedName", stage.getFileName().toString());
                job.setProperty("oldSha256", UpdateRelease.hash(oldJar));
                job.setProperty("sha256", release.sha256());
                job.setProperty("pid", Long.toString(ProcessHandle.current().pid()));
                job.setProperty("processStarted", Long.toString(ProcessHandle.current().info().startInstant().orElseThrow().toEpochMilli()));
                RestartCommand restart = null;
                if (autoRestart) {
                    try { restart = ClientRestart.capture(); }
                    catch (Exception unsupported) { message(client, "Update wird vorbereitet; für diesen Startweg bitte Minecraft selbst neu starten."); }
                }
                if (restart != null) {
                    job.setProperty("restart", "true");
                    job.setProperty("newVersion", release.version());
                    job.setProperty("serverAddress", serverAddress);
                    job.setProperty("serverName", serverName);
                }
                Path jobFile = directory.resolve("job-" + UUID.randomUUID() + ".properties");
                try (var output = Files.newOutputStream(jobFile)) { job.store(output, "Unsortierer update after Minecraft exits"); }
                String javaName = System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT).contains("win") ? "javaw.exe" : "java";
                Path java = Path.of(System.getProperty("java.home"), "bin", javaName);
                if (!Files.isRegularFile(java)) throw new IOException("Passende Java-Laufzeit fehlt");
                Process process = new ProcessBuilder(java.toString(), "-jar", helper.toString(), jobFile.toString())
                        .redirectErrorStream(true).redirectOutput(Path.of(jobFile + ".log").toFile()).start();
                helperStarted = true;
                try (var pipe = process.getOutputStream()) {
                    if (restart != null) restart.writeTo(pipe);
                }
                Path ready = Path.of(jobFile + ".ready");
                for (int attempt = 0; attempt < 100 && !Files.exists(ready) && process.isAlive(); attempt++) Thread.sleep(50);
                if (!Files.exists(ready) || !process.isAlive()) throw new IOException("Update-Helfer konnte nicht starten");
                prepared = true;
                if (restart != null) client.execute(() -> ClientRestart.arm(client, jobFile, originalConnection));
                else message(client, "Update " + release.version() + " geprüft und bereit. Nach dem Beenden von Minecraft wird es automatisch installiert.");
            } catch (Exception error) {
                LoggerFactory.getLogger("unsortierer").warn("Automatisches Update fehlgeschlagen", error);
                message(client, "Update nicht installiert: " + error.getMessage());
            } finally {
                // A running helper owns its staged file; never race it during cleanup.
                if (!helperStarted && stage != null) try { Files.deleteIfExists(stage); } catch (IOException ignored) { }
                BUSY.set(false);
            }
        });
    }
    private static void message(Minecraft client, String text) {
        client.execute(() -> {
            if (client.player != null) client.player.sendSystemMessage(Component.literal("[Unsortierer] " + text));
        });
    }
}
