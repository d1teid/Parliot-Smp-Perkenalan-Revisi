package id.parliot.core;

import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Turns the member list into the full timeline. */
public final class ShowBuilder {
    static final String VIEWERS = "@a[tag=" + Safety.VIEWER_TAG + "]";
    static final String CAMERA = "parliot_cam";
    private static final String TAG = Arena.TAG;
    /** Change these two together to use another track. "creator" lasts 2:56. */
    private static final String MUSIC = "music_disc.creator";
    private static final int MUSIC_TICKS = 176 * 20;

    /** Entrance styles for everyone between the first and the last member. */
    static final List<String> STYLES = List.of(
            "cahaya", "portal", "bangkit", "serbu", "pusaran", "kilat", "lompat", "bayangan");
    private static final String[] PARTICLES = {"flame", "soul_fire_flame", "end_rod", "totem_of_undying", "witch",
            "happy_villager", "cherry_leaves", "snowflake", "electric_spark", "enchant", "glow", "wax_on"};
    private static final String[] COLORS = {"#FF5252", "#40C4FF", "#E040FB", "#FFAB40", "#69F0AE",
            "#FFFF00", "#FF80AB", "#80D8FF", "#B388FF", "#CCFF90", "#FFFFFF"};
    private static final String[] SOUNDS = {"block.beacon.activate", "block.end_portal.spawn",
            "entity.breeze.jump", "item.trident.riptide_3", "entity.evoker.cast_spell",
            "block.amethyst_block.chime", "entity.illusioner.mirror_move", "item.totem.use", "block.bell.resonate"};
    private static final String[] RANDOM_ITEMS = {"diamond_sword", "golden_sword", "trident", "bow", "crossbow",
            "diamond_axe", "netherite_pickaxe", "blaze_rod", "breeze_rod", "spyglass", "clock", "emerald",
            "nether_star", "totem_of_undying", "amethyst_shard", "cake", "writable_book", "goat_horn", "lantern",
            "torch", "fishing_rod", "golden_apple", "echo_shard", "diamond_shovel"};

    private final List<Member> members;
    private final Random random;
    private Script s;
    private List<double[]> slots;

    public ShowBuilder(List<Member> members, Random random) {
        this.members = members;
        this.random = random;
    }

    /** Needs at least two members: the finale stabs the previous one. */
    public Script build(double ox, double oy, double oz) {
        if (members.size() < 2) throw new IllegalStateException("need at least 2 members");
        s = new Script(ox, oy, oz);
        slots = slots(members.size());

        int t = gather();
        t = opening(t);
        t = maceEntrance(t);
        for (int i = 1; i < members.size() - 1; i++) {
            t = entrance(t, i, i == members.size() - 2);
        }
        t = goldenExecution(t);
        finale(t);
        music();
        return s;
    }

    /** A vanilla music disc heard by every viewer, restarted if the show outlasts it. */
    private void music() {
        int end = s.length();
        for (int t = 5; t < end - 60; t += MUSIC_TICKS) {
            s.on(t, "stopsound " + VIEWERS + " music");
            s.on(t, "playsound minecraft:" + MUSIC + " record " + VIEWERS + " " + s.at(0, 8, 0) + " 10 1");
        }
    }

    /** Places summons in small batches while everyone's chunks load. */
    private int gather() {
        List<String> arena = Arena.build(s);
        s.on(30, "summon item_display " + s.at(0, 18, 28) + " {Tags:[\"" + TAG + "\",\"" + CAMERA
                + "\"],teleport_duration:3}");
        for (int i = 0; i < arena.size(); i++) s.on(40 + i / 40, arena.get(i));
        int end = Math.max(100, 60 + arena.size() / 40);
        s.camera(0, end, 0, t -> orbit(0, 4, 0, 28, 16, 90));
        return end;
    }

    private int opening(int t0) {
        s.camera(t0, 140, 30, t -> orbit(0, 4, 0, 28 - t * 0.12, 16 - t * 0.07, 90 - t * 0.35));
        title(t0 + 10, Text.gradient("PARLIOT SMP"), Text.component("PERKENALAN DI HALAMAN KERAJAAN", "#FFF59D"), 70);
        sound(t0 + 10, "event.raid.horn", 0, 10, 0, 1.0);
        sound(t0 + 40, "ui.toast.challenge_complete", 0, 5, 0, 1.0);
        for (int t = 0; t < 140; t += 4) braziers(t0 + t);
        return t0 + 140;
    }

