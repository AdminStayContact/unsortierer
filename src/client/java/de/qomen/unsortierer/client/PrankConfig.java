package de.qomen.unsortierer.client;

import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

final class PrankConfig {
    boolean youtubeOeffnen = true;
    boolean updatesErlaubt = true;
    boolean automatischerNeustart = true;
    static PrankConfig load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("unsortierer.json");
        var gson = new GsonBuilder().setPrettyPrinting().create();
        try {
            if (Files.exists(file)) {
                PrankConfig config = gson.fromJson(Files.readString(file), PrankConfig.class);
                if (config == null) config = new PrankConfig();
                Files.writeString(file, gson.toJson(config) + "\n");
                return config;
            }
            Files.createDirectories(file.getParent());
            PrankConfig config = new PrankConfig();
            Files.writeString(file, gson.toJson(config) + "\n");
            return config;
        } catch (Exception error) {
            LoggerFactory.getLogger("unsortierer").warn("Unsortierer-Einstellungen konnten nicht geladen werden", error);
            PrankConfig config = new PrankConfig();
            config.youtubeOeffnen = false;
            config.automatischerNeustart = false;
            return config;
        }
    }
}
