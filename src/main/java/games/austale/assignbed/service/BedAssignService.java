package games.austale.assignbed.service;

import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.HytaleServer;
import com.hypixel.hytale.server.core.entity.entities.Player;
import games.austale.assignbed.AssignBedConfig;
import games.austale.assignbed.model.BedLocation;
import games.austale.assignbed.model.PendingRequest;
import games.austale.assignbed.storage.AssignmentStorage;
import games.austale.assignbed.util.MessageUtil;
import games.austale.assignbed.util.PlayerLookup;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Vector3i;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.packets.interface_.Page;
import com.hypixel.hytale.server.core.entity.entities.player.pages.PageManager;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.WorldChunk;
import com.hypixel.hytale.server.core.universe.world.meta.state.RespawnBlock;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.builtin.beds.respawn.SetNameRespawnPointPage;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Manages the bed assignment flow. When a player assigns a bed to another player
 * (the guest), the guest is recorded in AssignmentStorage. On their next bed
 * interaction the plugin does not intercept, letting the native bed UI handle it.
 * No custom respawn manipulation — everything goes through Hytale's native flow.
 */
public final class BedAssignService {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();
    private static final String PREFIX = "[AssignBed] ";
    private static final int MIN_TIMEOUT_SECONDS = 5;
    private static final long SELF_ASSIGN_OPEN_DELAY_MS = 250L;

    private final AssignBedConfig config;
    private final AssignmentStorage storage;
    private final Map<UUID, PendingRequest> pendingByGuest = new ConcurrentHashMap<>();
    private final Map<UUID, PendingRequest> pendingByOwner = new ConcurrentHashMap<>();
    private final Map<UUID, BedLocation> lastBedByPlayer = new ConcurrentHashMap<>();

    public BedAssignService(AssignBedConfig config, AssignmentStorage storage) {
        this.config = config != null ? config : new AssignBedConfig();
        this.storage = storage;
    }

    // --- Query methods used by the event system ---

    public boolean isAssigned(UUID playerId, BedLocation bedLocation) {
        return storage.isAssigned(playerId, bedLocation);
    }

    public void unassignByLocation(BedLocation bedLocation) {
        if (bedLocation == null) {
            return;
        }
        storage.unassignByLocation(bedLocation);
    }

    public boolean isWorldEnabled(Player player) {
        if (config == null) {
            return true;
        }
        String worldId = PlayerLookup.resolveWorldId(player);
        return config.isWorldEnabled(worldId);
    }

    public void recordBedInteraction(Player player, BedLocation bedLocation) {
        if (player == null || bedLocation == null || !isWorldEnabled(player)) {
            return;
        }
        UUID playerId = PlayerLookup.resolvePlayerId(player);
        if (playerId != null) {
            lastBedByPlayer.put(playerId, bedLocation);
            LOGGER.atInfo().log("[DEBUG] Recorded bed interaction for %s at %s", playerId, bedLocation.toDisplay());
        }
    }

    // --- Offer / Accept / Decline ---

    public void assignSelf(Player owner) {
        if (owner == null) {
            return;
        }
        if (!ensureWorldEnabled(owner)) {
            return;
        }

        UUID ownerId = PlayerLookup.resolvePlayerId(owner);
        if (ownerId == null) {
            MessageUtil.send(owner, PREFIX + "Could not identify you.");
            return;
        }

        BedLocation bedLocation = lastBedByPlayer.get(ownerId);
        if (bedLocation == null) {
            MessageUtil.send(owner, PREFIX + "Click a bed first, then assign it.");
            return;
        }

        storage.assign(ownerId, bedLocation);
        scheduleNativeBedPageOpen(owner, bedLocation, ownerId);
    }

