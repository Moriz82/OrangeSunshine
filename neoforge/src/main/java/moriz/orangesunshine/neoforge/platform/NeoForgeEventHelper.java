package moriz.orangesunshine.neoforge.platform;

import java.util.function.Consumer;

import com.mojang.brigadier.CommandDispatcher;

import moriz.orangesunshine.platform.EventHelper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class NeoForgeEventHelper implements EventHelper {
    @Override
    public void onRegisterCommands(Consumer<CommandDispatcher<CommandSourceStack>> callback) {
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> callback.accept(event.getDispatcher()));
    }

    @Override
    public void onServerAboutToStart(Consumer<MinecraftServer> callback) {
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> callback.accept(event.getServer()));
    }

    @Override
    public void onPlayerJoin(Consumer<ServerPlayer> callback) {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> acceptServerPlayer(event.getEntity(), callback));
    }

    @Override
    public void onPlayerRespawnOrChangeDimension(Consumer<ServerPlayer> callback) {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> acceptServerPlayer(event.getEntity(), callback));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> acceptServerPlayer(event.getEntity(), callback));
    }

    /** NeoForge fires {@link PlayerEvent.Clone} at the end of {@code ServerPlayer.restoreFrom}, like Fabric's COPY_FROM. */
    @Override
    public void onPlayerCopy(PlayerCopyCallback callback) {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.Clone event) -> {
            if (event.getOriginal() instanceof ServerPlayer oldPlayer && event.getEntity() instanceof ServerPlayer newPlayer) {
                callback.onCopy(oldPlayer, newPlayer, !event.isWasDeath());
            }
        });
    }

    @Override
    public void onServerTickEnd(Consumer<MinecraftServer> callback) {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> callback.accept(event.getServer()));
    }

    /** {@link OnDatapackSyncEvent#getRelevantPlayers()} gives the joining player, or every player after a reload. */
    @Override
    public void onDatapackSync(Consumer<ServerPlayer> callback) {
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> event.getRelevantPlayers().forEach(callback));
    }

    private static void acceptServerPlayer(Player player, Consumer<ServerPlayer> callback) {
        if (player instanceof ServerPlayer serverPlayer) {
            callback.accept(serverPlayer);
        }
    }
}
