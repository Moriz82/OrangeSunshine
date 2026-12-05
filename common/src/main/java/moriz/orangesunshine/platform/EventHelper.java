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

    /**
     * Runs when the game copies a player into a new player object ({@code ServerPlayer.restoreFrom},
     * called by {@code PlayerList.respawn}). {@code alive} is true when the player leaves the End
     * and false when the player respawns after death. It runs before the respawn callback of
     * {@link #onPlayerRespawnOrChangeDimension}.
     */
    void onPlayerCopy(PlayerCopyCallback callback);

    void onServerTickEnd(Consumer<MinecraftServer> callback);

    /**
     * Runs for each player that needs the server's data pack contents: once for a joining player
     * (in {@code PlayerList.placeNewPlayer}, before the vanilla recipes are sent) and once for every
     * online player after a successful data pack reload. The server's reload listeners have applied
     * the new data by then. Fabric uses {@code ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS},
     * NeoForge {@code OnDatapackSyncEvent}.
     */
    void onDatapackSync(Consumer<ServerPlayer> callback);

    @FunctionalInterface
    interface PlayerCopyCallback {
        void onCopy(ServerPlayer oldPlayer, ServerPlayer newPlayer, boolean alive);
    }
}
