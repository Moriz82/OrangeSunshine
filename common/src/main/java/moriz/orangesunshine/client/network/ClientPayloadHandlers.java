package moriz.orangesunshine.client.network;

import java.util.Optional;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.hallucination.AbstractEntityHallucination;
import moriz.orangesunshine.network.MsgDrugProperties;
import moriz.orangesunshine.network.MsgHallucinate;
import moriz.orangesunshine.network.MsgSubstanceDefinitions;
import moriz.orangesunshine.substance.SubstanceManager;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

/**
 * Client-side handlers for the payloads that {@link moriz.orangesunshine.network.Channel} registers.
 * Client-only: the loaders call these on the client thread, and the dedicated server never loads
 * this class.
 */
public final class ClientPayloadHandlers {
    private ClientPayloadHandlers() {
    }

    public static void onDrugProperties(MsgDrugProperties message) {
        findEntity(message.entityId()).flatMap(DrugProperties::of).ifPresentOrElse(properties -> {
            OrangeSunshine.LOGGER.debug("[OrangeSunshine] S2C drug state for entity {} ({} keys)",
                    message.entityId(), message.compound().size());
            properties.acceptSync(message.compound());
        }, () -> OrangeSunshine.LOGGER.debug("[OrangeSunshine] S2C drug state for unknown entity {}", message.entityId()));
    }

    public static void onHallucinate(MsgHallucinate message) {
        findEntity(message.entityId()).flatMap(DrugProperties::of).ifPresent(properties -> {
            if (properties.getHallucinations().getEntities().addHallucination(message.hallucinationId(), true) instanceof AbstractEntityHallucination hallucination) {
                message.position().map(BlockPos::getCenter).ifPresent(hallucination.getEntity()::setPos);
            }
        });
    }

    public static void onSubstanceDefinitions(MsgSubstanceDefinitions message) {
        SubstanceManager.acceptFromServer(message.substances(), message.timeScale(), message.minActiveTicks(),
                message.breakthroughs());
        OrangeSunshine.LOGGER.debug("[OrangeSunshine] S2C substance definitions ({} substances)", message.substances().size());
    }

    /** The local player is matched by id first, so the lookup also works before it is in the level. */
    private static Optional<Entity> findEntity(int entityId) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null && client.player.getId() == entityId) {
            return Optional.of(client.player);
        }
        return client.level == null ? Optional.empty() : Optional.ofNullable(client.level.getEntity(entityId));
    }
}
