package moriz.orangesunshine.test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.config.SubstanceConfig;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.entity.drug.type.SimpleDrug;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.network.MsgDrugProperties;
import moriz.orangesunshine.platform.NetworkHelper;
import moriz.orangesunshine.platform.Services;
import moriz.orangesunshine.substance.DoseEngine;
import moriz.orangesunshine.substance.DoseLookup;
import moriz.orangesunshine.substance.Phase;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.Route;
import moriz.orangesunshine.substance.SubstanceIndex;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.SubstanceState;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;

/**
 * GameTests for the per-player substance state (Plan 3 Task 3): doses through {@link DoseEngine},
 * change-only sync (FS 3.4), death and respawn, and the saved state (legacy R drug map, dormant
 * entries). The mock players are not in the player list, so the server does not tick or sync them:
 * each test ticks with {@link DoseEngine#tickPlayer} and sends with {@link DrugProperties#syncIfDirty},
 * as the server tick end does.
 */
final class DoseTests {
    static final String SYNC_ON_CHANGE = "dose_syncs_only_on_change";
    static final String RAPID_REDOSE = "rapid_redose_sends_only_tier_changes";
    static final String RESPAWN = "respawn_clears_doses_keeps_tolerance";
    static final String LEGACY = "legacy_drug_state_migrates";
    static final String LEGACY_SAME_SUBSTANCE = "legacy_drugs_of_one_substance_all_stop";
    static final String UNKNOWN_KEPT = "unknown_substance_in_saved_state_is_kept";
    static final String SECONDARY = "apply_dose_also_doses_secondary";
    static final String UNITS_WITHIN_TIER = "dose_syncs_units_within_tier";

    /** The key of the drug state in the player data ({@code MixinPlayerEntity}). */
    private static final String PLAYER_DATA_KEY = "orangesunshine_drug_properties";

    private DoseTests() {
    }

    private static int index(String path) {
        return SubstanceManager.current().indexOf(OrangeSunshine.id(path));
    }

    private static DoseLookup dose(String substance, Route route, PotencyTier tier) {
        return new DoseLookup(index(substance), route, tier, List.of());
    }

