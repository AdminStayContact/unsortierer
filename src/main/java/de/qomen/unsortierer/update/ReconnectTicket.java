package de.qomen.unsortierer.update;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Properties;

/** One connection attempt after a completed update, never a reconnect loop. */
public record ReconnectTicket(String address, String name) {
    public static Optional<ReconnectTicket> consume(Path root, String version, long now) throws IOException {
        Path directory = root.resolve(".unsortierer-updates");
        Path ticket = directory.resolve("reconnect.properties");
        if (!Files.isRegularFile(ticket) || Files.isSymbolicLink(ticket)) return Optional.empty();
        Properties data = new Properties();
        try {
            if (Files.size(ticket) > 4096) return Optional.empty();
            try (var input = Files.newInputStream(ticket)) { data.load(input); }
            String job = data.getProperty("job", "");
            if (!job.matches("job-[A-Za-z0-9-]+\\.properties") || !Files.isRegularFile(directory.resolve(job + ".done"))
                    || !version.equals(data.getProperty("version"))) return Optional.empty();
            long created = Long.parseLong(data.getProperty("created", "0"));
            if (now < created || now - created > 600_000) return Optional.empty();
            String address = data.getProperty("address", "");
            if (address.isBlank() || address.length() > 255 || address.chars().anyMatch(Character::isWhitespace)
                    || address.chars().anyMatch(Character::isISOControl)) return Optional.empty();
            return Optional.of(new ReconnectTicket(address, data.getProperty("name", "Server")));
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        } finally { Files.deleteIfExists(ticket); }
    }
}
