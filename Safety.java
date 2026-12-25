package id.parliot.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;

/**
 * Remembers each viewer's position and gamemode on disk BEFORE anything changes.
 * Rule that protects Hardcore worlds: the gamemode is only restored after the player is verifiably
 * back at the saved position. If that fails the player stays in spectator and the snapshot is kept.
 */
public final class Safety {
    public static final String VIEWER_TAG = "parliot_viewer";

    private final Platform platform;

    public Safety(Platform platform) {
        this.platform = platform;
    }

    private Path file(UUID id) {
        return platform.snapshotDir().resolve(id + ".properties");
    }

    public boolean hasSnapshot(UUID id) {
        return Files.exists(file(id));
    }

    /** Never overwrites an existing snapshot: that one holds the real pre-show state. */
    public void capture(PlayerState s) throws IOException {
        if (hasSnapshot(s.id())) return;
        Properties p = new Properties();
        p.setProperty("dimension", s.pos().dimension());
        p.setProperty("x", Double.toString(s.pos().x()));
        p.setProperty("y", Double.toString(s.pos().y()));
        p.setProperty("z", Double.toString(s.pos().z()));
        p.setProperty("yaw", Float.toString(s.pos().yaw()));
        p.setProperty("pitch", Float.toString(s.pos().pitch()));
        p.setProperty("gamemode", s.gameMode());
        Atomic.write(file(s.id()), p);
    }

    /**
     * @param keepFile true while the player is leaving: restore now, then apply once more on the next
     *                 join in case the server did not get to save the player.
     */
    public boolean restore(PlayerState player, boolean keepFile) {
        if (!hasSnapshot(player.id())) return true;
        try {
            Properties p = Atomic.read(file(player.id()));
            Pos target = new Pos(p.getProperty("dimension"),
                    Double.parseDouble(p.getProperty("x")), Double.parseDouble(p.getProperty("y")),
                    Double.parseDouble(p.getProperty("z")), Float.parseFloat(p.getProperty("yaw")),
                    Float.parseFloat(p.getProperty("pitch")));
            String mode = p.getProperty("gamemode");
            platform.detachCamera(player.id());
            if (!platform.teleport(player.id(), target) || !arrived(player.id(), target)
                    || !platform.setGameMode(player.id(), mode)) {
                platform.log("Could not restore " + player.name()
                        + "; left in spectator, snapshot kept for the next join.");
                return false;
            }
            platform.run("tag " + player.name() + " remove " + VIEWER_TAG);
            if (!keepFile) Files.delete(file(player.id()));
            return true;
        } catch (IOException | RuntimeException e) {
            platform.log("Restore failed for " + player.name() + ": " + e);
            return false;
        }
    }

    private boolean arrived(UUID id, Pos target) {
        Optional<PlayerState> now = platform.onlinePlayers().stream().filter(s -> s.id().equals(id)).findFirst();
        return now.isPresent() && now.get().pos().dimension().equals(target.dimension())
                && now.get().pos().distanceTo(target) < 2.0;
    }
}