    private void braziers(int tick) {
        for (int x : new int[]{-14, 14}) {
            for (int z : new int[]{-14, 14}) particle(tick, "flame", x, 13.8, z, 0.2, 0.3, 0.2, 0.02, 8);
        }
    }

    private int maceEntrance(int t0) {
        Member m = members.get(0);
        s.camera(t0, 46, 30, t -> {
            double y = fall(t - 10);
            return new Shot(8, 3, 8, 0, Math.min(y, 30), 0);
        });
        s.camera(t0 + 46, 74, 20, t -> orbit(0, 1.4, 0, 11 - t * 0.07, 3 + t * 0.02, 45 + t * 1.6));

        spawn(t0 + 9, 0, 0, 40, 0, 0);
        hold(t0 + 9, 0, "mace");
        sound(t0 + 10, "entity.breeze.charge", 0, 10, 0, 0.6);
        for (int t = 10; t <= 40; t++) {
            double y = fall(t - 10);
            move(t0 + t, 0, 0, y, 0, 0);
            particle(t0 + t, "flame", 0, y + 2, 0, 0.3, 1.0, 0.3, 0.02, 12);
            particle(t0 + t, "large_smoke", 0, y + 3, 0, 0.3, 1.2, 0.3, 0.01, 6);
        }
        int hit = t0 + 40;
        s.shake(hit, 0.9);
        s.on(hit, "swing @e[tag=parliot_a0,limit=1] mainhand whack 8");
        sound(hit, "item.mace.smash_ground_heavy", 0, 1, 0, 0.8);
        sound(hit, "entity.lightning_bolt.thunder", 0, 1, 0, 0.7);
        particle(hit, "explosion_emitter", 0, 1, 0, 0, 0, 0, 0, 1);
        particle(hit, "block{block_state:\"minecraft:sand\"}", 0, 0.3, 0, 3, 0.2, 3, 0.4, 400);
        particle(hit, "dust_pillar{block_state:\"minecraft:sand\"}", 0, 0.2, 0, 2.5, 0.1, 2.5, 0.2, 200);
        for (int w = 0; w < 14; w++) {
            double r = 1 + w * 0.75;
            for (int i = 0; i < 24; i++) {
                double a = 2 * Math.PI * i / 24;
                particle(hit + w, "block{block_state:\"minecraft:sand\"}", r * Math.cos(a), 0.3, r * Math.sin(a),
                        0.2, 0.2, 0.2, 0.1, 6);
                if (i % 2 == 0) particle(hit + w, "poof", r * Math.cos(a), 0.3, r * Math.sin(a), 0.1, 0.1, 0.1, 0.02, 2);
            }
        }
        nameCard(t0 + 55, m, "#FF5252");
        retire(t0 + 105, 0);
        return t0 + 120;
    }

    private static double fall(int t) {
        double p = Math.max(0, Math.min(1, t / 30.0));
        return 40 * (1 - p * p);
    }

