package games.austale.assignbed.model;

import java.util.Objects;

public final class BedLocation {

    private String worldId;
    private int x;
    private int y;
    private int z;

    public BedLocation() {
    }

    public BedLocation(String worldId, int x, int y, int z) {
        this.worldId = worldId;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public String getWorldId() {
        return worldId;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
    }

    public String toDisplay() {
        return worldId + " [" + x + ", " + y + ", " + z + "]";
    }

    public boolean matches(BedLocation other) {
        if (other == null) {
            return false;
        }
        return Objects.equals(worldId, other.worldId)
                && x == other.x
                && y == other.y
                && z == other.z;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof BedLocation other)) {
            return false;
        }
        return matches(other);
    }

    @Override
    public int hashCode() {
        return Objects.hash(worldId, x, y, z);
    }
}