    static ServerPlayer mockPlayer(GameTestHelper helper) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-dose"), false);
        return new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
    }

    private static SubstanceState state(Player player) {
        return DrugProperties.of(player).getSubstances();
    }

    /** The substance state in a sent payload, read with the server's index. */
    static SubstanceState received(MsgDrugProperties message) {
        SubstanceState state = new SubstanceState();
        state.fromNbt(message.compound().getCompoundOrEmpty("substances"), SubstanceManager.current());
        return state;
    }

    /** Runs {@code body} with a {@link RecordingNetworkHelper} installed and returns it. */
    private static RecordingNetworkHelper recording(Runnable body) {
        NetworkHelper network = Services.network();
        RecordingNetworkHelper recorder = new RecordingNetworkHelper(network);
        Services.overrideForTest(NetworkHelper.class, recorder);
        try {
            body.run();
        } finally {
            Services.overrideForTest(NetworkHelper.class, network);
        }
        return recorder;
    }

    /** One server tick of the mock player's substances, then the end-of-tick sync. */
    private static void serverTick(ServerPlayer player) {
        DoseEngine.tickPlayer(player);
        DrugProperties.of(player).syncIfDirty();
    }

    /** FS 3.4: a dose sends the state once. Ticks inside the onset change no tier or phase and send nothing. */
    static void doseSyncsOnlyOnChange(GameTestHelper helper) {
        ServerPlayer player = mockPlayer(helper);
        int cannabis = index("cannabis");
        RecordingNetworkHelper recorder = recording(() -> {
            DoseEngine.applyDose(player, dose("cannabis", Route.SMOKED, PotencyTier.LIGHT));
            for (int i = 0; i < 10; i++) {
                serverTick(player);
            }
        });
        helper.assertValueEqual(Phase.ONSET, state(player).phase(cannabis), "cannabis phase after 10 ticks");
        List<MsgDrugProperties> sent = recorder.sentTo(player, MsgDrugProperties.class);
        helper.assertValueEqual(1, sent.size(), "MsgDrugProperties payloads for one dose and 10 onset ticks");
        helper.assertValueEqual(Optional.of(PotencyTier.LIGHT), received(sent.get(0)).tier(cannabis), "cannabis tier in the payload");
        helper.succeed();
    }

    /**
     * Review Focus 4: five doses in one tick send one payload. Units stay capped (FS 3.1), and a dose
     * that the cap absorbs sends nothing, so redose spam sends no payload per tick. A dose that
     * changes the units sends them even inside a tier band (Plan 3 Task 4, note 8b: the client's
     * intensity ramp reads units), so 64 heavy doses send one payload per dose until the cap.
     */
    static void rapidRedoseSendsOnlyTierChanges(GameTestHelper helper) {
        ServerPlayer player = mockPlayer(helper);
        int cannabis = index("cannabis");
        RecordingNetworkHelper first = recording(() -> {
            for (int i = 0; i < 5; i++) {
                DoseEngine.applyDose(player, dose("cannabis", Route.SMOKED, PotencyTier.LIGHT));
            }
            serverTick(player);
        });
        List<MsgDrugProperties> sent = first.sentTo(player, MsgDrugProperties.class);
        helper.assertValueEqual(1, sent.size(), "MsgDrugProperties payloads for five doses in one tick");
        helper.assertValueEqual(Optional.of(PotencyTier.COMMON), received(sent.get(0)).tier(cannabis), "cannabis tier in the payload");

        RecordingNetworkHelper second = recording(() -> {
            DoseEngine.applyDose(player, dose("cannabis", Route.SMOKED, PotencyTier.THRESHOLD));
            serverTick(player);
        });
        helper.assertValueEqual(1, second.sentTo(player, MsgDrugProperties.class).size(),
                "MsgDrugProperties payloads for a dose that keeps the common tier and adds units");

        // The 64 doses pass the smoker's cough line (judgment call 20). This mock player has no
        // connection, so the Slowness packet of a random cough would throw: the cough is off here.
        SubstanceConfig substances = OrangeSunshine.getConfig().balancing.substances;
        boolean cough = substances.smokersCough;
        substances.smokersCough = false;
        RecordingNetworkHelper spam;
        try {
            spam = recording(() -> {
                for (int i = 0; i < 64; i++) {
                    DoseEngine.applyDose(player, dose("cannabis", Route.SMOKED, PotencyTier.HEAVY));
                    serverTick(player);
                }
            });
        } finally {
            substances.smokersCough = cough;
        }
        helper.assertValueEqual(3, spam.sentTo(player, MsgDrugProperties.class).size(),
                "MsgDrugProperties payloads for 64 heavy doses on 64 ticks (5.5 to 15.5, 25.5 and 30 units, then capped)");
        helper.assertValueEqual(SubstanceState.MAX_UNITS, state(player).effectiveUnits(cannabis), "capped cannabis units");
        helper.succeed();
    }

    /**
     * Note 8b: a dose that changes the units inside a tier band is sent, so the client's intensity
     * ramp (FS 3.1, which reads units) matches the server between tier and phase changes.
     */
    static void doseSyncsUnitsWithinTier(GameTestHelper helper) {
        ServerPlayer player = mockPlayer(helper);
        int cannabis = index("cannabis");
        recording(() -> {
            DoseEngine.applyDose(player, dose("cannabis", Route.SMOKED, PotencyTier.LIGHT));
            serverTick(player);
        });
        RecordingNetworkHelper redose = recording(() -> {
            DoseEngine.applyDose(player, dose("cannabis", Route.SMOKED, PotencyTier.THRESHOLD));
            serverTick(player);
        });
        List<MsgDrugProperties> sent = redose.sentTo(player, MsgDrugProperties.class);
        helper.assertValueEqual(1, sent.size(), "MsgDrugProperties payloads for a threshold dose inside the light band");
        SubstanceState received = received(sent.get(0));
        helper.assertValueEqual(Optional.of(PotencyTier.LIGHT), received.tier(cannabis), "cannabis tier in the payload");
        helper.assertValueEqual(1.5f, received.effectiveUnits(cannabis), "cannabis units in the payload");
        helper.succeed();
    }

    /**
     * Review Focus 3: the copy of a dead player clears the doses and keeps the tolerance. The respawn
     * hook delivers this state to the client; {@code PSGameTests.drugStateSurvivesRespawn} checks that
     * payload in a real respawn (ruling P3-R13).
     */
    static void respawnClearsDosesKeepsTolerance(GameTestHelper helper) {
        ServerPlayer old = mockPlayer(helper);
        ServerPlayer respawned = mockPlayer(helper);
        int lsd = index("lsd");
        long time = helper.getLevel().getGameTime();
        DoseEngine.applyDose(old, dose("lsd", Route.SUBLINGUAL, PotencyTier.COMMON));
        state(old).setTolerance(lsd, 0.4f, time);

        DrugProperties.of(respawned).copyFrom(DrugProperties.of(old), false);
        SubstanceState state = state(respawned);
        helper.assertValueEqual(0f, state.effectiveUnits(lsd), "lsd units after death");
        helper.assertValueEqual(Phase.NONE, state.phase(lsd), "lsd phase after death");
        helper.assertValueEqual(0.4f, state.tolerance(lsd, time), "lsd tolerance after death");
        helper.assertValueEqual(Phase.ONSET, state(old).phase(lsd), "the old player keeps its doses");
        helper.succeed();
    }

    private static CompoundTag legacyDrug(double value) {
        CompoundTag drug = new CompoundTag();
        drug.putDouble("effect", value);
        drug.putDouble("effectActive", value);
        drug.putBoolean("locked", false);
        drug.putInt("ticksActive", 0);
        return drug;
    }

    private static Player load(GameTestHelper helper, CompoundTag drugState) {
        CompoundTag playerData = new CompoundTag();
        playerData.put(PLAYER_DATA_KEY, drugState);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), playerData));
        return player;
    }

    /** The substances of the server's index that are dosed in {@code state}. */
    static int activeSubstances(SubstanceState state) {
        int active = 0;
        for (int i = 0; i < SubstanceManager.current().size(); i++) {
            if (state.phase(i) != Phase.NONE) {
                active++;
            }
        }
        return active;
    }

    /**
     * Review Focus 1: an R save holds the drug map {@code Drugs} and no substance state. Each active
     * drug id becomes one common dose of its substance through the FS 14 substance aliases
     * ({@code coccaine} is cocaine, the L16 id {@code weed} is cannabis). An inactive drug and a
     * game-only state dose nothing. A migrated old drug (mdma) stops; a game-only state (warmth)
     * keeps its value. The migrated state saves as substances and does not migrate twice.
     */
    static void legacyDrugStateMigrates(GameTestHelper helper) {
        CompoundTag drugs = new CompoundTag();
        drugs.put("orangesunshine:coccaine", legacyDrug(0.5));
        drugs.put("orangesunshine:weed", legacyDrug(0.5));
        drugs.put("orangesunshine:lsd", legacyDrug(0));
        drugs.put("orangesunshine:warmth", legacyDrug(0.5));
        drugs.put("orangesunshine:mdma", legacyDrug(0.5));
        CompoundTag drugState = new CompoundTag();
        drugState.put("Drugs", drugs);

        SubstanceState state = state(load(helper, drugState));
        helper.assertValueEqual(Optional.of(PotencyTier.COMMON), state.tier(index("cocaine")), "cocaine tier from coccaine");
        helper.assertValueEqual(Phase.ONSET, state.phase(index("cocaine")), "cocaine phase from coccaine");
        helper.assertValueEqual(Optional.of(PotencyTier.COMMON), state.tier(index("cannabis")), "cannabis tier from weed");
        helper.assertValueEqual(Phase.NONE, state.phase(index("lsd")), "lsd phase from an inactive drug");
        helper.assertValueEqual(3, activeSubstances(state), "active substances after the migration");

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        DrugProperties.of(player).fromNbt(drugState);
        // Final review A M-2: the migrated old drug stops, so its old effects do not run next to the dose.
        helper.assertValueEqual(0d, DrugProperties.of(player).getDrug(DrugType.MDMA).getActiveValue(), "the old mdma drug after the migration");
        helper.assertValueEqual(0.5d, DrugProperties.of(player).getDrug(DrugType.WARMTH).getActiveValue(), "the game-only warmth state after the migration");
        CompoundTag saved = DrugProperties.of(player).toNbt();
        helper.assertTrue(saved.contains("substances"), "the migrated state saves as substances");
        SubstanceState reloaded = state(load(helper, saved));
        helper.assertValueEqual(3f, reloaded.effectiveUnits(index("cocaine")), "cocaine units after saving and loading again");
        helper.succeed();
    }

    /**
     * Plan 3 final fix wave re-review (final review A M-2): an old save holds two active drug ids that
     * name one substance ({@code red_shrooms} and {@code brown_shrooms} are psilocybin). The substance
     * gets one common dose, and both old drugs stop, so neither runs its old effects next to the dose.
     */
    static void legacyDrugsOfOneSubstanceAllStop(GameTestHelper helper) {
        CompoundTag drugs = new CompoundTag();
        drugs.put("orangesunshine:red_shrooms", legacyDrug(0.5));
        drugs.put("orangesunshine:brown_shrooms", legacyDrug(0.5));
        CompoundTag drugState = new CompoundTag();
        drugState.put("Drugs", drugs);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        DrugProperties properties = DrugProperties.of(player);
        properties.fromNbt(drugState);
        SubstanceState state = properties.getSubstances();
        helper.assertValueEqual(PotencyTier.COMMON.units(), state.units(index("psilocybin")), "psilocybin units: one common dose for both ids");
        helper.assertValueEqual(1, activeSubstances(state), "active substances after the migration");
        for (DrugType type : List.of(DrugType.RED_SHROOMS, DrugType.BROWN_SHROOMS)) {
            helper.assertValueEqual(0d, properties.getDrug(type).getActiveValue(), "the old " + type.id() + " drug after the migration");
            helper.assertValueEqual(0d, ((SimpleDrug) properties.getDrug(type)).getDesiredValue(), "the old " + type.id() + " desired value after the migration");
        }
        helper.succeed();
    }

    /**
     * Review Focus 2: a saved substance that is not loaded stays dormant and is saved again
     * unchanged, next to a known substance.
     */
    static void unknownSubstanceInSavedStateIsKept(GameTestHelper helper) {
        CompoundTag removed = new CompoundTag();
        removed.putFloat("units", 6f);
        removed.putString("phase", "peak");
        removed.putInt("ticks_in_phase", 40);
        removed.putString("route", "oral");
        removed.putFloat("tolerance", 0.2f);
        CompoundTag cocaine = new CompoundTag();
        cocaine.putFloat("units", 3f);
        cocaine.putString("phase", "onset");
        cocaine.putInt("ticks_in_phase", 5);
        cocaine.putString("route", "insufflated");
        CompoundTag entries = new CompoundTag();
        entries.put("orangesunshine:removed_one", removed.copy());
        entries.put("orangesunshine:cocaine", cocaine);
        CompoundTag substances = new CompoundTag();
        substances.putLong("tolerance_time", helper.getLevel().getGameTime());
        substances.put("entries", entries);
        CompoundTag drugState = new CompoundTag();
        drugState.put("substances", substances);

        helper.assertValueEqual(-1, SubstanceManager.current().indexOf(OrangeSunshine.id("removed_one")), "removed_one is not loaded");
        Player player = load(helper, drugState);
        helper.assertValueEqual(Phase.ONSET, state(player).phase(index("cocaine")), "cocaine phase after load");
        CompoundTag saved = DrugProperties.of(player).toNbt();
        helper.assertValueEqual(removed, saved.getCompoundOrEmpty("substances").getCompoundOrEmpty("entries")
                .getCompoundOrEmpty("orangesunshine:removed_one"), "dormant removed_one after saving");
        CompoundTag savedTwice = DrugProperties.of(load(helper, saved)).toNbt();
        helper.assertValueEqual(removed, savedTwice.getCompoundOrEmpty("substances").getCompoundOrEmpty("entries")
                .getCompoundOrEmpty("orangesunshine:removed_one"), "dormant removed_one after a second save");
        helper.succeed();
    }

    /** Ruling P3-R9: a use with secondary doses applies each of them as a normal dose on its resolved route. */
    static void applyDoseAlsoDosesSecondary(GameTestHelper helper) {
        SubstanceIndex index = SubstanceManager.current();
        ServerPlayer vaper = mockPlayer(helper);
        DoseEngine.applyDose(vaper, index.forItem(new ItemStack(PSItems.SOURIN_AIR), ItemStack.EMPTY).orElseThrow());
        SubstanceState vaped = state(vaper);
        helper.assertValueEqual(Optional.of(PotencyTier.LIGHT), vaped.tier(index("nicotine")), "nicotine tier from sourin_air");
        helper.assertValueEqual(Route.SMOKED, vaped.route(index("nicotine")), "nicotine route from sourin_air");
        helper.assertValueEqual(Optional.of(PotencyTier.THRESHOLD), vaped.tier(index("caffeine")), "caffeine tier from sourin_air");
        helper.assertValueEqual(Route.ORAL, vaped.route(index("caffeine")), "caffeine route from sourin_air");
        helper.assertValueEqual(Phase.ONSET, vaped.phase(index("caffeine")), "caffeine phase from sourin_air");

        ServerPlayer smoker = mockPlayer(helper);
        DoseEngine.applyDose(smoker, index.forItem(new ItemStack(PSItems.PEYOTE_JOINT), ItemStack.EMPTY).orElseThrow());
        SubstanceState smoked = state(smoker);
        helper.assertValueEqual(Optional.of(PotencyTier.LIGHT), smoked.tier(index("mescaline")), "mescaline tier from peyote_joint");
        helper.assertValueEqual(Optional.of(PotencyTier.THRESHOLD), smoked.tier(index("nicotine")), "nicotine tier from peyote_joint");
        helper.assertValueEqual(Route.SMOKED, smoked.route(index("nicotine")), "nicotine route from peyote_joint");
        helper.succeed();
    }
}
