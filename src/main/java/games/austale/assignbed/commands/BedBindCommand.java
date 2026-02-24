package games.austale.assignbed.commands;

import com.hypixel.hytale.protocol.GameMode;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase;
import com.hypixel.hytale.server.core.entity.entities.Player;
import games.austale.assignbed.service.BedAssignService;
import games.austale.assignbed.util.CommandArgs;
import games.austale.assignbed.util.CommandContextUtil;
import games.austale.assignbed.util.MessageUtil;

import javax.annotation.Nonnull;
import java.util.List;

public class BedBindCommand extends CommandBase {

    private static final String PREFIX = "[AssignBed] ";
    private final BedAssignService service;

    public BedBindCommand(BedAssignService service) {
        super("bedbind", "Assign a bed to another player so they can use it natively.");
        this.setPermissionGroup(GameMode.Adventure);
        this.setAllowsExtraArguments(true);
        this.service = service;
    }

    @Override
    protected void executeSync(@Nonnull CommandContext context) {
        List<String> args = CommandArgs.resolve(context, "bedbind");
        if (args.isEmpty()) {
            MessageUtil.send(context, PREFIX + "Usage: /bedbind <player> | /bedbind accept | /bedbind decline");
            return;
        }

        String action = args.get(0);
        if (equalsIgnoreCase(action, "accept")) {
            Player player = CommandContextUtil.resolvePlayer(context);
            if (player == null) {
                MessageUtil.send(context, PREFIX + "Only players can accept requests.");
                return;
            }
            service.accept(player);
            return;
        }

        if (equalsIgnoreCase(action, "decline") || equalsIgnoreCase(action, "deny")) {
            Player player = CommandContextUtil.resolvePlayer(context);
            if (player == null) {
                MessageUtil.send(context, PREFIX + "Only players can decline requests.");
                return;
            }
            service.decline(player);
            return;
        }

        Player owner = CommandContextUtil.resolvePlayer(context);
        if (owner == null) {
            MessageUtil.send(context, PREFIX + "Only players can send requests.");
            return;
        }

        String targetName = String.join(" ", args);
        service.offerBinding(owner, targetName);
    }

    private boolean equalsIgnoreCase(String value, String expected) {
        return value != null && value.equalsIgnoreCase(expected);
    }
}
