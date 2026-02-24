package games.austale.assignbed.util;

import com.hypixel.hytale.server.core.plugin.JavaPlugin;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public final class DataPaths {

    private DataPaths() {
    }

    public static Path resolveDataPath(JavaPlugin plugin) {
        Path baseDir = extractPath(plugin, "getDataDirectory");
        if (baseDir == null) {
            baseDir = extractPath(plugin, "getDataFolder");
        }
        if (baseDir == null) {
            baseDir = extractPath(plugin, "getDataPath");
        }
        if (baseDir == null) {
            baseDir = Paths.get(".");
        }
        Path serverRoot = resolveServerRoot(baseDir);
        Path configDir = serverRoot.resolve("config").resolve("AssignBed");
        return ensureDirectory(configDir);
    }

    private static Path resolveServerRoot(Path dataDir) {
        if (dataDir == null) {
            return Paths.get(".");
        }
        Path current = dataDir.toAbsolutePath().normalize();
        while (current != null) {
            Path name = current.getFileName();
            if (name != null && name.toString().equalsIgnoreCase("mods")) {
                Path parent = current.getParent();
                return parent == null ? current : parent;
            }
            current = current.getParent();
        }
        return dataDir.toAbsolutePath().normalize();
    }

    private static Path extractPath(JavaPlugin plugin, String methodName) {
        Object result = ReflectionUtil.tryInvoke(plugin, methodName);
        if (result instanceof Path path) {
            return path;
        }
        if (result instanceof File file) {
            return file.toPath();
        }
        return null;
    }

    private static Path ensureDirectory(Path path) {
        try {
            Files.createDirectories(path);
        } catch (Exception ignored) {
            // API PLACEHOLDER - replace with proper logger when available.
        }
        return path;
    }
}
