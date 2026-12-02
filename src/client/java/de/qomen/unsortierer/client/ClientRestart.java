package de.qomen.unsortierer.client;

import de.qomen.unsortierer.update.ReconnectTicket;
import de.qomen.unsortierer.update.RestartCommand;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.impl.launch.FabricLauncherBase;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

final class ClientRestart {
    private static Path restartJob;
    private static Object connection;
    private static long restartAt;
    private static boolean reconnectChecked;
    private ClientRestart() { }
    static RestartCommand capture() throws Exception {
        var loader = FabricLoader.getInstance();
        if (loader.isDevelopmentEnvironment()) throw new IOException("Entwicklungsstart");
        if ("1".equals(System.getenv("INSIDE_MODRINTH_SANDBOX"))) {
            throw new IOException("Geschützter Modrinth-Start benötigt den Launcher");
        }
        String launch = System.getProperty("sun.java.command", "");
        if (!launch.startsWith("net.fabricmc.loader.") && !launch.startsWith("com.modrinth.theseus.MinecraftLaunch")) {
            throw new IOException("Dieser Launcher benötigt einen manuellen Neustart");
        }
        Path cwd = Path.of(System.getProperty("user.dir")).toRealPath();
        Path javaExecutable = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT).contains("win") ? "javaw.exe" : "java");
        var paths = new ArrayList<>(FabricLauncherBase.getLauncher().getClassPath());
        paths.add(Path.of(FabricLoader.class.getProtectionDomain().getCodeSource().getLocation().toURI()));
        var oldModPaths = loader.getModContainer("unsortierer").orElseThrow().getOrigin().getPaths().stream()
                .map(p -> p.toAbsolutePath().normalize()).toList();
        paths.removeIf(p -> oldModPaths.contains(p.toAbsolutePath().normalize()));
        String classPath = java.util.Arrays.stream(System.getProperty("java.class.path").split(java.io.File.pathSeparator))
                .filter(p -> !oldModPaths.contains(cwd.resolve(p).toAbsolutePath().normalize()))
                .collect(java.util.stream.Collectors.joining(java.io.File.pathSeparator));
        RestartCommand command = RestartCommand.fabric(javaExecutable, cwd, ManagementFactory.getRuntimeMXBean().getInputArguments(),
                classPath, paths, loader.getLaunchArguments(false));
        if (System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT).contains("win")
                && command.command().stream().mapToLong(s -> s.length() + 3L
                        + s.chars().filter(c -> c == '\\' || c == '"').count()).sum() > 30_000) {
            throw new IOException("Dieser Windows-Start benötigt eine Launcher-Argumentdatei");
        }
        return command;
    }
    static void arm(Minecraft client, Path job, Object originalConnection) {
        if (client.getConnection() != originalConnection) {
            message(client, "Update bereit. Die Verbindung wurde gewechselt; bitte Minecraft selbst neu starten.");
            return;
        }
        restartJob = job;
        connection = originalConnection;
        restartAt = ClientPranks.now() + 5000;
        message(client, "Update bereit. Minecraft startet in 5 Sekunden neu und verbindet sich wieder mit diesem Server.");
    }
    static void tick(Minecraft client) {
        if (restartJob != null) {
            if (client.getConnection() != connection) {
                restartJob = null;
                message(client, "Automatischer Neustart abgesagt, weil die Verbindung gewechselt wurde. Update wird beim Beenden installiert.");
            } else if (ClientPranks.now() >= restartAt) {
                Path job = restartJob;
                restartJob = null;
                try {
                    Files.writeString(Path.of(job + ".restart"), "restart");
                    client.disconnectWithSavingScreen();
                    client.stop();
                } catch (Exception failure) {
                    try { Files.deleteIfExists(Path.of(job + ".restart")); } catch (IOException ignored) { }
                    message(client, "Neustart konnte nicht vorbereitet werden. Bitte Minecraft selbst neu starten.");
                }
            }
        }
        if (reconnectChecked || !client.isGameLoadFinished() || client.gui.overlay() != null
                || !(client.gui.screen() instanceof TitleScreen)) return;
        reconnectChecked = true;
        try {
            var loader = FabricLoader.getInstance();
            String version = loader.getModContainer("unsortierer").orElseThrow().getMetadata().getVersion().getFriendlyString();
            var ticket = ReconnectTicket.consume(loader.getGameDir(), version, System.currentTimeMillis());
            if (ticket.isEmpty() || !ServerAddress.isValidAddress(ticket.get().address())) return;
            ServerList saved = new ServerList(client);
            saved.load();
            ServerData server = saved.get(ticket.get().address());
            if (server == null) server = new ServerData(ticket.get().name(), ticket.get().address(), ServerData.Type.OTHER);
            ConnectScreen.startConnecting(client.gui.screen(), client, ServerAddress.parseString(server.ip), server, false, null);
        } catch (Exception failure) {
            LoggerFactory.getLogger("unsortierer").warn("Automatische Serververbindung nach Update fehlgeschlagen");
        }
    }
    private static void message(Minecraft client, String text) {
        if (client.player != null) client.player.sendSystemMessage(Component.literal("[Unsortierer] " + text));
    }
}
