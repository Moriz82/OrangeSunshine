package moriz.orangesunshine.test;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

import moriz.orangesunshine.entity.PSTradeOffers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerDataHolder;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The villager cases of the client playtests of both loaders (Plan 3 Task 14), one shot each
 * ({@link #SCENES}):
 * <ul>
 *   <li>{@value #CASE}: a Dr. Fleur villager stands in front of the player and faces it, with a
 *       vanilla farmer beside it for comparison. Both hold an emerald, as while they show a trade.
 *       The shot must show the sunflower head (FS 10.2) on Dr. Fleur only, and the emerald in the
 *       farmer's crossed arms only.</li>
 *   <li>{@value #ZOMBIE_CASE}: a zombie ShmokeStackz and a zombie Dr. Fleur in the same places.
 *       They are vanilla zombie villagers with the profession overlays (ruling P3-R52). A carved
 *       pumpkin keeps them from burning in the daylight. The playtest world is peaceful, which
 *       removes zombies, so the case sets the difficulty to easy until {@link #remove}.</li>
 * </ul>
 */
public final class PlaytestVillagers {
    /** The check name and screenshot of the Dr. Fleur case. */
    public static final String CASE = "villager_dr_fleur";
    /** The check name and screenshot of the zombie villager case. */
    public static final String ZOMBIE_CASE = "zombie_villager_professions";
    /** Where Dr. Fleur stands: 4 blocks south of the playtest stand, on the flat world's grass. */
    public static final Vec3 DR_FLEUR = new Vec3(0.5, -60, 4.5);
    private static final Vec3 FARMER = new Vec3(-1.5, -60, 4.5);
    /** The player looks at Dr. Fleur's chest, so the whole villager and the petals are in the shot. */
    public static final Vec3 LOOK_AT = DR_FLEUR.add(0, 1.1, 0);
    /** The area around both villagers. */
    private static final AABB AREA = new AABB(DR_FLEUR, FARMER).inflate(2);
    /** Facing north, toward the player. */
    private static final float FACING_NORTH = 180;
    /** The difficulty before {@link #spawnZombies}, which {@link #remove} restores. Server thread only. */
    private static Difficulty difficultyBeforeZombies;

    /** One villager case: what the server spawns, when the client shows it, and the client's problems. */
    public record Scene(String name, Consumer<ServerLevel> spawn, Predicate<ClientLevel> shown,
            Function<ClientLevel, List<String>> problems) {
    }

    /** The cases in the order the playtests run them. */
    public static final List<Scene> SCENES = List.of(
            new Scene(CASE, PlaytestVillagers::spawn, PlaytestVillagers::clientHasDrFleur, PlaytestVillagers::clientProblems),
            new Scene(ZOMBIE_CASE, PlaytestVillagers::spawnZombies,
                    level -> zombies(level).size() == 2, PlaytestVillagers::clientZombieProblems));

    private PlaytestVillagers() {
    }

    /** Spawns Dr. Fleur and the farmer, without AI so they keep still. Run it on the server thread. */
    public static void spawn(ServerLevel level) {
        for (Villager villager : List.of(
                place(level, EntityType.VILLAGER, DR_FLEUR, PSTradeOffers.DR_FLEUR_PROFESSION),
                place(level, EntityType.VILLAGER, FARMER, VillagerProfession.FARMER))) {
            villager.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.EMERALD));
        }
    }

    /** Spawns a zombie ShmokeStackz and a zombie Dr. Fleur, without AI. Run it on the server thread. */
    public static void spawnZombies(ServerLevel level) {
        if (difficultyBeforeZombies == null) {
            difficultyBeforeZombies = level.getDifficulty();
        }
        level.getServer().setDifficulty(Difficulty.EASY, true);
        for (ZombieVillager zombie : List.of(
                place(level, EntityType.ZOMBIE_VILLAGER, DR_FLEUR, PSTradeOffers.DR_FLEUR_PROFESSION),
                place(level, EntityType.ZOMBIE_VILLAGER, FARMER, PSTradeOffers.SHMOKESTACKZ_PROFESSION))) {
            zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
        }
    }

    private static <T extends Mob & VillagerDataHolder> T place(ServerLevel level, EntityType<T> type, Vec3 pos,
            ResourceKey<VillagerProfession> profession) {
        T mob = type.create(level, EntitySpawnReason.COMMAND);
        if (mob == null) {
            throw new IllegalStateException("cannot create a " + type);
        }
        VillagerData data = mob.getVillagerData().withProfession(level.registryAccess(), profession).withLevel(2);
        mob.setVillagerData(data);
        mob.setNoAi(true);
        mob.snapTo(pos.x, pos.y, pos.z, FACING_NORTH, 0);
        mob.setYHeadRot(FACING_NORTH);
        mob.setYBodyRot(FACING_NORTH);
        level.addFreshEntity(mob);
        return mob;
    }

    /** Removes the villagers and zombie villagers of the cases. Run it on the server thread. */
    public static void remove(ServerLevel level) {
        level.getEntitiesOfClass(Mob.class, AREA, mob -> mob instanceof VillagerDataHolder).forEach(Entity::discard);
        if (difficultyBeforeZombies != null) {
            level.getServer().setDifficulty(difficultyBeforeZombies, true);
            difficultyBeforeZombies = null;
        }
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

    /** The problems of the client's zombie villagers: one ShmokeStackz and one Dr. Fleur. Run it on the client thread. */
    public static List<String> clientZombieProblems(ClientLevel level) {
        List<String> professions = zombies(level).stream()
                .map(zombie -> zombie.getVillagerData().profession().getRegisteredName()).sorted().toList();
        List<String> expected = List.of("orangesunshine:dr_fleur", "orangesunshine:shmokestackz");
        return professions.equals(expected) ? List.of()
                : List.of("the client shows zombie villagers " + professions + ", expected " + expected);
    }

    private static List<Villager> drFleurs(ClientLevel level) {
        return level.getEntitiesOfClass(Villager.class, AREA,
                villager -> villager.getVillagerData().profession().is(PSTradeOffers.DR_FLEUR_PROFESSION));
    }

    private static List<ZombieVillager> zombies(ClientLevel level) {
        return level.getEntitiesOfClass(ZombieVillager.class, AREA, zombie -> true);
    }
}
