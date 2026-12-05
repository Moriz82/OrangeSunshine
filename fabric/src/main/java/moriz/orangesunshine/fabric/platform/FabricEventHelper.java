package moriz.orangesunshine.fabric.platform;

import java.util.function.Consumer;

import com.mojang.brigadier.CommandDispatcher;

import moriz.orangesunshine.platform.EventHelper;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class FabricEventHelper implements EventHelper {
    @Override
    public void onRegisterCommands(Consumer<CommandDispatcher<CommandSourceStack>> callback) {
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> callback.accept(dispatcher));
    }

    @Override
    public void onServerAboutToStart(Consumer<MinecraftServer> callback) {
        ServerLifecycleEvents.SERVER_STARTING.register(callback::accept);
    }

    @Override
    public void onPlayerJoin(Consumer<ServerPlayer> callback) {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> callback.accept(handler.player));
    }

    @Override
    public void onPlayerRespawnOrChangeDimension(Consumer<ServerPlayer> callback) {
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> callback.accept(newPlayer));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> callback.accept(player));
    }

    @Override
    public void onPlayerCopy(PlayerCopyCallback callback) {
        ServerPlayerEvents.COPY_FROM.register(callback::onCopy);
    }

    @Override
    public void onServerTickEnd(Consumer<MinecraftServer> callback) {
        ServerTickEvents.END_SERVER_TICK.register(callback::accept);
    }

    @Override
    public void onDatapackSync(Consumer<ServerPlayer> callback) {
        ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS.register((player, joined) -> callback.accept(player));
    }
}
