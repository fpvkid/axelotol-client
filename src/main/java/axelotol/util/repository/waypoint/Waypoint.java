package axelotol.util.repository.waypoint;

public record Waypoint(
        String name,
        double x,
        double y,
        double z,
        String dimension,
        String worldKey,
        int color,
        boolean enabled,
        boolean temporary,
        long createdAtMs
) {
    public Waypoint withEnabled(boolean next) {
        return new Waypoint(name, x, y, z, dimension, worldKey, color, next, temporary, createdAtMs);
    }

    public boolean matchesWorld(String currentKey) {
        if (worldKey == null || worldKey.isBlank()) return true;
        return worldKey.equalsIgnoreCase(currentKey);
    }
}