    private int entrance(int t0, int i, boolean victimNext) {
        Member m = members.get(i);
        int k = i - 1;
        int style = m.style().isEmpty() || !STYLES.contains(m.style()) ? k % STYLES.size() : STYLES.indexOf(m.style());
        String p = PARTICLES[k % PARTICLES.length];
        String color = COLORS[k % COLORS.length];
        String snd = SOUNDS[k % SOUNDS.length];

        s.camera(t0, 110, 28, move(k % 5));

        int arrive = t0 + 42;
        switch (style) {
            case 0 -> {
                spawn(t0 + 9, i, 0, 14, 0, 0);
                for (int t = 10; t <= 42; t++) {
                    move(t0 + t, i, 0, 14 * (1 - Script.smooth((t - 10) / 32.0)), 0, 0);
                    particle(t0 + t, "end_rod", 0, 7, 0, 0.4, 5, 0.4, 0.01, 14);
                }
            }
            case 1 -> {
                for (int t = 8; t <= 34; t += 2) circle(t0 + t, "portal", 0, 1.4, 1.6, 20);
                spawn(t0 + 32, i, 0, 0, 0, 0);
            }
            case 2 -> {
                spawn(t0 + 9, i, 0, -2.2, 0, 0);
                for (int t = 10; t <= 42; t++) {
                    move(t0 + t, i, 0, -2.2 * (1 - Script.smooth((t - 10) / 32.0)), 0, 0);
                    particle(t0 + t, "block{block_state:\"minecraft:sand\"}", 0, 0.2, 0, 0.6, 0.1, 0.6, 0.1, 25);
                }
            }
            case 3 -> {
                spawn(t0 + 9, i, 0, 0, -12, 0);
                for (int t = 10; t <= 42; t++) {
                    double z = -12 * (1 - Script.smooth((t - 10) / 32.0));
                    move(t0 + t, i, 0, 0, z, 0);
                    particle(t0 + t, "campfire_cosy_smoke", 0, 0.2, z - 0.6, 0.2, 0.1, 0.2, 0.01, 2);
                }
            }
            case 4 -> {
                spawn(t0 + 9, i, 6, 8, 0, 0);
                for (int t = 10; t <= 42; t++) {
                    double f = Script.smooth((t - 10) / 32.0), r = 6 * (1 - f), a = f * Math.PI * 4;
                    move(t0 + t, i, r * Math.cos(a), 8 * (1 - f), r * Math.sin(a), (float) (f * 720));
                    particle(t0 + t, p, r * Math.cos(a), 8 * (1 - f) + 1, r * Math.sin(a), 0.2, 0.2, 0.2, 0.02, 8);
                }
            }
            case 5 -> {
                bolt(t0 + 30, 0, 0);
                bolt(t0 + 34, 0, 0);
                sound(t0 + 30, "entity.lightning_bolt.thunder", 0, 2, 0, 1.2);
                spawn(t0 + 34, i, 0, 0, 0, 0);
            }
            case 6 -> {
                spawn(t0 + 9, i, -11, 0, 0, -90);
                for (int t = 10; t <= 42; t++) {
                    double f = (t - 10) / 32.0;
                    move(t0 + t, i, -11 * (1 - f), 36 * f * (1 - f), 0, -90 * (float) (1 - f));
                    particle(t0 + t, p, -11 * (1 - f), 36 * f * (1 - f) + 1, 0, 0.2, 0.2, 0.2, 0.02, 6);
                }
                s.shake(arrive, 0.2);
            }
            default -> {
                double[][] hops = {{4, 0}, {-3, 3}, {0, -4}, {0, 0}};
                spawn(t0 + 14, i, 4, 0, 0, 0);
                for (int h = 0; h < hops.length; h++) {
                    int at = t0 + 16 + h * 8;
                    move(at, i, hops[h][0], 0, hops[h][1], 0);
                    particle(at, "large_smoke", hops[h][0], 1, hops[h][1], 0.3, 0.8, 0.3, 0.02, 30);
                    sound(at, "entity.enderman.teleport", hops[h][0], 1, hops[h][1], 1.0);
                }
            }
        }
        String item = m.item().isEmpty() ? RANDOM_ITEMS[random.nextInt(RANDOM_ITEMS.length)] : m.item();
        hold(arrive, i, item);
        s.on(arrive + 4, "swing @e[tag=parliot_a" + i + ",limit=1] mainhand whack 10");
        sound(arrive, snd, 0, 1, 0, 1.0);
        particle(arrive, p, 0, 1.2, 0, 0.8, 1.0, 0.8, 0.12, 120);
        particle(arrive, "flash{color:[1.0,1.0,0.8,1.0]}", 0, 2, 0, 0, 0, 0, 0, 1);
        for (int t = 0; t < 36; t += 3) {
            circle(arrive + t, "dust{color:" + rgb(color) + ",scale:1.5}", 0, 0.2, 2.2, 24);
            particle(arrive + t, p, 0, 2.4, 0, 0.6, 0.4, 0.6, 0.03, 6);
        }
        nameCard(arrive + 4, m, color);
        if (victimNext) {
            move(t0 + 95, i, 0, 0, -1, 0);
        } else {
            retire(t0 + 92, i);
        }
        return t0 + 110;
    }

    private java.util.function.IntFunction<Shot> move(int kind) {
        return switch (kind) {
            case 0 -> t -> orbit(0, 1.4, 0, 9 - t * 0.025, 3.2, 20 + t * 1.5);
            case 1 -> t -> orbit(0, 1.4, 0, 8.5 - t * 0.02, 2.8, 160 - t * 1.4);
            case 2 -> t -> orbit(0, 1.6, 0, 7, 0.6 + t * 0.045, 80 + t * 0.6);
            case 3 -> t -> orbit(0, 1.5, 0, 11 - 5 * Script.smooth(t / 100.0), 3.5, 100 + t * 0.2);
            default -> t -> orbit(0, 1.3, 0, 8 + t * 0.01, 9 - t * 0.06, 65 + t * 1.0);
        };
    }

