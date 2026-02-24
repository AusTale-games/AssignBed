package games.austale.assignbed;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.annotations.SerializedName;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import games.austale.assignbed.util.DataPaths;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class AssignBedConfig {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    @SerializedName(value = "request_timeout_seconds", alternate = {"requestTimeoutSeconds"})
    private int requestTimeoutSeconds = 30;

    @SerializedName(value = "restrict_to_worlds", alternate = {"restrictToWorlds"})
    private boolean restrictToWorlds = false;

    @SerializedName(value = "enabled_worlds", alternate = {"enabledWorlds"})
    private List<String> enabledWorlds = new ArrayList<>();

    public int getRequestTimeoutSeconds() {
        return requestTimeoutSeconds;
    }

    public boolean isWorldEnabled(String worldKey) {
        if (!restrictToWorlds) {
            return true;
        }
        if (worldKey == null || enabledWorlds == null) {
            return false;
        }
        for (String allowed : enabledWorlds) {
            if (allowed != null && allowed.equalsIgnoreCase(worldKey)) {
                return true;
            }
        }
        return false;
    }

    public static AssignBedConfig load(JavaPlugin plugin) {
        Path configDir = DataPaths.resolveDataPath(plugin);
        Path configPath = configDir.resolve("config.json");
        if (Files.exists(configPath)) {
            try (BufferedReader reader = Files.newBufferedReader(configPath)) {
                AssignBedConfig config = GSON.fromJson(reader, AssignBedConfig.class);
                if (config != null) {
                    return config;
                }
            } catch (Exception ex) {
                LOGGER.atWarning().withCause(ex).log("Failed to read AssignBed config. Using defaults.");
            }
        }

        AssignBedConfig defaults = new AssignBedConfig();
        defaults.save(configPath);
        return defaults;
    }

    private void save(Path configPath) {
        try (BufferedWriter writer = Files.newBufferedWriter(configPath)) {
            GSON.toJson(this, writer);
        } catch (Exception ex) {
            LOGGER.atWarning().withCause(ex).log("Failed to save AssignBed config.");
        }
    }
}
