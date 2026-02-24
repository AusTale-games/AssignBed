package games.austale.assignbed.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import games.austale.assignbed.model.BedLocation;
import games.austale.assignbed.util.DataPaths;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Persists bed assignments as a simple JSON map of playerId -> BedLocation.
 * When a player is "assigned" to a bed, their UUID is mapped to the bed's location.
 * This allows the plugin to skip interception for assigned players on their bed.
 */
public final class AssignmentStorage {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type MAP_TYPE = new TypeToken<Map<String, BedLocation>>() { }.getType();

    private final Map<UUID, BedLocation> assignments = new ConcurrentHashMap<>();
    private final Path storagePath;

    public AssignmentStorage(JavaPlugin plugin) {
        Path dataPath = DataPaths.resolveDataPath(plugin);
        this.storagePath = dataPath.resolve("assignments.json");
        load();
    }

    public BedLocation getAssignment(UUID playerId) {
        if (playerId == null) {
            return null;
        }
        return assignments.get(playerId);
    }

    public boolean isAssigned(UUID playerId, BedLocation bedLocation) {
        if (playerId == null || bedLocation == null) {
            return false;
        }
        BedLocation assigned = assignments.get(playerId);
        return assigned != null && assigned.matches(bedLocation);
    }

    public void assign(UUID playerId, BedLocation bedLocation) {
        if (playerId == null || bedLocation == null) {
            return;
        }
        assignments.put(playerId, bedLocation);
        save();
    }

    public void unassign(UUID playerId) {
        if (playerId == null) {
            return;
        }
        if (assignments.remove(playerId) != null) {
            save();
        }
    }

    public boolean unassignByLocation(BedLocation bedLocation) {
        if (bedLocation == null) {
            return false;
        }
        boolean removed = assignments.entrySet().removeIf(
                entry -> entry.getValue() != null && entry.getValue().matches(bedLocation));
        if (removed) {
            save();
        }
        return removed;
    }

    private synchronized void load() {
        if (!Files.exists(storagePath)) {
            return;
        }
        try (BufferedReader reader = Files.newBufferedReader(storagePath)) {
            Map<String, BedLocation> loaded = GSON.fromJson(reader, MAP_TYPE);
            if (loaded == null) {
                return;
            }
            assignments.clear();
            for (Map.Entry<String, BedLocation> entry : loaded.entrySet()) {
                try {
                    UUID id = UUID.fromString(entry.getKey());
                    if (entry.getValue() != null) {
                        assignments.put(id, entry.getValue());
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        } catch (Exception ex) {
            LOGGER.atWarning().withCause(ex).log("Failed to load bed assignments.");
        }
    }

    private synchronized void save() {
        try (BufferedWriter writer = Files.newBufferedWriter(storagePath)) {
            Map<String, BedLocation> serializable = new java.util.LinkedHashMap<>();
            for (Map.Entry<UUID, BedLocation> entry : assignments.entrySet()) {
                serializable.put(entry.getKey().toString(), entry.getValue());
            }
            GSON.toJson(serializable, MAP_TYPE, writer);
        } catch (Exception ex) {
            LOGGER.atWarning().withCause(ex).log("Failed to save bed assignments.");
        }
    }
}
