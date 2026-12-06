package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.PSDamageTypes;
import moriz.orangesunshine.config.SeizureConfig;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.effect.MutableEffectIntensities;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.entity.drug.type.SimpleDrug;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.substance.ConsequenceState;
import moriz.orangesunshine.substance.ConsequenceState.Channel;
import moriz.orangesunshine.substance.ConsequenceTicker;
import moriz.orangesunshine.substance.DoseEngine;
import moriz.orangesunshine.substance.DoseLookup;
import moriz.orangesunshine.substance.Phase;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.Route;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.SubstanceState;
import moriz.orangesunshine.substance.effect.SubstanceServerSource;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;

/**
 * GameTests for what happens around a dose (Plan 3 Task 6): cross-tolerance, interactions,
 * overdose, seizures, craving and the antidotes. The server does not tick the mock players'
 * drug state, so each test runs the engine with {@link DoseEngine#tickPlayer} in a loop inside one
 * game tick, as {@link EffectSourceTests} does. The consequence counters count engine ticks, so
 * the loop stands for real server ticks. Tests that deal damage or add mob effects need a player
 * with a connection ({@link RegistryCoverageTests.MockServerPlayer}).
 */
final class ConsequenceTests {
    static final String CROSS_TOLERANCE = "cross_tolerance_reduces_mushrooms";
    static final String DANGEROUS_PAIR = "dangerous_pair_deals_respiratory_damage";
    static final String OPIOID_OVERDOSE = "opioid_overdose_line";
    static final String PSYCHEDELICS = "classic_psychedelics_never_deal_overdose_damage";
    static final String CRAVING = "drug_wear_off_shows_craving";
    static final String SEIZURE = "seizure_triggers_at_heavy_flakka";
    static final String NALOXONE = "naloxone_clears_opioids";
    static final String FUROSEMIDE = "furosemide_flushes_stomach";
    static final String UNSAFE_VOMITS = "unsafe_pair_vomits_never_kill";
    static final String REAL_TICKS = "dangerous_pair_hurts_on_server_ticks";
    static final String STIMULANT_WAKES = "stimulant_clears_sleep_deprivation_on_server";
    static final String AFTER_EFFECTS_SAFE = "after_effects_carry_no_risk";

    /** An upper bound for running a timeline to its end in an engine loop. */
    private static final int MAX_ENGINE_TICKS = 200_000;
    /** The vanilla client load timeout of a new connection (ServerGamePacketListenerImpl). */
    private static final int CLIENT_LOAD_TICKS = 60;

    private ConsequenceTests() {
    }

    private static int index(String path) {
        return SubstanceManager.current().indexOf(OrangeSunshine.id(path));
    }

    /** One dose of {@code substance} at {@code tier} on its first route. */
    private static void dose(ServerPlayer player, String substance, PotencyTier tier) {
        int s = index(substance);
        Route route = SubstanceManager.current().get(s).routes().get(0).route();
        DoseEngine.applyDose(player, new DoseLookup(s, route, tier, List.of()));
    }

    private static SubstanceState state(ServerPlayer player) {
        return DrugProperties.of(player).getSubstances();
    }

    private static ConsequenceState consequences(ServerPlayer player) {
        return DrugProperties.of(player).getConsequences();
    }

