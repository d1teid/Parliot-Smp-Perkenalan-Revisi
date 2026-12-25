package id.parliot.core;

import java.util.UUID;

/**
 * @param gameMode survival, creative, adventure or spectator
 * @param inDanger falling, burning or riding something - moving such a player is not safe
 */
public record PlayerState(UUID id, String name, Pos pos, String gameMode, boolean alive, boolean inDanger) {
}
