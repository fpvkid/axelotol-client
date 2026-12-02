package axelotol.util.repository.waypoint;

public record Waypoint(
        String name,
        double x,
        double y,
        double z,
        String dimension,
        int color,
        boolean enabled,
        boolean temporary,
        long createdAtMs
) {
    public Waypoint withEnabled(boolean next) {
        return new Waypoint(name, x, y, z, dimension, color, next, temporary, createdAtMs);
    }
}
