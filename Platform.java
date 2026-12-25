package id.parliot.core;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/** Everything the shared core needs from a server. Paper and Fabric each implement this once. */
public interface Platform {
    /** Runs one vanilla command (no leading slash) with full permission and no chat feedback. */
    void run(String command);

    /** All players currently online. */
    List<PlayerState> onlinePlayers();

    /** Direct, synchronous teleport. Returns false if it could not happen (unknown world, player gone). */
    boolean teleport(UUID player, Pos pos);

    boolean setGameMode(UUID player, String gameMode);

    /** Stops spectating another entity. */
    void detachCamera(UUID player);

    /** Permanent member data. */
    Path dataDir();

    /** Per-world folder for the "where was everyone" snapshots. */
    Path snapshotDir();

    void log(String message);
}
