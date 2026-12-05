package moriz.orangesunshine.test;

import java.util.List;

import moriz.orangesunshine.entity.PSTradeOffers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The villager case of the client playtests of both loaders (Plan 3 Task 14): a Dr. Fleur
 * villager stands in front of the player and faces it, with a vanilla farmer beside it for
 * comparison. The shot {@value #CASE} must show the sunflower head (FS 10.2) on Dr. Fleur only.
 */
public final class PlaytestVillagers {
    /** The check name and screenshot of the case. */
    public static final String CASE = "villager_dr_fleur";
    /** Where Dr. Fleur stands: 4 blocks south of the playtest stand, on the flat world's grass. */
    public static final Vec3 DR_FLEUR = new Vec3(0.5, -60, 4.5);
    private static final Vec3 FARMER = new Vec3(-1.5, -60, 4.5);
    /** The player looks at Dr. Fleur's chest, so the whole villager and the petals are in the shot. */
    public static final Vec3 LOOK_AT = DR_FLEUR.add(0, 1.1, 0);
    /** The area around both villagers. */
    private static final AABB AREA = new AABB(DR_FLEUR, FARMER).inflate(2);
    /** Facing north, toward the player. */
    private static final float FACING_NORTH = 180;

    private PlaytestVillagers() {
    }

    /** Spawns Dr. Fleur and the farmer, without AI so they keep still. Run it on the server thread. */
    public static void spawn(ServerLevel level) {
        spawn(level, DR_FLEUR, PSTradeOffers.DR_FLEUR_PROFESSION);
        spawn(level, FARMER, VillagerProfession.FARMER);
    }

    private static void spawn(ServerLevel level, Vec3 pos, ResourceKey<VillagerProfession> profession) {
        Villager villager = EntityType.VILLAGER.create(level, EntitySpawnReason.COMMAND);
        if (villager == null) {
            throw new IllegalStateException("cannot create a villager");
        }
        villager.setVillagerData(villager.getVillagerData().withProfession(level.registryAccess(), profession).withLevel(2));
        villager.setNoAi(true);
        villager.snapTo(pos.x, pos.y, pos.z, FACING_NORTH, 0);
        villager.setYHeadRot(FACING_NORTH);
        villager.setYBodyRot(FACING_NORTH);
        level.addFreshEntity(villager);
    }

    /** Removes the villagers of the case. Run it on the server thread. */
    public static void remove(ServerLevel level) {
        level.getEntitiesOfClass(Villager.class, AREA).forEach(Entity::discard);
    }

    /** True when the client shows Dr. Fleur. Run it on the client thread. */
    public static boolean clientHasDrFleur(ClientLevel level) {
        return !drFleurs(level).isEmpty();
    }

    /** The problems of the client's villagers: exactly one Dr. Fleur. Run it on the client thread. */
    public static List<String> clientProblems(ClientLevel level) {
        int count = drFleurs(level).size();
        return count == 1 ? List.of() : List.of("the client shows " + count + " Dr. Fleur villagers, expected 1");
    }

    private static List<Villager> drFleurs(ClientLevel level) {
        return level.getEntitiesOfClass(Villager.class, AREA,
                villager -> villager.getVillagerData().profession().is(PSTradeOffers.DR_FLEUR_PROFESSION));
    }
}