    public void offerBinding(Player owner, String targetName) {
        if (owner == null) {
            return;
        }
        if (!ensureWorldEnabled(owner)) {
            return;
        }
        if (targetName == null || targetName.isBlank()) {
            MessageUtil.send(owner, PREFIX + "Usage: /bedbind <player>");
            return;
        }

        UUID ownerId = PlayerLookup.resolvePlayerId(owner);
        if (ownerId == null) {
            MessageUtil.send(owner, PREFIX + "Could not identify you.");
            return;
        }

        BedLocation bedLocation = lastBedByPlayer.get(ownerId);
        if (bedLocation == null) {
            MessageUtil.send(owner, PREFIX + "Click a bed first, then assign it.");
            return;
        }

        String ownerName = PlayerLookup.resolvePlayerName(owner);
        String trimmedTarget = targetName != null ? targetName.trim() : "";

        Player target = PlayerLookup.findOnlinePlayerByName(trimmedTarget);
        if (target == null) {
            MessageUtil.send(owner, PREFIX + "That player is not online.");
            return;
        }
        if (!isWorldEnabled(target)) {
            MessageUtil.send(owner, PREFIX + "AssignBed is disabled in that player's world.");
            return;
        }

        UUID guestId = PlayerLookup.resolvePlayerId(target);
        if (guestId == null) {
            MessageUtil.send(owner, PREFIX + "Could not identify that player.");
            return;
        }
        if (isPlayerPending(ownerId)) {
            MessageUtil.send(owner, PREFIX + "You already have a pending request.");
            return;
        }
        if (isPlayerPending(guestId)) {
            MessageUtil.send(owner, PREFIX + "That player already has a pending request.");
            return;
        }

        String guestName = PlayerLookup.resolvePlayerName(target);
        long now = Instant.now().getEpochSecond();
        long timeout = Math.max(MIN_TIMEOUT_SECONDS, config.getRequestTimeoutSeconds());
        long expiresAt = now + timeout;

        PendingRequest request = new PendingRequest(ownerId, ownerName, guestId, guestName,
                bedLocation, now, expiresAt, false);
        pendingByGuest.put(guestId, request);
        pendingByOwner.put(ownerId, request);
        scheduleExpiry(request);

        MessageUtil.send(owner, PREFIX + "Bed assignment request sent to " + guestName + ".");
        MessageUtil.send(target, PREFIX + ownerName + " wants to assign their bed to you. (/bedbind accept | /bedbind decline)");
        MessageUtil.send(target, PREFIX + "This request expires in " + timeout + "s.");
    }

    public void accept(Player guest) {
        if (guest == null) {
            return;
        }
        if (!ensureWorldEnabled(guest)) {
            return;
        }
        UUID guestId = PlayerLookup.resolvePlayerId(guest);
        if (guestId == null) {
            MessageUtil.send(guest, PREFIX + "Could not identify you.");
            return;
        }
        PendingRequest request = pendingByGuest.get(guestId);
        if (request == null) {
            MessageUtil.send(guest, PREFIX + "You do not have a pending request.");
            return;
        }
        if (request.isExpired()) {
            expireRequest(request, true);
            return;
        }

        Player owner = PlayerLookup.findOnlinePlayerById(request.getOwnerId());
        if (owner == null) {
            cancelRequest(request, "The bed owner went offline.", null);
            return;
        }

        // Record the assignment — future interactions with this bed will pass through natively
        storage.assign(guestId, request.getBedLocation());

        // Open the native bed UI for the guest as if they just interacted with the bed
        scheduleNativeBedPageOpen(guest, request.getBedLocation(), request.getOwnerId());
        cancelRequest(request, null, null);

        MessageUtil.send(guest, PREFIX + "Request accepted. Opening native bed UI...");
        MessageUtil.send(owner, PREFIX + request.getGuestName() + " accepted. Native bed UI opened for them.");
    }

    public void decline(Player guest) {
        if (guest == null) {
            return;
        }
        if (!ensureWorldEnabled(guest)) {
            return;
        }
        UUID guestId = PlayerLookup.resolvePlayerId(guest);
        if (guestId == null) {
            MessageUtil.send(guest, PREFIX + "Could not identify you.");
            return;
        }
        PendingRequest request = pendingByGuest.get(guestId);
        if (request == null) {
            MessageUtil.send(guest, PREFIX + "You do not have a pending request.");
            return;
        }
        cancelRequest(request, "Request declined.",
                request.getGuestName() + " declined your bed assignment request.");
    }

    public void handlePlayerDisconnect(Player player) {
        if (player == null) {
            return;
        }
        UUID playerId = PlayerLookup.resolvePlayerId(player);
        if (playerId == null) {
            return;
        }
        lastBedByPlayer.remove(playerId);

        PendingRequest guestRequest = pendingByGuest.get(playerId);
        if (guestRequest != null) {
            cancelRequest(guestRequest, null, "Request canceled because the guest left.");
        }
        PendingRequest ownerRequest = pendingByOwner.get(playerId);
        if (ownerRequest != null) {
            cancelRequest(ownerRequest, "Request canceled because the bed owner left.", null);
        }
    }

    public void shutdown() {
        for (PendingRequest request : new ArrayList<>(pendingByGuest.values())) {
            cancelExpiry(request);
        }
        pendingByGuest.clear();
        pendingByOwner.clear();
        lastBedByPlayer.clear();
    }

