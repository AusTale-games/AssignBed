package games.austale.assignbed.util;

import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.entity.entities.Player;

public final class MessageUtil {

    private MessageUtil() {
    }

    public static void send(Player player, String text) {
        if (player == null || text == null) {
            return;
        }
        player.sendMessage(Message.raw(text));
    }

    public static void send(CommandContext context, String text) {
        if (context == null || text == null) {
            return;
        }
        context.sendMessage(Message.raw(text));
    }
}
