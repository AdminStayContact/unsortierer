package de.qomen.unsortierer.update;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Sent only through the helper's anonymous pipe; game credentials never go into the job file. */
public record RestartCommand(Path directory, List<String> command) {
    public RestartCommand { command = List.copyOf(command); }
    public static RestartCommand fabric(Path javaExecutable, Path directory, List<String> vmArguments,
                                        String classPath, List<Path> extra, String[] gameArguments) {
        List<String> command = new ArrayList<>();
        command.add(javaExecutable.toString());
        for (String arg : vmArguments) {
            if (!arg.startsWith("-Dmodrinth.internal.") && !arg.startsWith("-Dmodrinth.process.")
                    && !arg.startsWith("-Dmodrinth.profile.")) command.add(arg);
        }
        LinkedHashSet<String> paths = new LinkedHashSet<>();
        for (String part : classPath.split(java.io.File.pathSeparator)) {
            if (!part.isBlank()) paths.add(directory.resolve(part).normalize().toString());
        }
        for (Path path : extra) paths.add(path.toAbsolutePath().normalize().toString());
        command.add("-cp");
        command.add(String.join(java.io.File.pathSeparator, paths));
        // Bypass launchers' one-shot IPC wrappers, using the same Fabric game and libraries.
        command.add("net.fabricmc.loader.impl.launch.knot.KnotClient");
        for (int i = 0; i < gameArguments.length; i++) {
            String arg = gameArguments[i];
            if (arg.equals("--quickPlayMultiplayer") || arg.equals("--quickPlaySingleplayer")
                    || arg.equals("--quickPlayRealms") || arg.equals("--server") || arg.equals("--port")) {
                if (i + 1 < gameArguments.length) i++;
            } else if (!arg.startsWith("--quickPlayMultiplayer=") && !arg.startsWith("--quickPlaySingleplayer=")
                    && !arg.startsWith("--quickPlayRealms=")) command.add(arg);
        }
        return new RestartCommand(directory, command);
    }
    public void writeTo(OutputStream output) throws IOException {
        if (command.isEmpty() || command.size() > 4096) throw new IOException("Ungültige Neustartdaten");
        DataOutputStream data = new DataOutputStream(output);
        data.writeInt(0x554E5352);
        data.writeUTF(directory.toString());
        data.writeInt(command.size());
        for (String arg : command) data.writeUTF(arg);
        data.flush();
    }
    @Override public String toString() { return "RestartCommand[arguments redacted]"; }
}
