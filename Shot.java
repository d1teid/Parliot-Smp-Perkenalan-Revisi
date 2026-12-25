package id.parliot.core;

/** Camera eye position and the point it looks at, relative to the arena centre. */
public record Shot(double ex, double ey, double ez, double tx, double ty, double tz) {
    Shot lerp(Shot o, double f) {
        return new Shot(ex + (o.ex - ex) * f, ey + (o.ey - ey) * f, ez + (o.ez - ez) * f,
                tx + (o.tx - tx) * f, ty + (o.ty - ty) * f, tz + (o.tz - tz) * f);
    }

    /** Minecraft yaw: 0 looks to +z, 90 to -x. */
    public static float yaw(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    public float yaw() {
        return yaw(tx - ex, tz - ez);
    }

    public float pitch() {
        return (float) -Math.toDegrees(Math.atan2(ty - ey, Math.hypot(tx - ex, tz - ez)));
    }
}