    private int goldenExecution(int t0) {
        int last = members.size() - 1, victim = last - 1;
        Member m = members.get(last);
        if (victim == 0) move(t0, 0, 0, 0, -1, 0);

        s.camera(t0, 60, 30, t -> new Shot(8 - t * 0.02, 2.4, 1.5, 0, 1.3, 0.5));
        s.camera(t0 + 60, 30, 10, t -> new Shot(4.2, 1.8, 0.6, 0, 1.3, -0.3));
        s.camera(t0 + 90, 70, 25, t -> {
            double y = Math.max(1.5, 14 - t * 0.35);
            return new Shot(9, 3.5, 6, 0, y, 1.5);
        });
        s.camera(t0 + 160, 100, 30, t -> orbit(0, 2.2, 1, 8.5 + t * 0.02, 3 + t * 0.02, 50 + t * 1.3));

        title(t0 + 2, Text.component("THE GOLDEN EXECUTION", "#FFD600"), Text.component("Anggota terakhir...", "#FFF59D"), 50);
        sound(t0 + 2, "entity.wither.spawn", 0, 5, 0, 1.4);
        spawn(t0 + 9, last, 0, 0, 5, 180);
        particle(t0 + 9, "large_smoke", 0, 1, 5, 0.3, 0.8, 0.3, 0.02, 40);
        // Sword drawn.
        hold(t0 + 30, last, "iron_sword");
        sound(t0 + 30, "item.armor.equip_iron", 0, 1, 5, 0.8);
        particle(t0 + 30, "enchanted_hit", 0.4, 1.3, 5, 0.2, 0.4, 0.2, 0.1, 30);
        // Stab: a lunge and the stab animation. Particles only, no damage command anywhere.
        for (int t = 0; t <= 14; t++) {
            move(t0 + 58 + t, last, 0, 0, 5 - 4.7 * Script.smooth(t / 14.0), 180);
        }
        int stab = t0 + 72;
        s.on(stab, "swing @e[tag=parliot_a" + last + ",limit=1] mainhand stab 14");
        s.on(stab + 2, "data merge entity @e[tag=parliot_a" + victim + ",limit=1] {pose:\"crouching\"}");
        sound(stab + 2, "item.trident.hit", 0, 1, -1, 0.9);
        sound(stab + 2, "entity.player.attack.crit", 0, 1, -1, 1.0);
        particle(stab + 2, "crit", 0, 1.2, -0.7, 0.2, 0.3, 0.2, 0.4, 50);
        particle(stab + 2, "dust{color:[1.0,0.8,0.0],scale:1.2}", 0, 1.2, -0.9, 0.3, 0.3, 0.3, 0, 30);
        s.shake(stab + 2, 0.15);

        // Gold block and helmet fall as display entities, never as real blocks or items.
        s.on(t0 + 92, "summon block_display " + s.at(0, 22, 2.6) + " {Tags:[\"" + TAG + "\",\"parliot_gold\"],"
                + "teleport_duration:3,view_range:8f,brightness:{sky:15,block:15},block_state:{id:\"minecraft:gold_block\"},"
                + "transformation:{" + Arena.transform(-0.75, 0, -0.75, 1.5, 1.5, 1.5) + "}}");
        for (int t = 0; t <= 24; t++) {
            double p = t / 24.0, y = 22 * (1 - p * p);
            s.on(t0 + 94 + t, "tp @e[tag=parliot_gold,limit=1] " + s.at(0, y, 2.6));
            particle(t0 + 94 + t, "wax_on", 0, y + 1.6, 2.6, 0.4, 0.6, 0.4, 1, 8);
        }
        int land = t0 + 118;
        s.shake(land, 0.45);
        sound(land, "block.anvil.land", 0, 1, 2.6, 0.7);
        particle(land, "block{block_state:\"minecraft:gold_block\"}", 0, 0.4, 2.6, 1.2, 0.3, 1.2, 0.3, 150);

        s.on(t0 + 124, "summon item_display " + s.at(0, 14, 0.3) + " {Tags:[\"" + TAG + "\",\"parliot_helm\"],"
                + "teleport_duration:3,view_range:8f,brightness:{sky:15,block:15},item:{id:\"minecraft:golden_helmet\",count:1},"
                + "transformation:{" + Arena.transform(0, 0, 0, 0.8, 0.8, 0.8) + "}}");
        for (int t = 0; t <= 24; t++) {
            double y = 14 - 12.2 * Script.smooth(t / 24.0);
            s.on(t0 + 126 + t, "tp @e[tag=parliot_helm,limit=1] " + s.at(0, y, 0.3));
            particle(t0 + 126 + t, "end_rod", 0, y, 0.3, 0.2, 0.2, 0.2, 0.02, 4);
        }
        int crown = t0 + 152;
        s.on(crown, "kill @e[tag=parliot_helm]");
        s.on(crown, "item replace entity @e[tag=parliot_a" + last + ",limit=1] armor.head with minecraft:golden_helmet");
        sound(crown, "item.armor.equip_gold", 0, 1.8, 0.3, 1.0);
        sound(crown, "ui.toast.challenge_complete", 0, 2, 0.3, 1.0);
        particle(crown, "totem_of_undying", 0, 1.8, 0.3, 0.5, 0.8, 0.5, 0.5, 120);

        for (int n = 0; n < 9; n++) {
            double a = 2 * Math.PI * n / 9;
            firework(crown + 6 + n * 8, 10 * Math.cos(a), 9 + n % 3 * 2, 10 * Math.sin(a));
        }
        for (int n = 0; n < 5; n++) {
            double a = 2 * Math.PI * n / 5;
            int at = crown + 8 + n * 12;
            bolt(at, 2.2 * Math.cos(a), 2.6 + 2.2 * Math.sin(a));
            particle(at, "flash{color:[1.0,0.9,0.3,1.0]}", 0, 3, 2.6, 0, 0, 0, 0, 1);
            sound(at, "entity.lightning_bolt.thunder", 0, 2, 2.6, 1.3);
        }
        nameCard(crown + 40, m, "#FFD600");
        return t0 + 260;
    }

