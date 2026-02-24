package games.austale.assignbed.util;

import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;

import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.UUID;

public final class PlayerLookup {

    private PlayerLookup() {
    }

    public static Player findOnlinePlayerByName(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String needle = name.toLowerCase(Locale.ROOT);
        for (World world : Universe.get().getWorlds().values()) {
            for (Object entry : resolvePlayers(world)) {
                if (entry instanceof Player player) {
                    String candidate = resolvePlayerName(player);
                    if (candidate != null && candidate.toLowerCase(Locale.ROOT).equals(needle)) {
                        return player;
                    }
                }
            }
        }
        return null;
    }

    public static Player findOnlinePlayerById(UUID playerId) {
        if (playerId == null) {
            return null;
        }
        for (World world : Universe.get().getWorlds().values()) {
            for (Object entry : resolvePlayers(world)) {
                if (entry instanceof Player player) {
                    UUID candidate = resolvePlayerId(player);
                    if (playerId.equals(candidate)) {
                        return player;
                    }
                }
            }
        }
        return null;
    }

    private static Iterable<?> resolvePlayers(World world) {
        if (world == null) {
            return Collections.emptyList();
        }
        Object result = ReflectionUtil.tryInvoke(world, "getPlayers");
        if (result instanceof Iterable<?> iterable) {
            return iterable;
        }
        if (result instanceof Object[] array) {
            return Arrays.asList(array);
        }
        result = ReflectionUtil.tryInvoke(world, "getOnlinePlayers");
        if (result instanceof Iterable<?> iterable) {
            return iterable;
        }
        if (result instanceof Object[] array) {
            return Arrays.asList(array);
        }
        return Collections.emptyList();
    }

    public static UUID resolvePlayerId(Player player) {
        if (player == null) {
            return null;
        }
        Object result = ReflectionUtil.tryInvoke(player, "getUuid");
        if (result instanceof UUID uuid) {
            return uuid;
        }
        result = ReflectionUtil.tryInvoke(player, "getUniqueId");
        if (result instanceof UUID uuid) {
            return uuid;
        }
        Object playerRef = ReflectionUtil.tryInvoke(player, "getPlayerRef");
        return resolvePlayerId(playerRef);
    }

    public static UUID resolvePlayerId(Object playerRef) {
        if (playerRef == null) {
            return null;
        }
        Object result = ReflectionUtil.tryInvoke(playerRef, "getUuid");
        if (result instanceof UUID uuid) {
            return uuid;
        }
        result = ReflectionUtil.tryInvoke(playerRef, "getUniqueId");
        if (result instanceof UUID uuid) {
            return uuid;
        }
        return null;
    }

    public static String resolvePlayerName(Player player) {
        if (player == null) {
            return null;
        }
        Object result = ReflectionUtil.tryInvoke(player, "getDisplayName");
        if (result != null) {
            return result.toString();
        }
        result = ReflectionUtil.tryInvoke(player, "getName");
        if (result != null) {
            return result.toString();
        }
        result = ReflectionUtil.tryInvoke(player, "getUsername");
        if (result != null) {
            return result.toString();
        }
        result = ReflectionUtil.tryInvoke(player, "getPlayerName");
        if (result != null) {
            return result.toString();
        }
        return player.toString();
    }

    public static String resolveWorldId(Player player) {
        Object world = player == null ? null : ReflectionUtil.tryInvoke(player, "getWorld");
        if (world == null) {
            return "unknown";
        }
        Object result = ReflectionUtil.tryInvoke(world, "getId");
        if (result != null) {
            return result.toString();
        }
        result = ReflectionUtil.tryInvoke(world, "getUuid");
        if (result != null) {
            return result.toString();
        }
        result = ReflectionUtil.tryInvoke(world, "getName");
        if (result != null) {
            return result.toString();
        }
        result = ReflectionUtil.tryInvoke(world, "getWorldId");
        if (result != null) {
            return result.toString();
        }
        return world.toString();
    }
}