    // --- Native bed page ---

    /**
     * Opens the native SetNameRespawnPointPage for a player as if they just
     * interacted with the bed at the given location. Returns true if the page
     * was opened successfully.
     */
    private boolean openNativeBedPage(Player player, BedLocation bedLocation, UUID ownerUUID) {
        LOGGER.atInfo().log("[DEBUG] openNativeBedPage called: player=%s, bed=%s, ownerUUID=%s",
                player != null ? PlayerLookup.resolvePlayerName(player) : "null",
                bedLocation != null ? bedLocation.toDisplay() : "null",
                ownerUUID);
        if (player == null || bedLocation == null) {
            LOGGER.atWarning().log("[DEBUG] openNativeBedPage: player or bedLocation is null");
            return false;
        }
        PlayerRef playerRef = player.getPlayerRef();
        if (playerRef == null) {
            LOGGER.atWarning().log("[DEBUG] openNativeBedPage: playerRef is null");
            return false;
        }
        Ref<EntityStore> ref = playerRef.getReference();
        if (ref == null) {
            LOGGER.atWarning().log("[DEBUG] openNativeBedPage: ref is null");
            return false;
        }
        PageManager pageManager = player.getPageManager();
        if (pageManager == null) {
            LOGGER.atWarning().log("[DEBUG] openNativeBedPage: pageManager is null");
            return false;
        }

        int bedX = bedLocation.getX();
        int bedY = bedLocation.getY();
        int bedZ = bedLocation.getZ();
        Vector3i blockPos = new Vector3i(bedX, bedY, bedZ);
        LOGGER.atInfo().log("[DEBUG] openNativeBedPage: blockPos=(%d, %d, %d)", bedX, bedY, bedZ);

        // Fetch the real RespawnBlock from the chunk store at the bed's position
        RespawnBlock respawnBlock = null;
        try {
            World world = player.getWorld();
            if (world == null) {
                LOGGER.atWarning().log("[DEBUG] openNativeBedPage: player.getWorld() is null");
                return false;
            }
            ChunkStore chunkStore = world.getChunkStore();
            if (chunkStore == null) {
                LOGGER.atWarning().log("[DEBUG] openNativeBedPage: chunkStore is null");
                return false;
            }
            Store<ChunkStore> store = chunkStore.getStore();
            if (store == null) {
                LOGGER.atWarning().log("[DEBUG] openNativeBedPage: chunk store.getStore() is null");
                return false;
            }

            // Use ChunkUtil to convert block coords to 2D chunk index
            long chunkIndex = ChunkUtil.indexChunkFromBlock(bedX, bedZ);
            LOGGER.atInfo().log("[DEBUG] openNativeBedPage: chunkIndex=%d (from block %d, %d)", chunkIndex, bedX, bedZ);

            WorldChunk chunk = world.getChunkIfLoaded(chunkIndex);
            if (chunk == null) {
                LOGGER.atWarning().log("[DEBUG] openNativeBedPage: chunk not loaded at index %d", chunkIndex);
                return false;
            }
            LOGGER.atInfo().log("[DEBUG] openNativeBedPage: got WorldChunk at chunkX=%d, chunkZ=%d", chunk.getX(), chunk.getZ());

            // Local coordinates within the chunk column
            int localX = ChunkUtil.localCoordinate(bedX);
            int localZ = ChunkUtil.localCoordinate(bedZ);
            LOGGER.atInfo().log("[DEBUG] openNativeBedPage: local=(%d, %d, %d)", localX, bedY, localZ);

            Ref<ChunkStore> blockRef = chunk.getBlockComponentEntity(localX, bedY, localZ);
            if (blockRef != null) {
                respawnBlock = store.getComponent(blockRef, RespawnBlock.getComponentType());
                LOGGER.atInfo().log("[DEBUG] openNativeBedPage: found real RespawnBlock=%s, ownerUUID=%s",
                        respawnBlock != null, respawnBlock != null ? respawnBlock.getOwnerUUID() : "N/A");
            } else {
                LOGGER.atInfo().log("[DEBUG] openNativeBedPage: blockRef is null — no block component entity at this position");
            }
        } catch (Exception ex) {
            LOGGER.atWarning().withCause(ex).log("[DEBUG] openNativeBedPage: exception looking up RespawnBlock from chunk store");
        }

        if (respawnBlock == null) {
            LOGGER.atWarning().log("[DEBUG] openNativeBedPage: missing RespawnBlock; ask player to interact with the bed directly");
            return false;
        }

        if (ownerUUID != null && respawnBlock.getOwnerUUID() == null) {
            respawnBlock.setOwnerUUID(ownerUUID);
            LOGGER.atInfo().log("[DEBUG] openNativeBedPage: applied missing ownerUUID=%s to RespawnBlock", ownerUUID);
        }

        try {
            try {
                pageManager.setPage(ref, ref.getStore(), Page.None);
            } catch (Exception ex) {
                LOGGER.atWarning().withCause(ex).log("[DEBUG] openNativeBedPage: failed to reset page before native open");
            }
            pageManager.clearCustomPageAcknowledgements();
            LOGGER.atInfo().log("[DEBUG] openNativeBedPage: creating SetNameRespawnPointPage...");
            SetNameRespawnPointPage page = new SetNameRespawnPointPage(
                    playerRef, InteractionType.Secondary, blockPos, respawnBlock);
            LOGGER.atInfo().log("[DEBUG] openNativeBedPage: page created, opening via pageManager...");
            pageManager.openCustomPage(ref, ref.getStore(), page);
            LOGGER.atInfo().log("[DEBUG] openNativeBedPage: page opened successfully");
            return true;
        } catch (Exception ex) {
            LOGGER.atWarning().withCause(ex).log("[DEBUG] openNativeBedPage: exception during page open");
            return false;
        }
    }

