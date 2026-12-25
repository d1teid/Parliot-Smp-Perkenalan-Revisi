package id.parliot.paper;

import id.parliot.core.Commands;
import id.parliot.core.Director;
import id.parliot.core.MemberStore;
import id.parliot.core.Platform;
import id.parliot.core.PlayerState;
import id.parliot.core.Pos;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class ParliotPlugin extends JavaPlugin implements Platform, Listener {
    private static final String WRAP = "execute in minecraft:overworld run ";
    private CommandSender silent;
    private Director director;
    private Commands commands;

    @Override
    public void onEnable() {
        silent = Bukkit.createCommandSender(message -> { });
        try {
            director = new Director(this);
            commands = new Commands(new MemberStore(dataDir()), director);
        } catch (IOException e) {
            getLogger().severe("Cannot read member data: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, commands::tick, 1L, 1L);
    }

    @Override
    public void onDisable() {
        if (director != null) director.shutdown();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        World overworld = Bukkit.getWorlds().get(0);
        Location at = sender instanceof Player p && p.getWorld().equals(overworld)
                ? p.getLocation() : overworld.getSpawnLocation();
        commands.execute(args, sender.hasPermission("parliot.admin"), at.getX(), at.getZ(), sender::sendMessage);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        return commands.suggest(args);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        director.playerQuit(event.getPlayer().getUniqueId());
    }

    @Override
    public void run(String command) {
        // "minecraft:" stops other plugins that own /tp, /title or /kill from taking these over.
        String qualified = command.startsWith(WRAP)
                ? "minecraft:" + WRAP + "minecraft:" + command.substring(WRAP.length())
                : "minecraft:" + command;
        Bukkit.dispatchCommand(silent, qualified);
    }

    @Override
    public List<PlayerState> onlinePlayers() {
        return Bukkit.getOnlinePlayers().stream().map(ParliotPlugin::state).toList();
    }

    @SuppressWarnings("deprecation") // isOnGround is client-reported; good enough to refuse a mid-air start.
    private static PlayerState state(Player p) {
        Location l = p.getLocation();
        GameMode mode = p.getGameMode();
        boolean mortal = mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE;
        boolean danger = mortal && (p.getFireTicks() > 0 || p.isInsideVehicle()
                || !p.isOnGround() && !p.isInWater() && !p.isFlying());
        Pos pos = new Pos(p.getWorld().getKey().toString(), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch());
        return new PlayerState(p.getUniqueId(), p.getName(), pos, mode.name().toLowerCase(Locale.ROOT),
                !p.isDead(), danger);
    }

    @Override
    public boolean teleport(UUID id, Pos pos) {
        Player p = Bukkit.getPlayer(id);
        NamespacedKey key = NamespacedKey.fromString(pos.dimension());
        World world = key == null ? null : Bukkit.getWorld(key);
        return p != null && world != null
                && p.teleport(new Location(world, pos.x(), pos.y(), pos.z(), pos.yaw(), pos.pitch()));
    }

    @Override
    public boolean setGameMode(UUID id, String gameMode) {
        Player p = Bukkit.getPlayer(id);
        if (p == null) return false;
        GameMode mode = GameMode.valueOf(gameMode.toUpperCase(Locale.ROOT));
        p.setGameMode(mode);
        return p.getGameMode() == mode;
    }

    @Override
    public void detachCamera(UUID id) {
        Player p = Bukkit.getPlayer(id);
        if (p != null && p.getGameMode() == GameMode.SPECTATOR) p.setSpectatorTarget(null);
    }

    @Override
    public Path dataDir() {
        return getDataFolder().toPath();
    }

    @Override
    public Path snapshotDir() {
        return dataDir().resolve("pending");
    }

    @Override
    public void log(String message) {
        getLogger().warning(message);
    }
}
