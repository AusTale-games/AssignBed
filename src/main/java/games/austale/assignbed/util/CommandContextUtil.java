package games.austale.assignbed.util;

import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.entity.entities.Player;

public final class CommandContextUtil {

    private CommandContextUtil() {
    }

    public static Player resolvePlayer(CommandContext context) {
        if (context == null) {
            return null;
        }
        Object result = ReflectionUtil.tryInvoke(context, "isPlayer");
        if (result instanceof Boolean && (Boolean) result) {
            Object senderAs = ReflectionUtil.tryInvoke(context, "senderAs", Player.class);
            if (senderAs instanceof Player player) {
                return player;
            }
        }
        result = ReflectionUtil.tryInvoke(context, "getPlayer");
        if (result instanceof Player player) {
            return player;
        }
        result = ReflectionUtil.tryInvoke(context, "getSender");
        if (result instanceof Player player) {
            return player;
        }
        result = ReflectionUtil.tryInvoke(context, "getSource");
        if (result instanceof Player player) {
            return player;
        }
        result = ReflectionUtil.tryInvoke(context, "getCommandSender");
        if (result instanceof Player player) {
            return player;
        }
        return null;
    }
}