    // --- Internal helpers ---

    private boolean ensureWorldEnabled(Player player) {
        if (isWorldEnabled(player)) {
            return true;
        }
        MessageUtil.send(player, PREFIX + "AssignBed is disabled in this world.");
        return false;
    }

    private boolean isPlayerPending(UUID playerId) {
        return playerId != null
                && (pendingByGuest.containsKey(playerId) || pendingByOwner.containsKey(playerId));
    }

    private void scheduleNativeBedPageOpen(Player player, BedLocation bedLocation, UUID ownerUUID) {
        if (player == null || bedLocation == null) {
            return;
        }
        HytaleServer.SCHEDULED_EXECUTOR.schedule(() -> {
            Runnable openTask = () -> {
                boolean opened = openNativeBedPage(player, bedLocation, ownerUUID);
                if (!opened) {
                    MessageUtil.send(player, PREFIX + "Assigned, but could not open native bed UI. Interact with the bed manually.");
                }
            };

            World world = player.getWorld();
            if (world != null) {
                try {
                    world.execute(openTask);
                    return;
                } catch (Exception ex) {
                    LOGGER.atWarning().withCause(ex).log("[DEBUG] scheduleNativeBedPageOpen: failed to queue task on world thread");
                }
            }

            openTask.run();
        }, SELF_ASSIGN_OPEN_DELAY_MS, TimeUnit.MILLISECONDS);
    }

    private void scheduleExpiry(PendingRequest request) {
        long delay = Math.max(1, request.getExpiresAtEpochSeconds() - Instant.now().getEpochSecond());
        ScheduledFuture<?> future = HytaleServer.SCHEDULED_EXECUTOR.schedule(
                () -> expireRequest(request, false), delay, TimeUnit.SECONDS);
        request.setExpiryTask(future);
    }

    private void expireRequest(PendingRequest request, boolean notifyGuest) {
        PendingRequest current = pendingByGuest.get(request.getGuestId());
        if (current != request) {
            return;
        }
        cancelRequest(request,
                notifyGuest ? "Request expired." : null,
                "Your request to " + request.getGuestName() + " expired.");
    }

    private void cancelRequest(PendingRequest request, String guestMessage, String ownerMessage) {
        if (request == null) {
            return;
        }
        pendingByGuest.remove(request.getGuestId(), request);
        pendingByOwner.remove(request.getOwnerId(), request);
        cancelExpiry(request);

        if (guestMessage != null) {
            Player guest = PlayerLookup.findOnlinePlayerById(request.getGuestId());
            if (guest != null) {
                MessageUtil.send(guest, PREFIX + guestMessage);
            }
        }
        if (ownerMessage != null) {
            Player owner = PlayerLookup.findOnlinePlayerById(request.getOwnerId());
            if (owner != null) {
                MessageUtil.send(owner, PREFIX + ownerMessage);
            }
        }
    }

    private void cancelExpiry(PendingRequest request) {
        ScheduledFuture<?> future = request.getExpiryTask();
        if (future != null) {
            future.cancel(false);
        }
    }
}