    private void finale(int t0) {
        int length = 300;
        s.camera(t0, length, 160, t -> orbit(0, 5, -3, 34, 22, 90 + t * 0.08));
        for (int i = 0; i < members.size(); i++) {
            if (i >= members.size() - 2) retire(t0 + 20, i);
        }
        s.on(t0 + 90, "summon text_display " + s.at(0, 19, -6) + " {Tags:[\"" + TAG + "\"],billboard:\"vertical\","
                + "background:0,view_range:10f,brightness:{sky:15,block:15},text:" + Text.gradient("PARLIOT SMP")
                + ",transformation:{" + Arena.transform(0, 0, 0, 9, 9, 9) + "}}");
        title(t0 + 160, Text.gradient("PARLIOT SMP"),
                Text.component(members.size() + " warga, satu Kerajaan", "#FFF59D"), 90);
        sound(t0 + 160, "ui.toast.challenge_complete", 0, 20, 0, 1.0);
        for (int n = 0; n < 18; n++) {
            double a = 2 * Math.PI * n / 18;
            firework(t0 + 100 + n * 10, 15 * Math.cos(a), 17 + n % 3 * 3, 15 * Math.sin(a));
        }
        for (int t = 0; t < length; t += 4) braziers(t0 + t);
        s.on(t0 + length - 1, "title " + VIEWERS + " clear");
    }

    private Shot orbit(double cx, double cy, double cz, double radius, double height, double degrees) {
        double a = Math.toRadians(degrees);
        return new Shot(cx + radius * Math.cos(a), cy + height, cz + radius * Math.sin(a), cx, cy, cz);
    }

    /** Concentric rings around the centre; spacing shrinks as the list grows, so there is no member limit. */
    static List<double[]> slots(int n) {
        for (double gap = 2.4; ; gap *= 0.85) {
            List<double[]> out = new java.util.ArrayList<>();
            for (double r = 9; r >= 3.5 && out.size() < n; r -= gap) {
                int fit = (int) (2 * Math.PI * r / gap);
                for (int i = 0; i < fit && out.size() < n; i++) {
                    double a = 2 * Math.PI * i / fit - Math.PI / 2;
                    out.add(new double[]{r * Math.cos(a), r * Math.sin(a)});
                }
            }
            if (out.size() >= n) return out;
        }
    }

    private static String actor(int i) {
        return "@e[tag=parliot_a" + i + ",limit=1]";
    }

