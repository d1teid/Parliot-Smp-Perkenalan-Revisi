package id.parliot.core;

public record Pos(String dimension, double x, double y, double z, float yaw, float pitch) {
    public double distanceTo(Pos other) {
        double dx = x - other.x, dy = y - other.y, dz = z - other.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