    private static void engineTicks(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) {
            DoseEngine.tickPlayer(player);
        }
    }

    /** Puts the dose at the last tick of its offset and runs the engine until the timeline ends. */
    private static void wearOffAndFinish(GameTestHelper helper, ServerPlayer player, int s) {
        SubstanceState state = state(player);
        state.setPhaseForTest(s, Phase.OFFSET, state.phaseTicks(s)[3] - 1);
        finish(helper, player, s);
    }

    /** Runs the engine until the timeline of {@code s} ends. */
    private static void finish(GameTestHelper helper, ServerPlayer player, int s) {
        SubstanceState state = state(player);
        for (int i = 0; i < MAX_ENGINE_TICKS && state.phase(s) != Phase.NONE; i++) {
            DoseEngine.tickPlayer(player);
        }
        helper.assertValueEqual(Phase.NONE, state.phase(s), "phase after the timeline end");
    }

    /** A joined mock player (it has a connection, so it can take damage and mob effects), reset. */
    private static RegistryCoverageTests.MockServerPlayer joined(GameTestHelper helper) {
        RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper);
        // The server waits for a new client to load; the player is invulnerable until then.
        for (int i = 0; i < CLIENT_LOAD_TICKS && !mock.player().connection.hasClientLoaded(); i++) {
            mock.player().connection.tickClientLoadTimeout();
        }
        ItemDoseTests.reset(mock.player());
        return mock;
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = DoseTests.mockPlayer(helper);
        ItemDoseTests.reset(player);
        return player;
    }

    /** A mock player that records its action-bar messages. */
    private static ServerPlayer recordingPlayer(GameTestHelper helper, List<Component> overlay) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-consequence"), false);
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public void displayClientMessage(Component message, boolean actionBar) {
                if (actionBar) {
                    overlay.add(message);
                }
            }
        };
        ItemDoseTests.reset(player);
        return player;
    }

    static long countKey(List<Component> messages, String key) {
        return messages.stream()
                .filter(message -> message.getContents() instanceof TranslatableContents translatable && translatable.getKey().equals(key))
                .count();
    }

    private static MutableEffectIntensities serverFrame(ServerPlayer player) {
        MutableEffectIntensities sink = new MutableEffectIntensities();
        new SubstanceServerSource().write(player, sink);
        return sink;
    }

    private static void assertLastDamage(GameTestHelper helper, ServerPlayer player, String what) {
        helper.assertTrue(player.getHealth() < player.getMaxHealth(), what + ": health dropped, got " + player.getHealth());
        DamageSource last = player.getLastDamageSource();
        helper.assertTrue(last != null && last.is(PSDamageTypes.RESPIRATORY_FAILURE),
                what + ": last damage is respiratory_failure, got " + (last == null ? "none" : last.typeHolder().getRegisteredName()));
    }

    /** FS 4.4: a finished LSD dose gives psilocybin half its tolerance gain, so a common psilocybin dose is weaker. */
    static void crossToleranceReducesMushrooms(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        SubstanceState state = state(player);
        int lsd = index("lsd");
        int psilocybin = index("psilocybin");
        dose(player, "lsd", PotencyTier.COMMON);
        wearOffAndFinish(helper, player, lsd);
        long time = helper.getLevel().getGameTime();
        helper.assertTrue(state.tolerance(lsd, time) > 0f, "lsd tolerance after the dose, got " + state.tolerance(lsd, time));
        helper.assertTrue(state.tolerance(psilocybin, time) > 0f, "psilocybin cross-tolerance, got " + state.tolerance(psilocybin, time));
        dose(player, "psilocybin", PotencyTier.COMMON);
        helper.assertTrue(state.effectiveUnits(psilocybin) < PotencyTier.COMMON.units(),
                "psilocybin effective units below 3, got " + state.effectiveUnits(psilocybin));
        helper.succeed();
    }

    /** FS 4.5: alcohol and morphine at strong are a dangerous depressant pair, which deals respiratory_failure. */
    static void dangerousPairDealsRespiratoryDamage(GameTestHelper helper) {
        try (RegistryCoverageTests.MockServerPlayer mock = joined(helper)) {
            ServerPlayer player = mock.player();
            dose(player, "alcohol", PotencyTier.STRONG);
            dose(player, "morphine", PotencyTier.STRONG);
            engineTicks(player, ConsequenceTicker.DANGEROUS_DAMAGE_INTERVAL - 1);
            helper.assertValueEqual(player.getMaxHealth(), player.getHealth(), "health before the first interval ends");
            engineTicks(player, 1);
            assertLastDamage(helper, player, "alcohol and morphine at strong");
        }
        helper.succeed();
    }

    /**
     * Ruling P3-R61: interactions, overdose and seizure rolls count a substance only from its onset
     * through its offset. Two strong spirits in their after-effects plus a strong morphine dose deal
     * no Dangerous damage, no blackout and no interaction nausea. An alcohol overdose and heavy flakka
     * in their after-effects do nothing either. The mirror case: the same spirits in their offset
     * still hurt with morphine.
     */
    static void afterEffectsCarryNoRisk(GameTestHelper helper) {
        SeizureConfig config = OrangeSunshine.getConfig().balancing.seizure;
        float chance = config.chancePerSecond;
        config.chancePerSecond = 1f;
        try (RegistryCoverageTests.MockServerPlayer mock = joined(helper)) {
            ServerPlayer player = mock.player();
            int alcohol = index("alcohol");
            int flakka = index("flakka");

            dose(player, "alcohol", PotencyTier.STRONG);
            dose(player, "alcohol", PotencyTier.STRONG);
            state(player).setPhaseForTest(alcohol, Phase.AFTER, 0);
            dose(player, "morphine", PotencyTier.STRONG);
            assertNoConsequence(helper, player, ConsequenceTicker.BLACKOUT_INTERVAL + 1, "spirits in after-effects with strong morphine");

            ItemDoseTests.reset(player);
            dose(player, "alcohol", PotencyTier.HEAVY);
            dose(player, "alcohol", PotencyTier.HEAVY);
            state(player).setPhaseForTest(alcohol, Phase.AFTER, 0);
            assertNoConsequence(helper, player, ConsequenceTicker.OVERDOSE_DAMAGE_INTERVAL * 2, "alcohol past its overdose line in after-effects");

            ItemDoseTests.reset(player);
            dose(player, "flakka", PotencyTier.HEAVY);
            state(player).setPhaseForTest(flakka, Phase.AFTER, 0);
            assertNoConsequence(helper, player, 100, "heavy flakka in after-effects");

            ItemDoseTests.reset(player);
            config.chancePerSecond = chance;
            dose(player, "alcohol", PotencyTier.STRONG);
            dose(player, "alcohol", PotencyTier.STRONG);
            state(player).setPhaseForTest(alcohol, Phase.OFFSET, 0);
            dose(player, "morphine", PotencyTier.STRONG);
            engineTicks(player, ConsequenceTicker.DANGEROUS_DAMAGE_INTERVAL);
            assertLastDamage(helper, player, "spirits in their offset with strong morphine");
        } finally {
            config.chancePerSecond = chance;
        }
        helper.succeed();
    }

    /** Runs {@code ticks} engine ticks and asserts full health and no interaction, blackout, respiratory or seizure channel on each. */
    private static void assertNoConsequence(GameTestHelper helper, ServerPlayer player, int ticks, String what) {
        ConsequenceState consequences = consequences(player);
        for (int i = 0; i < ticks; i++) {
            DoseEngine.tickPlayer(player);
            for (Channel channel : new Channel[] {Channel.INTERACTION_NAUSEA, Channel.INTERACTION_ANXIETY, Channel.BLACKOUT,
                    Channel.RESPIRATORY, Channel.SEIZURE}) {
                helper.assertValueEqual(0f, consequences.value(channel), what + ": " + channel + " at tick " + i);
            }
        }
        helper.assertValueEqual(player.getMaxHealth(), player.getHealth(), what + ": health");
    }

    /**
     * FS 4.5, ruling P3-R19: an Unsafe pair (alcohol and cocaine at common) held for more vomit
     * intervals than the over-eating limit (16 vomits) leaves the player alive and unhurt. A vomit
     * that a substance causes never counts toward the over-eating death.
     */
    static void unsafePairVomitsNeverKill(GameTestHelper helper) {
        try (RegistryCoverageTests.MockServerPlayer mock = joined(helper)) {
            ServerPlayer player = mock.player();
            SubstanceState state = state(player);
            int alcohol = index("alcohol");
            int cocaine = index("cocaine");
            dose(player, "alcohol", PotencyTier.COMMON);
            dose(player, "cocaine", PotencyTier.COMMON);
            helper.assertFalse(player.hasEffect(MobEffects.NAUSEA), "no vomit before the first interval");
            int vomits = 20;
            for (int v = 0; v < vomits; v++) {
                for (int t = 0; t < ConsequenceTicker.UNSAFE_VOMIT_INTERVAL; t++) {
                    // Hold both doses at their peak, so the pair stays active.
                    state.setPhaseForTest(alcohol, Phase.PEAK, 0);
                    state.setPhaseForTest(cocaine, Phase.PEAK, 0);
                    DoseEngine.tickPlayer(player);
                }
                helper.assertTrue(player.hasEffect(MobEffects.NAUSEA), "vomit " + (v + 1) + " happened");
                helper.assertTrue(player.isAlive(), "alive after vomit " + (v + 1));
            }
            helper.assertValueEqual(player.getMaxHealth(), player.getHealth(), "health after " + vomits + " unsafe vomits");
        }
        helper.succeed();
    }

    /**
     * FS 4.8: sleep deprivation keeps its existing behaviour, where caffeine or cocaine above 0.1
     * resets it to 0. Only the client drives the old caffeine and cocaine drugs from the substances
     * ({@code LegacyDrugBridge}, ruling P3-R14), so the server must read the substances itself, or
     * the client clears the state and the server keeps it (the Task 17 common-mods playtest found
     * that mismatch). Without a stimulant the state stays (the game rule is off).
     */
    static void stimulantClearsSleepDeprivationOnServer(GameTestHelper helper) {
        for (String substance : List.of("caffeine", "cocaine")) {
            ServerPlayer player = player(helper);
            DrugProperties properties = DrugProperties.of(player);
            SimpleDrug sleep = (SimpleDrug) properties.getDrug(DrugType.SLEEP_DEPRIVATION);
            sleep.setDesiredValue(1);
            sleep.setActiveValue(1);
            sleep.update(properties);
            helper.assertTrue(sleep.getDesiredValue() == 1, "sleep deprivation without a stimulant: expected 1, got " + sleep.getDesiredValue());
            dose(player, substance, PotencyTier.HEAVY);
            state(player).setPhaseForTest(index(substance), Phase.PEAK, 0);
            sleep.update(properties);
            helper.assertTrue(sleep.getDesiredValue() == 0, "sleep deprivation on the server at the " + substance
                    + " peak: expected 0, got " + sleep.getDesiredValue());
        }
        // The boundary: a light caffeine dose at the last tick of its offset drives the old drug
        // above 0 but not above 0.1, so the state stays.
        ServerPlayer player = player(helper);
        DrugProperties properties = DrugProperties.of(player);
        SimpleDrug sleep = (SimpleDrug) properties.getDrug(DrugType.SLEEP_DEPRIVATION);
        sleep.setDesiredValue(1);
        sleep.setActiveValue(1);
        dose(player, "caffeine", PotencyTier.LIGHT);
        int caffeine = index("caffeine");
        SubstanceState state = state(player);
        state.setPhaseForTest(caffeine, Phase.OFFSET, state.phaseTicks(caffeine)[3] - 1);
        float drive = properties.legacyDrive(DrugType.CAFFEINE);
        helper.assertTrue(drive > 0 && drive <= 0.1f, "light caffeine at the end of its offset drives the old drug in (0, 0.1], got " + drive);
        sleep.update(properties);
        helper.assertTrue(sleep.getDesiredValue() == 1, "sleep deprivation with caffeine " + drive
                + " (not above 0.1): expected 1, got " + sleep.getDesiredValue());
        helper.succeed();
    }

    /**
     * Ruling P3-R21: the real tick wiring. The test adds the mock connection to the server's
     * connection list, so the server ticks the player on real server ticks
     * ({@code ServerGamePacketListenerImpl.tick} to {@code ServerPlayer.doTick} to
     * {@link DrugProperties#onTick} to {@link DoseEngine#tickPlayer} to {@link ConsequenceTicker}).
     * A dangerous depressant pair (alcohol and morphine at strong) then deals respiratory_failure.
     */
    static void dangerousPairHurtsOnServerTicks(GameTestHelper helper) {
        RegistryCoverageTests.MockServerPlayer mock = joined(helper);
        ServerPlayer player = mock.player();
        List<Connection> connections = helper.getLevel().getServer().getConnection().getConnections();
        Connection connection = mock.channel().pipeline().get(Connection.class);
        // ItemDoseTests.reset empties the food bar. On real ticks an empty bar starves the player.
        player.getFoodData().setFoodLevel(20);
        connections.add(connection);
        dose(player, "alcohol", PotencyTier.STRONG);
        dose(player, "morphine", PotencyTier.STRONG);
        int[] ticks = new int[1];
        TickSteps.run(helper, List.of(() -> ++ticks[0] > ConsequenceTicker.DANGEROUS_DAMAGE_INTERVAL + 20
                || player.getHealth() < player.getMaxHealth()), () -> {
                    try {
                        assertLastDamage(helper, player, "alcohol and morphine at strong after " + ticks[0] + " server ticks");
                    } finally {
                        connections.remove(connection);
                        mock.close();
                    }
                    helper.succeed();
                });
    }

    /** FS 4.6: morphine overdoses at 15 effective units, not at 14. */
    static void opioidOverdoseLine(GameTestHelper helper) {
        try (RegistryCoverageTests.MockServerPlayer mock = joined(helper)) {
            ServerPlayer player = mock.player();
            dose(player, "morphine", PotencyTier.HEAVY);
            dose(player, "morphine", PotencyTier.COMMON);
            dose(player, "morphine", PotencyTier.LIGHT);
            helper.assertValueEqual(14f, state(player).effectiveUnits(index("morphine")), "morphine units below the line");
            engineTicks(player, ConsequenceTicker.OVERDOSE_DAMAGE_INTERVAL);
            helper.assertValueEqual(player.getMaxHealth(), player.getHealth(), "health at 14 units");
            helper.assertValueEqual(0f, consequences(player).value(Channel.RESPIRATORY), "respiratory depression at 14 units");

            ItemDoseTests.reset(player);
            dose(player, "morphine", PotencyTier.HEAVY);
            dose(player, "morphine", PotencyTier.COMMON);
            dose(player, "morphine", PotencyTier.LIGHT);
            dose(player, "morphine", PotencyTier.THRESHOLD);
            dose(player, "morphine", PotencyTier.THRESHOLD);
            helper.assertValueEqual(15f, state(player).effectiveUnits(index("morphine")), "morphine units on the line");
            engineTicks(player, ConsequenceTicker.OVERDOSE_DAMAGE_INTERVAL);
            assertLastDamage(helper, player, "morphine at 15 units");
            helper.assertValueEqual(1f, consequences(player).value(Channel.RESPIRATORY), "respiratory depression over the line");
        }
        helper.succeed();
    }

    /** FS judgment call 23 (R24): classic psychedelics have no overdose entry and deal no damage, even at the unit cap. */
    static void classicPsychedelicsNeverDealOverdoseDamage(GameTestHelper helper) {
        try (RegistryCoverageTests.MockServerPlayer mock = joined(helper)) {
            ServerPlayer player = mock.player();
            for (String name : List.of("lsd", "ald52", "psilocybin", "mescaline", "lsa", "dmt", "5_meo_dmt", "two_cb")) {
                helper.assertTrue(SubstanceManager.current().get(index(name)).overdose().isEmpty(), name + " has no overdose entry");
                ItemDoseTests.reset(player);
                for (int i = 0; i < 3; i++) {
                    dose(player, name, PotencyTier.HEAVY);
                }
                helper.assertValueEqual(SubstanceState.MAX_UNITS, state(player).effectiveUnits(index(name)), name + " units");
                engineTicks(player, 200);
                helper.assertValueEqual(player.getMaxHealth(), player.getHealth(), name + ": health after 200 ticks at the cap");
            }
        }
        helper.succeed();
    }

    /** FS 4.10 compulsive redosing: cocaine wearing off shows the craving hint once and sets the HUD flag. LSD does not. */
    static void drugWearOffShowsCraving(GameTestHelper helper) {
        List<Component> overlay = new ArrayList<>();
        ServerPlayer player = recordingPlayer(helper, overlay);
        dose(player, "lsd", PotencyTier.COMMON);
        wearOffAndFinish(helper, player, index("lsd"));
        helper.assertValueEqual(0L, countKey(overlay, ConsequenceTicker.CRAVING_MESSAGE), "craving hints after lsd");
        helper.assertFalse(consequences(player).isActive(Channel.CRAVING), "craving flag after lsd");

        int cocaine = index("cocaine");
        dose(player, "cocaine", PotencyTier.COMMON);
        SubstanceState state = state(player);
        state.setPhaseForTest(cocaine, Phase.OFFSET, state.phaseTicks(cocaine)[3] - 1);
        DoseEngine.tickPlayer(player);
        helper.assertValueEqual(1L, countKey(overlay, ConsequenceTicker.CRAVING_MESSAGE), "craving hints when cocaine wears off");
        helper.assertTrue(consequences(player).isActive(Channel.CRAVING), "craving HUD flag when cocaine wears off");
        finish(helper, player, cocaine);
        helper.assertValueEqual(1L, countKey(overlay, ConsequenceTicker.CRAVING_MESSAGE), "craving hints at the timeline end");
        helper.succeed();
    }

    /**
     * FS judgment call 25: with the chance at 1, heavy flakka collapses the player for the collapse
     * ticks, then leaves them dazed (slowness and nausea). No second seizure comes within the
     * cooldown, and heavy LSD never triggers one.
     */
    static void seizureTriggersAtHeavyFlakka(GameTestHelper helper) {
        SeizureConfig config = OrangeSunshine.getConfig().balancing.seizure;
        float chance = config.chancePerSecond;
        config.chancePerSecond = 1f;
        try (RegistryCoverageTests.MockServerPlayer mock = joined(helper)) {
            ServerPlayer player = mock.player();
            ConsequenceState consequences = consequences(player);
            dose(player, "flakka", PotencyTier.HEAVY);
            engineTicks(player, 40);
            helper.assertValueEqual(1f, serverFrame(player).get(Effects.SEIZURE), "physical/seizure after 40 ticks");
            helper.assertValueEqual(player.getMaxHealth(), player.getHealth(), "a seizure deals no damage");

            engineTicks(player, config.collapseTicks);
            MutableEffectIntensities dazed = serverFrame(player);
            helper.assertValueEqual(0f, dazed.get(Effects.SEIZURE), "physical/seizure after the collapse");
            helper.assertTrue(player.hasEffect(MobEffects.SLOWNESS), "slowness after the collapse");
            helper.assertTrue(dazed.get(Effects.NAUSEA) >= 0.6f, "nausea after the collapse, got " + dazed.get(Effects.NAUSEA));

            for (int i = 0; i < 300; i++) {
                DoseEngine.tickPlayer(player);
                helper.assertValueEqual(0f, consequences.value(Channel.SEIZURE), "no second seizure inside the cooldown, tick " + i);
            }

            ItemDoseTests.reset(player);
            dose(player, "lsd", PotencyTier.HEAVY);
            for (int i = 0; i < 100; i++) {
                DoseEngine.tickPlayer(player);
                helper.assertValueEqual(0f, consequences(player).value(Channel.SEIZURE), "heavy lsd never triggers, tick " + i);
            }
        } finally {
            config.chancePerSecond = chance;
        }
        helper.succeed();
    }

    /** FS 4.7: naloxone clears every opioid, keeps other substances, and starts the withdrawal. */
    static void naloxoneClearsOpioids(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        SubstanceState state = state(player);
        dose(player, "heroin", PotencyTier.COMMON);
        dose(player, "morphine", PotencyTier.COMMON);
        dose(player, "cocaine", PotencyTier.COMMON);
        float heroinTolerance = state.tolerance(index("heroin"), helper.getLevel().getGameTime());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PSItems.NALOXONE));
        ItemDoseTests.useOnce(helper, player);
        helper.assertValueEqual(0f, state.units(index("heroin")), "heroin units after naloxone");
        helper.assertValueEqual(0f, state.units(index("morphine")), "morphine units after naloxone");
        helper.assertValueEqual(Phase.NONE, state.phase(index("heroin")), "heroin phase after naloxone");
        helper.assertValueEqual(PotencyTier.COMMON.units(), state.units(index("cocaine")), "cocaine units after naloxone");
        helper.assertValueEqual(heroinTolerance, state.tolerance(index("heroin"), helper.getLevel().getGameTime()), "naloxone keeps the tolerance");
        helper.assertValueEqual(0.6f, consequences(player).value(Channel.WITHDRAWAL_NAUSEA), "withdrawal nausea");
        helper.assertValueEqual(0.6f, consequences(player).value(Channel.WITHDRAWAL_ANXIETY), "withdrawal anxiety");
        helper.assertTrue(serverFrame(player).get(Effects.NAUSEA) >= 0.6f, "nausea in the effect frame");
        engineTicks(player, ConsequenceTicker.WITHDRAWAL_TICKS);
        helper.assertValueEqual(0f, consequences(player).value(Channel.WITHDRAWAL_NAUSEA), "withdrawal ends");
        helper.succeed();
    }

    /** FS 4.7: furosemide removes the oral dose still in its onset. An oral dose past its onset stays. */
    static void furosemideFlushesStomach(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        SubstanceState state = state(player);
        int psilocybin = index("psilocybin");
        int caffeine = index("caffeine");
        DoseEngine.applyDose(player, new DoseLookup(psilocybin, Route.ORAL, PotencyTier.COMMON, List.of()));
        DoseEngine.applyDose(player, new DoseLookup(caffeine, Route.ORAL, PotencyTier.COMMON, List.of()));
        state.setPhaseForTest(caffeine, Phase.COMEUP, 0);
        helper.assertValueEqual(Phase.ONSET, state.phase(psilocybin), "psilocybin in its onset");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PSItems.FUROSEMIDE));
        ItemDoseTests.useOnce(helper, player);
        DoseEngine.tickPlayer(player);
        helper.assertValueEqual(0f, state.units(psilocybin), "psilocybin units after furosemide");
        helper.assertValueEqual(Phase.NONE, state.phase(psilocybin), "psilocybin phase after furosemide");
        helper.assertValueEqual(PotencyTier.COMMON.units(), state.units(caffeine), "active caffeine stays");
        helper.succeed();
    }
}