    private void spawn(int tick, int i, double x, double y, double z, float yaw) {
        String name = members.get(i).name();
        String profile = name.length() >= 3 ? ",profile:{name:\"" + name + "\"}" : "";
        s.on(tick, String.format(Locale.ROOT,
                "summon mannequin %s {Tags:[\"%s\",\"parliot_a%d\"],Rotation:[%.1ff,0f],NoGravity:1b,immovable:1b,"
                        + "Invulnerable:1b,Silent:1b,CustomName:\"%s\",CustomNameVisible:1b,hide_description:1b%s}",
                s.at(x, y, z), TAG, i, yaw, name, profile));
    }

    private void move(int tick, int i, double x, double y, double z, float yaw) {
        s.on(tick, String.format(Locale.ROOT, "tp %s %s %.1f 0", actor(i), s.at(x, y, z), wrap(yaw)));
    }

    private static float wrap(float yaw) {
        float v = yaw % 360;
        return v > 180 ? v - 360 : v < -180 ? v + 360 : v;
    }

    /** Sends a finished member to their place in the circle, facing the centre. */
    private void retire(int tick, int i) {
        double[] slot = slots.get(i);
        particle(tick, "poof", 0, 1, 0, 0.3, 0.6, 0.3, 0.05, 20);
        move(tick + 1, i, slot[0], 0, slot[1], Shot.yaw(-slot[0], -slot[1]));
    }

    private void hold(int tick, int i, String item) {
        s.on(tick, "item replace entity " + actor(i) + " weapon.mainhand with minecraft:" + item);
    }

    private void particle(int tick, String type, double x, double y, double z,
                          double dx, double dy, double dz, double speed, int count) {
        s.on(tick, String.format(Locale.ROOT, "particle %s %s %.2f %.2f %.2f %.3f %d force %s",
                type, s.at(x, y, z), dx, dy, dz, speed, count, VIEWERS));
    }

    private void circle(int tick, String type, double cx, double y, double r, int points) {
        for (int i = 0; i < points; i++) {
            double a = 2 * Math.PI * i / points + tick * 0.2;
            particle(tick, type, cx + r * Math.cos(a), y, r * Math.sin(a), 0, 0, 0, 0, 1);
        }
    }

    /** Lightning drawn with particles. A real bolt would start fires, so none is summoned. */
    private void bolt(int tick, double x, double z) {
        double px = x, pz = z;
        for (double y = 0; y < 16; y += 0.5) {
            if (y % 2 == 0) {
                px = x + Math.sin(y * 12.9 + x * 7) * 0.8;
                pz = z + Math.cos(y * 7.3 + z * 5) * 0.8;
            }
            particle(tick, "end_rod", px, y, pz, 0.03, 0.1, 0.03, 0, 3);
            particle(tick, "electric_spark", px, y, pz, 0.1, 0.1, 0.1, 0.02, 3);
        }
    }

    private void firework(int tick, double x, double y, double z) {
        s.on(tick, "summon firework_rocket " + s.at(x, y, z) + " {Tags:[\"" + TAG + "\"],LifeTime:1,FireworksItem:"
                + "{id:\"minecraft:firework_rocket\",count:1,components:{\"minecraft:fireworks\":{explosions:"
                + "[{shape:\"large_ball\",colors:[16766720,16776960],fade_colors:[16753920],has_twinkle:1b}]}}}}");
    }

    private void sound(int tick, String sound, double x, double y, double z, double pitch) {
        s.on(tick, String.format(Locale.ROOT, "playsound minecraft:%s master %s %s 8 %.2f", sound, VIEWERS,
                s.at(x, y, z), pitch));
    }

    private void title(int tick, String title, String subtitle, int stay) {
        s.on(tick, "title " + VIEWERS + " times 10 " + stay + " 15");
        s.on(tick, "title " + VIEWERS + " subtitle " + subtitle);
        s.on(tick, "title " + VIEWERS + " title " + title);
    }

    private void nameCard(int tick, Member m, String color) {
        title(tick, Text.component(m.name(), color), Text.component(m.title(), "#FFF59D"), 40);
    }

    private static String rgb(String hex) {
        int v = Integer.parseInt(hex.substring(1), 16);
        return String.format(Locale.ROOT, "[%.3f,%.3f,%.3f]", (v >> 16 & 255) / 255.0, (v >> 8 & 255) / 255.0,
                (v & 255) / 255.0);
    }
}
