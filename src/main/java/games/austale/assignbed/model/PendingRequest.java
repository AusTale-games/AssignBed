package games.austale.assignbed.model;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;

public final class PendingRequest {

    private final UUID ownerId;
    private final String ownerName;
    private final UUID guestId;
    private final String guestName;
    private final BedLocation bedLocation;
    private final long createdAtEpochSeconds;
    private final long expiresAtEpochSeconds;
    private final boolean overwriteWarning;
    private transient ScheduledFuture<?> expiryTask;

    public PendingRequest(UUID ownerId,
                          String ownerName,
                          UUID guestId,
                          String guestName,
                          BedLocation bedLocation,
                          long createdAtEpochSeconds,
                          long expiresAtEpochSeconds,
                          boolean overwriteWarning) {
        this.ownerId = ownerId;
        this.ownerName = ownerName;
        this.guestId = guestId;
        this.guestName = guestName;
        this.bedLocation = bedLocation;
        this.createdAtEpochSeconds = createdAtEpochSeconds;
        this.expiresAtEpochSeconds = expiresAtEpochSeconds;
        this.overwriteWarning = overwriteWarning;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public UUID getGuestId() {
        return guestId;
    }

    public String getGuestName() {
        return guestName;
    }

    public BedLocation getBedLocation() {
        return bedLocation;
    }

    public long getCreatedAtEpochSeconds() {
        return createdAtEpochSeconds;
    }

    public long getExpiresAtEpochSeconds() {
        return expiresAtEpochSeconds;
    }

    public boolean hasOverwriteWarning() {
        return overwriteWarning;
    }

    public boolean isExpired() {
        return Instant.now().getEpochSecond() >= expiresAtEpochSeconds;
    }

    public ScheduledFuture<?> getExpiryTask() {
        return expiryTask;
    }

    public void setExpiryTask(ScheduledFuture<?> expiryTask) {
        this.expiryTask = expiryTask;
    }
}
