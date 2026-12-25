package id.parliot.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** Runs one show at a time and guarantees every viewer is put back. Driven by one call per server tick. */
public final class Director {
    private static final String IN_ARENA = "execute in minecraft:overworld run ";
    private static final double ARENA_Y = 150;

    private final Platform platform;
    private final Safety safety;
    private final Map<UUID, String> viewers = new LinkedHashMap<>();
    private final Map<UUID, Integer> onlineSince = new HashMap<>();
    private final Map<UUID, Integer> retryAt = new HashMap<>();
    private Script script;
    private int tick;
    private int clock;

    public Director(Platform platform) {
        this.platform = platform;
        this.safety = new Safety(platform);
    }

    public boolean running() {
        return script != null;
    }

    /** @return null when started, otherwise why not. */
    public String start(List<Member> members, double x, double z) {
        if (running()) return "Acara sudah berjalan.";
        if (members.size() < 2) return "Butuh minimal 2 member (/parliot add <nama>).";
        List<PlayerState> audience = platform.onlinePlayers().stream().filter(PlayerState::alive).toList();
        if (audience.isEmpty()) return "Tidak ada pemain yang bisa menonton.";
        for (PlayerState p : audience) {
            if (p.inDanger()) {
                return p.name() + " sedang jatuh, terbakar, atau naik kendaraan. Berdiri di tempat aman dulu.";
            }
        }
        Script next = new ShowBuilder(members, new Random()).build(Math.floor(x), ARENA_Y, Math.floor(z));
        // Every snapshot is written before the first player is touched.
        try {
            for (PlayerState p : audience) safety.capture(p);
        } catch (IOException e) {
            return "Gagal menyimpan posisi pemain, acara dibatalkan: " + e.getMessage();
        }
        script = next;
        tick = 0;
        cleanEntities();
        Pos gather = new Pos("minecraft:overworld", next.ox, next.oy + 18, next.oz + 28, 180, 30);
        for (PlayerState p : audience) {
            viewers.put(p.id(), p.name());
            platform.run("tag " + p.name() + " add " + Safety.VIEWER_TAG);
            if (!platform.setGameMode(p.id(), "spectator") || !platform.teleport(p.id(), gather)) {
                stop();
                return "Gagal memindahkan " + p.name() + ", acara dibatalkan.";
            }
        }
        return null;
    }

    /** Safe to call at any time, including when nothing is running. */
    public boolean stop() {
        return end(false);
    }

    /** Server or world is closing: restore now and re-check on next join. */
    public void shutdown() {
        end(true);
    }

    private boolean end(boolean keepFiles) {
        boolean was = running();
        script = null;
        cleanEntities();
        for (PlayerState p : platform.onlinePlayers()) {
            if (viewers.containsKey(p.id())) {
                platform.run("title " + p.name() + " clear");
                platform.run("stopsound " + p.name() + " record");
                if (p.alive()) safety.restore(p, keepFiles);
            }
        }
        viewers.clear();
        return was;
    }

    /** Call while the leaving player is still in the player list. */
    public void playerQuit(UUID id) {
        onlineSince.remove(id);
        retryAt.remove(id);
        if (viewers.remove(id) == null) return;
        platform.onlinePlayers().stream().filter(p -> p.id().equals(id) && p.alive()).findFirst()
                .ifPresent(p -> safety.restore(p, true));
        if (viewers.isEmpty()) end(true);
    }

    public void tick() {
        clock++;
        if (running()) {
            try {
                frame();
            } catch (RuntimeException e) {
                platform.log("Show error, stopping safely: " + e);
                stop();
            }
        }
        if (clock % 20 == 0) recover();
        // Leftovers from a crash, or from chunks that were unloaded at cleanup time.
        if (!running() && clock % 100 == 0) cleanEntities();
    }

    private void frame() {
        for (String command : script.eventsAt(tick)) platform.run(IN_ARENA + command);
        Shot shot = script.shot(tick);
        platform.run(IN_ARENA + String.format(Locale.ROOT, "tp @e[tag=%s,limit=1] %s %.2f %.2f",
                ShowBuilder.CAMERA, script.at(shot.ex(), shot.ey(), shot.ez()), shot.yaw(), shot.pitch()));
        if (tick >= 50 && tick % 5 == 0) {
            // A client that had not received the camera entity yet needs the packet sent again.
            boolean resend = tick == 70 || tick == 90;
            for (var v : viewers.entrySet()) {
                if (resend) platform.detachCamera(v.getKey());
                platform.run(IN_ARENA + "spectate @e[tag=" + ShowBuilder.CAMERA + ",limit=1] " + v.getValue());
            }
        }
        if (++tick >= script.length()) stop();
    }

    /** Restores players who still have a snapshot: rejoin after quitting, a crash, or a death screen. */
    private void recover() {
        List<PlayerState> online = new ArrayList<>(platform.onlinePlayers());
        for (PlayerState p : online) {
            int since = onlineSince.computeIfAbsent(p.id(), k -> clock);
            if (viewers.containsKey(p.id()) || clock - since < 20 || !p.alive()) continue;
            if (clock < retryAt.getOrDefault(p.id(), 0) || !safety.hasSnapshot(p.id())) continue;
            if (!safety.restore(p, false)) retryAt.put(p.id(), clock + 600);
        }
        onlineSince.keySet().retainAll(online.stream().map(PlayerState::id).toList());
    }

    private void cleanEntities() {
        // Empty the actors' hands and heads first so a kill can never drop free items into the world.
        String actors = "@e[type=mannequin,tag=" + Arena.TAG + "]";
        platform.run("item replace entity " + actors + " weapon.mainhand with minecraft:air");
        platform.run("item replace entity " + actors + " armor.head with minecraft:air");
        platform.run("kill @e[tag=" + Arena.TAG + "]");
    }
}
