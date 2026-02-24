package games.austale.assignbed.util;

import games.austale.assignbed.model.BedLocation;

public final class LocationUtil {

    private LocationUtil() {
    }

    public static BedLocation fromObject(Object location, String fallbackWorldId) {
        if (location == null) {
            return null;
        }
        if (location instanceof BedLocation bedLocation) {
            return bedLocation;
        }
        Object position = ReflectionUtil.tryInvoke(location, "getPosition");
        if (position != null && position != location) {
            BedLocation nested = fromObject(position, fallbackWorldId);
            if (nested != null) {
                return nested;
            }
        }
        Integer x = resolveInt(location, "getX", "getBlockX", "getPosX");
        Integer y = resolveInt(location, "getY", "getBlockY", "getPosY");
        Integer z = resolveInt(location, "getZ", "getBlockZ", "getPosZ");
        if (x == null || y == null || z == null) {
            return null;
        }
        String worldId = resolveWorldId(location, fallbackWorldId);
        return new BedLocation(worldId, x, y, z);
    }

    private static Integer resolveInt(Object source, String... methodNames) {
        for (String methodName : methodNames) {
            Object result = ReflectionUtil.tryInvoke(source, methodName);
            if (result instanceof Number number) {
                return number.intValue();
            }
        }
        return null;
    }

    private static String resolveWorldId(Object location, String fallbackWorldId) {
        Object result = ReflectionUtil.tryInvoke(location, "getWorldId");
        if (result != null) {
            return result.toString();
        }
        result = ReflectionUtil.tryInvoke(location, "getWorldUuid");
        if (result != null) {
            return result.toString();
        }
        result = ReflectionUtil.tryInvoke(location, "getWorldName");
        if (result != null) {
            return result.toString();
        }
        result = ReflectionUtil.tryInvoke(location, "getWorld");
        if (result != null) {
            return resolveWorldIdFromWorld(result, fallbackWorldId);
        }
        return fallbackWorldId != null ? fallbackWorldId : "unknown";
    }

    private static String resolveWorldIdFromWorld(Object world, String fallbackWorldId) {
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
        return fallbackWorldId != null ? fallbackWorldId : world.toString();
    }
}
