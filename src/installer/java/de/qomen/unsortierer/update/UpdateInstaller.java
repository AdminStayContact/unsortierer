package de.qomen.unsortierer.update;

import java.io.IOException;
import java.io.DataInputStream;
import java.io.InputStream;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Properties;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Separate, dependency-free process. It waits for Minecraft to exit before touching its JAR. */
public final class UpdateInstaller {
    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Ein Update-Auftrag wird benötigt");
        Path job = Path.of(args[0]).toAbsolutePath().normalize();
        Properties data = read(job);
        validate(job, data);
        LaunchPlan restart = Boolean.parseBoolean(data.getProperty("restart", "false")) ? readLaunch(System.in) : null;
        Files.writeString(Path.of(job + ".ready"), "ready");
        long pid = Long.parseLong(data.getProperty("pid"));
        long started = Long.parseLong(data.getProperty("processStarted"));
        if (pid == ProcessHandle.current().pid()) throw new IOException("Ungültiger Minecraft-Prozess");
        var process = ProcessHandle.of(pid);
        if (process.isPresent() && process.get().isAlive()
                && process.get().info().startInstant().map(t -> t.toEpochMilli() == started).orElse(true)) {
            process.get().onExit().get(7, TimeUnit.DAYS);
        }
        // Let the launcher and Windows finish closing file handles.
        Thread.sleep(800);
        install(job);
        Files.writeString(Path.of(job + ".done"), "Update installiert");
        if (restart != null && Files.isRegularFile(Path.of(job + ".restart"))
                && !Files.isSymbolicLink(Path.of(job + ".restart"))
                && Files.readString(Path.of(job + ".restart")).equals("restart")) {
            Path root = Path.of(data.getProperty("gameDir")).toRealPath();
            Path ticket = root.resolve(".unsortierer-updates/reconnect.properties");
            try {
                String address = data.getProperty("serverAddress", "");
                if (!address.isBlank() && address.length() <= 255 && !address.chars().anyMatch(Character::isISOControl)) {
                    Properties reconnect = new Properties();
                    reconnect.setProperty("job", job.getFileName().toString());
                    reconnect.setProperty("version", data.getProperty("newVersion"));
                    reconnect.setProperty("created", Long.toString(System.currentTimeMillis()));
                    reconnect.setProperty("address", address);
                    reconnect.setProperty("name", data.getProperty("serverName", "Server"));
                    try (var output = Files.newOutputStream(ticket)) { reconnect.store(output, "One connection after mod update"); }
                }
                Process game = new ProcessBuilder(restart.command()).directory(restart.directory().toFile())
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
                Files.writeString(Path.of(job + ".launched"), Long.toString(game.pid()));
            } catch (Exception failure) {
                Files.deleteIfExists(ticket);
                Files.writeString(Path.of(job + ".restart-failed"), "Update installiert; Minecraft bitte manuell starten.");
                throw new IOException("Automatischer Minecraft-Neustart fehlgeschlagen");
            }
        }
    }

    public record LaunchPlan(Path directory, List<String> command) {
        @Override public String toString() { return "LaunchPlan[arguments redacted]"; }
    }
    public static LaunchPlan readLaunch(InputStream input) throws Exception {
        DataInputStream data = new DataInputStream(input);
        if (data.readInt() != 0x554E5352) throw new IOException("Ungültige Neustartdaten");
        Path directory = Path.of(data.readUTF()).toRealPath();
        int count = data.readInt();
        if (count < 2 || count > 4096) throw new IOException("Ungültige Neustartargumente");
        List<String> command = new ArrayList<>();
        long length = 0;
        for (int i = 0; i < count; i++) {
            String value = data.readUTF();
            length += value.length();
            if (length > 2_000_000 || value.indexOf(0) >= 0) throw new IOException("Neustartargumente zu groß");
            command.add(value);
        }
        Path executable = Path.of(command.getFirst()).toRealPath();
        Path binaries = Path.of(System.getProperty("java.home"), "bin").toRealPath();
        if (!executable.getParent().equals(binaries)
                || !List.of("java", "java.exe", "javaw.exe").contains(executable.getFileName().toString())) {
            throw new IOException("Neustart benötigt dieselbe Java-Laufzeit");
        }
        return new LaunchPlan(directory, List.copyOf(command));
    }

    public static void install(Path job) throws Exception {
        Properties data = read(job);
        Paths paths = validate(job, data);
        try (FileChannel channel = FileChannel.open(paths.directory().resolve("install.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE); var lock = channel.lock()) {
            // Validate again after obtaining the lock; another update may have won the race.
            paths = validate(job, data);
            Path backup = paths.directory().resolve("backups").resolve(paths.oldJar().getFileName() + "." + UUID.randomUUID() + ".bak");
            Files.createDirectories(backup.getParent());
            move(paths.oldJar(), backup);
            try {
                move(paths.staged(), paths.newJar());
            } catch (Exception failure) {
                if (!Files.exists(paths.oldJar())) move(backup, paths.oldJar());
                throw failure;
            }
        }
    }

    private record Paths(Path directory, Path oldJar, Path staged, Path newJar) { }
    private static Paths validate(Path job, Properties data) throws Exception {
        Path root = Path.of(data.getProperty("gameDir")).toRealPath();
        Path mods = root.resolve("mods").toRealPath();
        Path directory = root.resolve(".unsortierer-updates").toRealPath();
        if (!job.toRealPath().getParent().equals(directory)) throw new IOException("Falscher Update-Ordner");
        Path oldJar = mods.resolve(filename(data.getProperty("oldName"), ".jar"));
        Path staged = directory.resolve(filename(data.getProperty("stagedName"), ".ready"));
        Path newJar = mods.resolve(filename(data.getProperty("newName"), ".jar"));
        if (Files.isSymbolicLink(oldJar) || Files.isSymbolicLink(staged)
                || !oldJar.toRealPath().getParent().equals(mods) || !staged.toRealPath().getParent().equals(directory)) {
            throw new IOException("Unzulässige Update-Pfade");
        }
        if (!newJar.equals(oldJar) && Files.exists(newJar)) throw new IOException("Zieldatei ist bereits vorhanden");
        if (!hash(oldJar).equals(data.getProperty("oldSha256"))
                || !hash(staged).equals(data.getProperty("sha256"))) throw new IOException("Update-Prüfsumme stimmt nicht");
        return new Paths(directory, oldJar, staged, newJar);
    }
    private static String filename(String name, String suffix) throws IOException {
        if (name == null || name.isBlank() || name.length() > 200 || name.startsWith(".")
                || name.contains("/") || name.contains("\\") || !name.endsWith(suffix)) {
            throw new IOException("Ungültiger Update-Dateiname");
        }
        return name;
    }
    private static Properties read(Path job) throws IOException {
        if (Files.size(job) > 32_768) throw new IOException("Update-Auftrag ist zu groß");
        Properties data = new Properties();
        try (var input = Files.newInputStream(job)) { data.load(input); }
        return data;
    }
    private static String hash(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (var input = Files.newInputStream(file)) {
            byte[] bytes = new byte[32 * 1024];
            int count;
            while ((count = input.read(bytes)) != -1) digest.update(bytes, 0, count);
        }
        return HexFormat.of().formatHex(digest.digest());
    }
    private static void move(Path source, Path target) throws IOException {
        try { Files.move(source, target, StandardCopyOption.ATOMIC_MOVE); }
        catch (java.nio.file.AtomicMoveNotSupportedException unavailable) { Files.move(source, target); }
    }
}
