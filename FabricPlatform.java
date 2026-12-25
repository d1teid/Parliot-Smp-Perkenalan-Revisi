package id.parliot.fabric;

import id.parliot.core.Platform;
import id.parliot.core.PlayerState;
import id.parliot.core.Pos;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;

/** The only class that touches Minecraft internals. */
final class FabricPlatform implements Platform {
    private final MinecraftServer server;
    private final Path dataDir;
    private final Logger log;

    FabricPlatform(MinecraftServer server, Path dataDir, Logger log) {
        this.server = server;
        this.dataDir = dataDir;
        this.log = log;
    }

    @Override
    public void run(String command) {
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    @Override
    public List<PlayerState> onlinePlayers() {
        return server.getPlayerList().getPlayers().stream().map(FabricPlatform::state).toList();
    }

    private static PlayerState state(ServerPlayer p) {
        GameType mode = p.gameMode.getGameModeForPlayer();
        boolean mortal = mode == GameType.SURVIVAL || mode == GameType.ADVENTURE;
        boolean danger = mortal && (p.getRemainingFireTicks() > 0 || p.isPassenger()
                || !p.onGround() && !p.isInWater() && !p.getAbilities().flying);
        Pos pos = new Pos(p.level().dimension().identifier().toString(), p.getX(), p.getY(), p.getZ(),
                p.getYRot(), p.getXRot());
        return new PlayerState(p.getUUID(), p.getScoreboardName(), pos, mode.name().toLowerCase(Locale.ROOT),
                p.isAlive(), danger);
    }

    @Override
    public boolean teleport(UUID id, Pos pos) {
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        ServerLevel level = server.getLevel(
                ResourceKey.create(Registries.DIMENSION, Identifier.parse(pos.dimension())));
        return p != null && level != null
                && p.teleportTo(level, pos.x(), pos.y(), pos.z(), Set.of(), pos.yaw(), pos.pitch(), true);
    }

    @Override
    public boolean setGameMode(UUID id, String gameMode) {
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p == null) return false;
        GameType mode = GameType.valueOf(gameMode.toUpperCase(Locale.ROOT));
        p.setGameMode(mode);
        return p.gameMode.getGameModeForPlayer() == mode;
    }

    @Override
    public void detachCamera(UUID id) {
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p != null) p.setCamera(null);
    }

    @Override
    public Path dataDir() {
        return dataDir;
    }

    /** Inside the world folder, so a saved position can never be applied to a different world. */
    @Override
    public Path snapshotDir() {
        return server.getWorldPath(LevelResource.ROOT).resolve("parliot");
    }

    @Override
    public void log(String message) {
        log.warn(message);
    }
}
