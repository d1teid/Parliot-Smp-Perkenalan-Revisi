package id.parliot.fabric;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import id.parliot.core.Commands;
import id.parliot.core.Director;
import id.parliot.core.MemberStore;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ParliotMod implements ModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("parliot");
    private Director director;
    private Commands commands;

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(this::open);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            if (director != null) director.shutdown();
            director = null;
            commands = null;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (commands != null) commands.tick();
        });
        ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> {
            // Off the server thread the player cannot be moved safely; the next join restores them instead.
            if (director != null && server.isSameThread()) director.playerQuit(listener.player.getUUID());
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(net.minecraft.commands.Commands.literal("parliot")
                        .executes(c -> handle(c.getSource(), ""))
                        .then(net.minecraft.commands.Commands.argument("args", StringArgumentType.greedyString())
                                .suggests(this::suggest)
                                .executes(c -> handle(c.getSource(), StringArgumentType.getString(c, "args"))))));
    }

    private void open(MinecraftServer server) {
        try {
            FabricPlatform platform = new FabricPlatform(server,
                    FabricLoader.getInstance().getConfigDir().resolve("parliot"), LOG);
            director = new Director(platform);
            commands = new Commands(new MemberStore(platform.dataDir()), director);
        } catch (IOException e) {
            LOG.error("Cannot read member data", e);
        }
    }

    private int handle(CommandSourceStack source, String line) {
        if (commands == null) return 0;
        MinecraftServer server = source.getServer();
        String[] args = line.isBlank() ? new String[0] : line.trim().split(" +");
        // Singleplayer needs no cheats. On a dedicated server only the console may manage the show.
        boolean admin = server.isSingleplayer() || source.getPlayer() == null;
        boolean overworld = source.getLevel() == server.overworld();
        commands.execute(args, admin,
                overworld ? source.getPosition().x : 0, overworld ? source.getPosition().z : 0,
                message -> source.sendSuccess(() -> Component.literal(message), false));
        return 1;
    }

    private CompletableFuture<Suggestions> suggest(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        if (commands == null) return builder.buildFuture();
        String typed = builder.getRemaining();
        SuggestionsBuilder word = builder.createOffset(builder.getStart() + typed.lastIndexOf(' ') + 1);
        commands.suggest(typed.split(" ", -1)).forEach(word::suggest);
        return word.buildFuture();
    }
}
