package id.parliot.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;
import java.util.function.IntFunction;

/** A finished show: commands per tick plus one continuous camera path. */
public final class Script {
    private record Segment(int start, int length, int blend, IntFunction<Shot> shot, Shot from) {
    }

    private record Shake(int start, double strength) {
    }

    private final TreeMap<Integer, List<String>> events = new TreeMap<>();
    private final List<Segment> segments = new ArrayList<>();
    private final List<Shake> shakes = new ArrayList<>();
    final double ox, oy, oz;
    private int length;

    Script(double ox, double oy, double oz) {
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
    }

    /** Absolute "x y z" for a point relative to the arena centre. */
    String at(double x, double y, double z) {
        return String.format(Locale.ROOT, "%.3f %.3f %.3f", ox + x, oy + y, oz + z);
    }

    void on(int tick, String command) {
        events.computeIfAbsent(tick, t -> new ArrayList<>()).add(command);
        length = Math.max(length, tick + 1);
    }

    /** Appends a camera segment that eases in from wherever the previous one ended. */
    void camera(int start, int duration, int blend, IntFunction<Shot> shot) {
        Shot from = segments.isEmpty() ? null : base(start - 1);
        segments.add(new Segment(start, duration, blend, shot, from));
        length = Math.max(length, start + duration);
    }

    void shake(int tick, double strength) {
        shakes.add(new Shake(tick, strength));
    }

    static double smooth(double t) {
        double c = Math.max(0, Math.min(1, t));
        return c * c * c * (c * (c * 6 - 15) + 10);
    }

    private Shot base(int tick) {
        Segment s = segments.get(0);
        for (Segment candidate : segments) {
            if (candidate.start <= tick) s = candidate;
        }
        int local = Math.max(0, Math.min(s.length - 1, tick - s.start));
        Shot shot = s.shot.apply(local);
        return s.from != null && local < s.blend ? s.from.lerp(shot, smooth((double) local / s.blend)) : shot;
    }

    /** Camera at a tick, including impact shake. */
    public Shot shot(int tick) {
        Shot s = base(tick);
        for (Shake k : shakes) {
            int age = tick - k.start;
            if (age < 0 || age > 30) continue;
            double a = k.strength * Math.exp(-age / 8.0);
            double dx = a * Math.sin(age * 2.9), dy = a * Math.sin(age * 4.1 + 1), dz = a * Math.sin(age * 3.3 + 2);
            s = new Shot(s.ex() + dx, s.ey() + dy, s.ez() + dz, s.tx() + dx * 0.5, s.ty() + dy * 0.5, s.tz() + dz * 0.5);
        }
        return s;
    }

    public List<String> eventsAt(int tick) {
        return events.getOrDefault(tick, List.of());
    }

    public int length() {
        return length;
    }
}
