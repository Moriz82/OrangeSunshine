package moriz.orangesunshine.platform;

import java.util.function.Consumer;

import com.mojang.brigadier.CommandDispatcher;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public interface EventHelper {
    void onRegisterCommands(Consumer<CommandDispatcher<CommandSourceStack>> callback);

    /**
     * Runs after the data packs and registries are loaded, before any level is loaded.
     */
    void onServerAboutToStart(Consumer<MinecraftServer> callback);

    void onPlayerJoin(Consumer<ServerPlayer> callback);

    void onPlayerRespawnOrChangeDimension(Consumer<ServerPlayer> callback);

    void onServerTickEnd(Consumer<MinecraftServer> callback);
}
