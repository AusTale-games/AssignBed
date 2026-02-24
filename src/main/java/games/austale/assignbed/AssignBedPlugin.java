package games.austale.assignbed;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.pages.PageManager;
import com.hypixel.hytale.server.core.event.events.ecs.BreakBlockEvent;
import com.hypixel.hytale.server.core.event.events.ecs.UseBlockEvent;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import games.austale.assignbed.commands.BedBindCommand;
import games.austale.assignbed.model.BedLocation;
import games.austale.assignbed.service.BedAssignService;
import games.austale.assignbed.storage.AssignmentStorage;
import games.austale.assignbed.ui.AssignBedBlackboxPage;
import games.austale.assignbed.util.LocationUtil;
import games.austale.assignbed.util.PlayerLookup;

import javax.annotation.Nonnull;
import java.util.Locale;
import java.util.UUID;

public class AssignBedPlugin extends JavaPlugin {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();
    private AssignBedConfig config;
    private BedAssignService assignService;

    public AssignBedPlugin(@Nonnull JavaPluginInit init) {
        super(init);
        LOGGER.atInfo().log("AssignBed loaded.");
    }

    @Override
    protected void setup() {
        config = AssignBedConfig.load(this);
        AssignmentStorage storage = new AssignmentStorage(this);
        assignService = new BedAssignService(config, storage);

        this.getCommandRegistry().registerCommand(new BedBindCommand(assignService));
        this.getEntityStoreRegistry().registerSystem(new BedUseEventSystem(assignService));
        this.getEntityStoreRegistry().registerSystem(new BedBreakEventSystem(assignService));
    }

    @Override
    protected void start() {
        LOGGER.atInfo().log("AssignBed enabled.");
    }

    @Override
    public void shutdown() {
        if (assignService != null) {
            assignService.shutdown();
        }
    }

    /**
     * Intercepts UseBlockEvent.Pre for bed blocks.
     * If the player is already assigned to this bed, the event is NOT cancelled
     * and the native Hytale bed UI handles it. Otherwise, cancel and show our custom UI.
     */
    private static final class BedUseEventSystem extends EntityEventSystem<EntityStore, UseBlockEvent.Pre> {

        private final BedAssignService assignService;

        private BedUseEventSystem(BedAssignService assignService) {
            super(UseBlockEvent.Pre.class);
            this.assignService = assignService;
        }

        @Override
        public Query<EntityStore> getQuery() {
            return Query.any();
        }

        @Override
        public void handle(int index, @Nonnull ArchetypeChunk<EntityStore> chunk, @Nonnull Store<EntityStore> store,
                           @Nonnull CommandBuffer<EntityStore> commandBuffer, @Nonnull UseBlockEvent.Pre event) {
            if (event.isCancelled()) {
                return;
            }
            if (!isBed(event.getBlockType())) {
                return;
            }
            InteractionType interactionType = event.getInteractionType();
            if (interactionType == null
                    || (interactionType != InteractionType.Secondary
                    && interactionType != InteractionType.Use)) {
                return;
            }

            Player player = resolvePlayer(store, event.getContext());
            if (player == null) {
                return;
            }
            BedAssignService service = assignService;
            if (service == null || !service.isWorldEnabled(player)) {
                return;
            }

            String worldId = PlayerLookup.resolveWorldId(player);
            BedLocation bedLocation = LocationUtil.fromObject(event.getTargetBlock(), worldId);
            UUID playerId = PlayerLookup.resolvePlayerId(player);

            if (playerId != null && service.isAssigned(playerId, bedLocation)) {
                return;
            }

            service.recordBedInteraction(player, bedLocation);
            event.setCancelled(true);
            openBlackboxUi(player, service);
        }

        private static void openBlackboxUi(Player player, @Nonnull BedAssignService service) {
            if (player == null) {
                return;
            }
            PageManager pageManager = player.getPageManager();
            if (pageManager == null) {
                return;
            }
            PlayerRef playerRef = player.getPlayerRef();
            if (playerRef == null) {
                return;
            }
            Ref<EntityStore> ref = playerRef.getReference();
            if (ref == null) {
                return;
            }
            pageManager.openCustomPage(
                    ref,
                    ref.getStore(),
                    new AssignBedBlackboxPage(playerRef, service));
        }

        private static boolean isBed(BlockType blockType) {
            if (blockType == null) {
                return false;
            }
            if (blockType.getBeds() != null) {
                return true;
            }
            String id = blockType.getId();
            if (id != null && id.toLowerCase(Locale.ROOT).contains("bed")) {
                return true;
            }
            String group = blockType.getGroup();
            return group != null && group.toLowerCase(Locale.ROOT).contains("bed");
        }

        private static Player resolvePlayer(Store<EntityStore> store, InteractionContext context) {
            Ref<EntityStore> ref = context.getEntity();
            return store.getComponent(ref, Player.getComponentType());
        }
    }

    /**
     * Listens for BreakBlockEvent on bed blocks and clears any assignment at that location.
     */
    private static final class BedBreakEventSystem extends EntityEventSystem<EntityStore, BreakBlockEvent> {

        private final BedAssignService assignService;

        private BedBreakEventSystem(BedAssignService assignService) {
            super(BreakBlockEvent.class);
            this.assignService = assignService;
        }

        @Override
        public Query<EntityStore> getQuery() {
            return Query.any();
        }

        @Override
        public void handle(int index, @Nonnull ArchetypeChunk<EntityStore> chunk, @Nonnull Store<EntityStore> store,
                           @Nonnull CommandBuffer<EntityStore> commandBuffer, @Nonnull BreakBlockEvent event) {
            if (!isBed(event.getBlockType())) {
                return;
            }
            Ref<EntityStore> ref = chunk.getReferenceTo(index);
            Player player = store.getComponent(ref, Player.getComponentType());
            String worldId = player != null ? PlayerLookup.resolveWorldId(player) : null;
            BedLocation bedLocation = LocationUtil.fromObject(event.getTargetBlock(), worldId);
            if (bedLocation != null) {
                assignService.unassignByLocation(bedLocation);
            }
        }

        private static boolean isBed(BlockType blockType) {
            if (blockType == null) {
                return false;
            }
            if (blockType.getBeds() != null) {
                return true;
            }
            String id = blockType.getId();
            if (id != null && id.toLowerCase(Locale.ROOT).contains("bed")) {
                return true;
            }
            String group = blockType.getGroup();
            return group != null && group.toLowerCase(Locale.ROOT).contains("bed");
        }
    }
}
