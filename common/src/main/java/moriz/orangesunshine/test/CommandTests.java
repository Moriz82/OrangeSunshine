package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

import com.google.gson.JsonElement;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.google.gson.JsonObject;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.entity.drug.Drug;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.entity.drug.hallucination.HallucinationTypeKeys;
import moriz.orangesunshine.entity.drug.type.SimpleDrug;
import moriz.orangesunshine.network.MsgDrugProperties;
import moriz.orangesunshine.network.MsgHallucinate;
import moriz.orangesunshine.platform.Services;
import moriz.orangesunshine.substance.Phase;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.Substance;
import moriz.orangesunshine.substance.SubstanceIndex;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.SubstanceState;
import moriz.orangesunshine.substance.effect.GameOnlyEffects;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

/**
 * GameTests for the mod's commands ({@code /drug}, {@code /hallucinate}, {@code /vomit}). Each
 * command runs through the server's dispatcher ({@code Commands.performPrefixedCommand}) from a
 * source that records its messages and its result. The target is a mock server player
 * ({@link RegistryCoverageTests.MockServerPlayer}), named by its player name: a players-only
 * argument refuses a UUID. Every test that joins a mock player removes it in the same tick, so
 * the name is unique and no other test's network recorder can interleave.
 *
 * <p>The tests run each command twice: from the target player itself (feedback {@code .self})
 * and from a source without an entity, like the server console (feedback {@code .other}). Every
 * message key of the mod's commands must be in {@code en_us.json}. The tests use the same exact
 * known-gap list as the other data-driven tests ({@link KnownGaps}).
 */
final class CommandTests {
    static final String SET_ADD_LOCK = "drug_set_add_lock_unlock";
    static final String BAD_INPUT = "drug_commands_reject_bad_input";
    static final String HALLUCINATE_VOMIT = "hallucinate_and_vomit";
    static final String DOSE = "drug_dose_command_applies_tier";
    static final String ALIAS = "drug_command_accepts_alias";
    static final String TOLERANCE = "drug_tolerance_command_sets_value";
    static final String CLEAR = "drug_clear_keeps_tolerance";
    static final String PERMISSION = "drug_command_needs_gamemaster_permission";
    static final String SUGGESTIONS = "drug_suggests_substance_ids";

    private static final String FINDINGS = "docs/playtest-findings.md, \"Machine, crop and command GameTests\"";

    /**
     * The exception text of RC-22 (fixed by Plan 3 Task 16): NeoForge (dev runs) refused an
     * {@code Identifier} as the argument of a {@code /drug} message. A command that throws with this
     * text gets the key {@code <case>/threw}, any other exception {@code <case>/threw_other}. Neither
     * is a known gap any more; the split keeps the problem text specific.
     */
    private static final Pattern RC_22_EXCEPTION = Pattern.compile("TranslatableContents' arguments must be either a Component, "
            + "Number, Boolean, or a String\\. Was given [a-z0-9_.-]+:[a-z0-9_./-]+ for commands\\.drug\\.[a-z0-9_.]+");
    private static final String THREW = "/threw";
    private static final String THREW_OTHER = "/threw_other";

    /**
     * Problems each test knows about, mapped to their finding. The lists are exact ({@link KnownGaps#finish}).
     * Plan 3 Task 16 fixed RC-22 to RC-24, so both loaders have the same, empty lists.
     */
    static final Map<String, Map<String, String>> KNOWN_GAPS = Map.of(
            SET_ADD_LOCK, new KnownGaps.Builder().build(),
            BAD_INPUT, new KnownGaps.Builder().build(),
            HALLUCINATE_VOMIT, new KnownGaps.Builder().build(),
            DOSE, new KnownGaps.Builder().build(),
            ALIAS, new KnownGaps.Builder().build(),
            TOLERANCE, new KnownGaps.Builder().build(),
            CLEAR, new KnownGaps.Builder().build(),
            SUGGESTIONS, new KnownGaps.Builder().build());

    static {
        KNOWN_GAPS.forEach((test, gaps) -> gaps.keySet().stream()
                .filter(key -> key.endsWith(THREW_OTHER))
                .findAny()
                .ifPresent(key -> {
                    throw new IllegalStateException(test + ": " + key + " cannot be a known gap, only the RC-22 exception can");
                }));
    }

    /** Message keys of the mod's commands; each must be in the language file. */
    private static final List<String> MOD_KEY_PREFIXES = List.of("commands.drug.", "commands.hallucinate.", "commands.vomit.");
    /** The key the dispatcher sends when a command throws ({@code Commands.performCommand}). */
    private static final String COMMAND_THREW = "command.failed";
    private static final String DRUG_SUCCESS = "commands.drug.success.";
    private static final String OTHER = ".other";
    private static final double SET_VALUE = 0.5;
    private static final double ADD_VALUE = 0.25;

    private CommandTests() {
    }

    /**
     * {@code /drug <target> set|add|lock|get} with valid arguments (FS 13). On a game-only state
     * (FS 4.8) they change the state's level and report success, as before Plan 3. On every
     * substance id and every old drug id (FS 14 aliases) {@code set} doses the nearest tier
     * (ruling P3-R56), {@code set 0} clears the dose, {@code get} reports, and {@code add} and
     * {@code lock} fail without a change: they are kept for the game-only states only.
     * {@code set all}, {@code add all} and {@code lock all} work on every game-only state, and
     * {@code set all} also sets every substance.
     */
    static void drugSetAddLockUnlock(GameTestHelper helper) {
        KnownGaps.start();
        Map<String, String> problems = new TreeMap<>();
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            SubstanceIndex index = SubstanceManager.current();
            if (index.size() == 0) {
                problems.put("substances", "no substance is loaded");
            }
            for (Sender sender : Sender.values()) {
                String target = player.getGameProfile().name();
                DrugProperties properties = DrugProperties.of(player);
                SubstanceState substances = properties.getSubstances();
                for (DrugType type : gameOnlyStates()) {
                    String drug = DrugType.REGISTRY.getKey(type).toString();
                    String name = sender.key + "/" + DrugType.REGISTRY.getKey(type).getPath();
                    properties.getDrug(type).setLocked(false);

                    expectSuccess(helper, sender, player, "drug " + target + " set " + drug + " " + SET_VALUE, name + "/set", problems);
                    expectValue(properties, type, SET_VALUE, name + "/set", problems);
                    expectSuccess(helper, sender, player, "drug " + target + " add " + drug + " " + ADD_VALUE, name + "/add", problems);
                    expectValue(properties, type, SET_VALUE + ADD_VALUE, name + "/add", problems);
                    expectSuccess(helper, sender, player, "drug " + target + " lock " + drug + " true", name + "/lock", problems);
                    expectLocked(properties.getDrug(type), true, name + "/lock", problems);
                    expectSuccess(helper, sender, player, "drug " + target + " add " + drug + " " + ADD_VALUE, name + "/add_locked", problems);
                    expectValue(properties, type, SET_VALUE + ADD_VALUE, name + "/add_locked", problems);
                    expectSuccess(helper, sender, player, "drug " + target + " lock " + drug + " false", name + "/unlock", problems);
                    expectLocked(properties.getDrug(type), false, name + "/unlock", problems);
                    expectSuccess(helper, sender, player, "drug " + target + " get " + drug, name + "/get", problems);
                }
                for (Identifier id : substanceIdsAndOldDrugIds(index)) {
                    String name = sender.key + "/" + id.getPath();
                    int s = index.indexOf(id);
                    if (s < 0) {
                        problems.put(name + "/resolves", id + " is neither a game-only state nor a substance or substance alias");
                        continue;
                    }
                    expectSuccess(helper, sender, player, "drug " + target + " set " + id + " " + SET_VALUE, name + "/set", problems);
                    expectDose(substances, index, s, PotencyTier.STRONG, name + "/set", problems);
                    expectSuccess(helper, sender, player, "drug " + target + " set " + id + " " + ADD_VALUE, name + "/set_again", problems);
                    expectDose(substances, index, s, PotencyTier.COMMON, name + "/set_again", problems);
                    expectFailure(helper, sender, player, "drug " + target + " add " + id + " " + ADD_VALUE, name + "/add", problems);
                    expectDose(substances, index, s, PotencyTier.COMMON, name + "/add", problems);
                    expectFailure(helper, sender, player, "drug " + target + " lock " + id + " true", name + "/lock", problems);
                    expectDose(substances, index, s, PotencyTier.COMMON, name + "/lock", problems);
                    expectSuccess(helper, sender, player, "drug " + target + " get " + id, name + "/get", problems);
                    expectSuccess(helper, sender, player, "drug " + target + " set " + id + " 0", name + "/set_zero", problems);
                    expectNoDose(substances, index, s, name + "/set_zero", problems);
                }
                String all = sender.key + "/all";
                expectSuccess(helper, sender, player, "drug " + target + " set all " + SET_VALUE, all + "/set", problems);
                for (int s = 0; s < index.size(); s++) {
                    expectDose(substances, index, s, PotencyTier.STRONG, all + "/set/" + index.get(s).id().getPath(), problems);
                }
                expectSuccess(helper, sender, player, "drug " + target + " add all " + ADD_VALUE, all + "/add", problems);
                for (DrugType type : gameOnlyStates()) {
                    expectValue(properties, type, SET_VALUE + ADD_VALUE, all + "/" + DrugType.REGISTRY.getKey(type).getPath(), problems);
                }
                for (int s = 0; s < index.size(); s++) {
                    expectDose(substances, index, s, PotencyTier.STRONG, all + "/add/" + index.get(s).id().getPath(), problems);
                }
                expectSuccess(helper, sender, player, "drug " + target + " lock all true", all + "/lock", problems);
                gameOnlyStates().forEach(type -> expectLocked(properties.getDrug(type), true, all + "/lock", problems));
                expectSuccess(helper, sender, player, "drug " + target + " lock all false", all + "/unlock", problems);
                gameOnlyStates().forEach(type -> expectLocked(properties.getDrug(type), false, all + "/unlock", problems));
                expectSuccess(helper, sender, player, "drug " + target + " get", all + "/get", problems);
                expectSuccess(helper, sender, player, "drug " + target + " set all 0", all + "/reset", problems);
                for (DrugType type : gameOnlyStates()) {
                    expectValue(properties, type, 0, all + "/reset/" + DrugType.REGISTRY.getKey(type).getPath(), problems);
                }
                for (int s = 0; s < index.size(); s++) {
                    expectNoDose(substances, index, s, all + "/reset/" + index.get(s).id().getPath(), problems);
                }
            }
        }
        KnownGaps.finish(helper, SET_ADD_LOCK, KNOWN_GAPS.get(SET_ADD_LOCK), FINDINGS, problems);
    }

    /**
     * Feature spec 13: {@code /drug} needs permission level 2. A source at level 0 or 1 cannot use
     * it (the dispatcher hides it and running it fails without a dose); a level 2 source can.
     */
    static void drugCommandNeedsGamemasterPermission(GameTestHelper helper) {
        com.mojang.brigadier.tree.CommandNode<CommandSourceStack> drug =
                helper.getLevel().getServer().getCommands().getDispatcher().getRoot().getChild("drug");
        helper.assertTrue(drug != null, "/drug is registered");
        List<String> problems = new ArrayList<>();
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            SubstanceIndex index = SubstanceManager.current();
            int lsd = index.indexOf(OrangeSunshine.id("lsd"));
            SubstanceState substances = DrugProperties.of(player).getSubstances();
            for (LevelBasedPermissionSet permissions : List.of(LevelBasedPermissionSet.ALL, LevelBasedPermissionSet.MODERATOR,
                    LevelBasedPermissionSet.GAMEMASTER)) {
                boolean allowed = permissions == LevelBasedPermissionSet.GAMEMASTER;
                List<Boolean> results = new ArrayList<>();
                CommandSourceStack source = new CommandSourceStack(CommandSource.NULL, player.position(), Vec2.ZERO, helper.getLevel(),
                        permissions, "test", Component.literal("test"), helper.getLevel().getServer(), player)
                        .withCallback((success, result) -> results.add(success));
                if (drug.canUse(source) != allowed) {
                    problems.add("level " + permissions.level() + ": canUse is " + !allowed + ", expected " + allowed);
                }
                helper.getLevel().getServer().getCommands().performPrefixedCommand(source, "drug @s set lsd " + SET_VALUE);
                boolean dosed = lsd >= 0 && substances.phase(lsd) != Phase.NONE;
                if (dosed != allowed || results.contains(true) != allowed) {
                    problems.add("level " + permissions.level() + ": /drug @s set lsd " + (dosed ? "dosed" : "did not dose")
                            + " with results " + results + ", expected " + (allowed ? "a dose" : "no dose"));
                }
                if (lsd >= 0) {
                    substances.clearDoses();
                }
            }
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /**
     * {@code /drug} with an unknown drug, a negative amount, a bad tier, a tolerance outside -0.3
     * to 0.9, {@code add} or {@code lock} on a substance, or a target that is not a player returns
     * a failure result, does not throw, and does not change the drug state.
     */
    static void drugCommandsRejectBadInput(GameTestHelper helper) {
        KnownGaps.start();
        Map<String, String> problems = new TreeMap<>();
        Entity pig = helper.spawnWithNoFreeWill(EntityType.PIG, RegistryCoverageTests.TARGET);
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            String target = player.getGameProfile().name();
            String unknown = "orangesunshine:no_such_drug";
            for (Sender sender : Sender.values()) {
                String key = sender.key;
                String nbt = DrugProperties.of(player).toNbt().toString();
                expectFailure(helper, sender, player, "drug " + target + " set " + unknown + " 0.5", key + "/unknown_drug/set", problems);
                expectFailure(helper, sender, player, "drug " + target + " add " + unknown + " 0.5", key + "/unknown_drug/add", problems);
                expectFailure(helper, sender, player, "drug " + target + " lock " + unknown + " true", key + "/unknown_drug/lock", problems);
                expectFailure(helper, sender, player, "drug " + target + " get " + unknown, key + "/unknown_drug/get", problems);
                expectFailure(helper, sender, player, "drug " + target + " dose " + unknown + " heavy", key + "/unknown_drug/dose", problems);
                expectFailure(helper, sender, player, "drug " + target + " clear " + unknown, key + "/unknown_drug/clear", problems);
                expectFailure(helper, sender, player, "drug " + target + " tolerance " + unknown + " 0.5", key + "/unknown_drug/tolerance", problems);
                expectFailure(helper, sender, player, "drug " + target + " dose sugar heavy", key + "/state/dose", problems);
                expectFailure(helper, sender, player, "drug " + target + " set orangesunshine:lsd -0.5", key + "/negative/set", problems);
                expectFailure(helper, sender, player, "drug " + target + " add orangesunshine:sugar -0.5", key + "/negative/add", problems);
                expectFailure(helper, sender, player, "drug " + target + " add orangesunshine:lsd 0.5", key + "/substance/add", problems);
                expectFailure(helper, sender, player, "drug " + target + " lock orangesunshine:lsd true", key + "/substance/lock", problems);
                expectFailure(helper, sender, player, "drug " + target + " dose orangesunshine:lsd extreme", key + "/bad_tier/dose", problems);
                expectFailure(helper, sender, player, "drug " + target + " tolerance orangesunshine:lsd 0.95", key + "/tolerance/above", problems);
                expectFailure(helper, sender, player, "drug " + target + " tolerance orangesunshine:lsd -0.35", key + "/tolerance/below", problems);
                expectFailure(helper, sender, player, "drug " + pig.getStringUUID() + " set orangesunshine:lsd 0.5", key + "/not_a_player/set", problems);
                expectFailure(helper, sender, player, "drug " + pig.getStringUUID() + " dose orangesunshine:lsd heavy", key + "/not_a_player/dose", problems);
                expectFailure(helper, sender, player, "drug @e[type=minecraft:pig] add all 0.5", key + "/not_a_player/selector", problems);
                if (!nbt.equals(DrugProperties.of(player).toNbt().toString())) {
                    problems.put(key + "/state", "bad input changed the drug state from " + nbt + " to " + DrugProperties.of(player).toNbt());
                }
            }
        } finally {
            pig.discard();
        }
        KnownGaps.finish(helper, BAD_INPUT, KNOWN_GAPS.get(BAD_INPUT), FINDINGS, problems);
    }

    /**
     * FS 13 {@code /drug <targets> dose <substance> <tier>}: one dose of that tier on the
     * substance's first route. A short id ({@code lsd}) names the {@code orangesunshine}
     * substance. Each tier doses its units from no dose.
     */
    static void drugDoseCommandAppliesTier(GameTestHelper helper) {
        KnownGaps.start();
        Map<String, String> problems = new TreeMap<>();
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            String target = player.getGameProfile().name();
            SubstanceIndex index = SubstanceManager.current();
            SubstanceState state = DrugProperties.of(player).getSubstances();
            int lsd = index.indexOf(OrangeSunshine.id("lsd"));
            for (Sender sender : Sender.values()) {
                String key = sender.key;
                expectSuccess(helper, sender, player, "drug " + target + " dose lsd heavy", key + "/lsd_heavy", problems);
                expectDose(state, index, lsd, PotencyTier.HEAVY, key + "/lsd_heavy", problems);
                if (lsd >= 0 && state.route(lsd) != index.get(lsd).routes().get(0).route()) {
                    problems.put(key + "/lsd_heavy/route", "lsd follows the route " + state.route(lsd) + ", expected its first route "
                            + index.get(lsd).routes().get(0).route());
                }
                expectSuccess(helper, sender, player, "drug " + target + " clear", key + "/clear", problems);
                for (PotencyTier tier : PotencyTier.values()) {
                    String name = key + "/" + tier.getSerializedName();
                    expectSuccess(helper, sender, player, "drug " + target + " dose orangesunshine:lsd " + tier.getSerializedName(), name, problems);
                    expectDose(state, index, lsd, tier, name, problems);
                    expectSuccess(helper, sender, player, "drug " + target + " clear lsd", name + "/clear", problems);
                    expectNoDose(state, index, lsd, name + "/clear", problems);
                }
            }
        }
        KnownGaps.finish(helper, DOSE, KNOWN_GAPS.get(DOSE), FINDINGS, problems);
    }

    /**
     * FS 13 and 14: a substance argument accepts the old drug ids. {@code coccaine} doses cocaine,
     * and every alias of every substance doses, sets and reports its substance.
     */
    static void drugCommandAcceptsAlias(GameTestHelper helper) {
        KnownGaps.start();
        Map<String, String> problems = new TreeMap<>();
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            String target = player.getGameProfile().name();
            SubstanceIndex index = SubstanceManager.current();
            SubstanceState state = DrugProperties.of(player).getSubstances();
            int cocaine = index.indexOf(OrangeSunshine.id("cocaine"));
            expectSuccess(helper, Sender.OTHER, player, "drug " + target + " dose coccaine light", "coccaine", problems);
            expectDose(state, index, cocaine, PotencyTier.LIGHT, "coccaine", problems);
            expectSuccess(helper, Sender.OTHER, player, "drug " + target + " clear", "coccaine/clear", problems);
            int aliases = 0;
            for (int s = 0; s < index.size(); s++) {
                for (String alias : index.get(s).aliases()) {
                    aliases++;
                    String name = "alias/" + alias;
                    expectSuccess(helper, Sender.SELF, player, "drug " + target + " dose " + alias + " light", name + "/dose", problems);
                    expectDose(state, index, s, PotencyTier.LIGHT, name + "/dose", problems);
                    expectSuccess(helper, Sender.SELF, player, "drug " + target + " get " + alias, name + "/get", problems);
                    expectSuccess(helper, Sender.SELF, player, "drug " + target + " set orangesunshine:" + alias + " 1", name + "/set", problems);
                    expectDose(state, index, s, PotencyTier.HEAVY, name + "/set", problems);
                    expectSuccess(helper, Sender.SELF, player, "drug " + target + " clear " + alias, name + "/clear", problems);
                    expectNoDose(state, index, s, name + "/clear", problems);
                }
            }
            if (aliases == 0) {
                problems.put("aliases", "no substance has an alias");
            }
        }
        KnownGaps.finish(helper, ALIAS, KNOWN_GAPS.get(ALIAS), FINDINGS, problems);
    }

    /**
     * FS 13 {@code /drug <targets> tolerance <substance> <-0.3..0.9>} sets the tolerance, and
     * {@code get} reports it with the units, tier and phase. The range ends are accepted.
     */
    static void drugToleranceCommandSetsValue(GameTestHelper helper) {
        KnownGaps.start();
        Map<String, String> problems = new TreeMap<>();
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            String target = player.getGameProfile().name();
            SubstanceIndex index = SubstanceManager.current();
            SubstanceState state = DrugProperties.of(player).getSubstances();
            int lsd = index.indexOf(OrangeSunshine.id("lsd"));
            long time = helper.getLevel().getGameTime();
            for (Sender sender : Sender.values()) {
                String key = sender.key;
                expectSuccess(helper, sender, player, "drug " + target + " tolerance lsd 0.5", key + "/set", problems);
                expectTolerance(state, lsd, 0.5f, time, key + "/set", problems);
                Outcome get = expectSuccess(helper, sender, player, "drug " + target + " get lsd", key + "/get", problems);
                List<String> args = messageArgs(get, "commands.drug.success.get.substance." + sender.key);
                if (args.size() != 6 || !"lsd".equals(args.get(1)) || !"0.50".equals(args.get(5))) {
                    problems.put(key + "/get/message", "get lsd reports " + args + ", expected [<player>, lsd, <units>, <tier>, <phase>, 0.50]");
                }
                expectSuccess(helper, sender, player, "drug " + target + " dose lsd common", key + "/dose", problems);
                get = expectSuccess(helper, sender, player, "drug " + target + " get lsd", key + "/get_dosed", problems);
                args = messageArgs(get, "commands.drug.success.get.substance." + sender.key);
                // 3 units at tolerance 0.5 are 1.5 effective units: light.
                if (args.size() != 6 || !"3.00".equals(args.get(2)) || !"light".equals(args.get(3)) || !"onset".equals(args.get(4))) {
                    problems.put(key + "/get_dosed/message", "get lsd reports " + args + ", expected [<player>, lsd, 3.00, light, onset, 0.50]");
                }
                expectSuccess(helper, sender, player, "drug " + target + " tolerance lsd -0.3", key + "/min", problems);
                expectTolerance(state, lsd, -0.3f, time, key + "/min", problems);
                expectSuccess(helper, sender, player, "drug " + target + " tolerance lsd 0.9", key + "/max", problems);
                expectTolerance(state, lsd, 0.9f, time, key + "/max", problems);
                expectSuccess(helper, sender, player, "drug " + target + " tolerance lsd 0", key + "/zero", problems);
                expectTolerance(state, lsd, 0f, time, key + "/zero", problems);
                expectSuccess(helper, sender, player, "drug " + target + " clear", key + "/clear", problems);
            }
        }
        KnownGaps.finish(helper, TOLERANCE, KNOWN_GAPS.get(TOLERANCE), FINDINGS, problems);
    }

    /**
     * FS 13 {@code /drug <targets> clear [substance]}: clears the doses of one substance or of
     * all, and keeps the tolerance.
     */
    static void drugClearKeepsTolerance(GameTestHelper helper) {
        KnownGaps.start();
        Map<String, String> problems = new TreeMap<>();
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            String target = player.getGameProfile().name();
            SubstanceIndex index = SubstanceManager.current();
            SubstanceState state = DrugProperties.of(player).getSubstances();
            int lsd = index.indexOf(OrangeSunshine.id("lsd"));
            int cocaine = index.indexOf(OrangeSunshine.id("cocaine"));
            long time = helper.getLevel().getGameTime();
            for (Sender sender : Sender.values()) {
                String key = sender.key;
                expectSuccess(helper, sender, player, "drug " + target + " tolerance lsd 0.4", key + "/tolerance", problems);
                expectSuccess(helper, sender, player, "drug " + target + " dose lsd heavy", key + "/dose_lsd", problems);
                expectSuccess(helper, sender, player, "drug " + target + " dose cocaine light", key + "/dose_cocaine", problems);
                expectSuccess(helper, sender, player, "drug " + target + " clear lsd", key + "/clear_lsd", problems);
                expectNoDose(state, index, lsd, key + "/clear_lsd", problems);
                expectDose(state, index, cocaine, PotencyTier.LIGHT, key + "/clear_lsd/cocaine", problems);
                expectTolerance(state, lsd, 0.4f, time, key + "/clear_lsd", problems);
                expectSuccess(helper, sender, player, "drug " + target + " clear lsd", key + "/clear_undosed", problems);
                expectSuccess(helper, sender, player, "drug " + target + " dose lsd heavy", key + "/dose_lsd_again", problems);
                expectSuccess(helper, sender, player, "drug " + target + " clear", key + "/clear_all", problems);
                expectNoDose(state, index, lsd, key + "/clear_all", problems);
                expectNoDose(state, index, cocaine, key + "/clear_all/cocaine", problems);
                expectTolerance(state, lsd, 0.4f, time, key + "/clear_all", problems);
                expectSuccess(helper, sender, player, "drug " + target + " tolerance lsd 0", key + "/reset", problems);
            }
        }
        KnownGaps.finish(helper, CLEAR, KNOWN_GAPS.get(CLEAR), FINDINGS, problems);
    }

    /**
     * FS 13: a substance argument suggests the substance ids, not the aliases (controller
     * notes). {@code set} also suggests the game-only states; {@code add} and {@code lock}
     * suggest only those.
     */
    static void drugSuggestsSubstanceIds(GameTestHelper helper) {
        KnownGaps.start();
        Map<String, String> problems = new TreeMap<>();
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            String target = player.getGameProfile().name();
            SubstanceIndex index = SubstanceManager.current();
            Set<String> substances = new TreeSet<>();
            Set<String> aliases = new TreeSet<>();
            for (Substance substance : index.substances()) {
                substances.add(substance.id().toString());
                substance.aliases().forEach(alias -> aliases.add(OrangeSunshine.id(alias).toString()));
            }
            Set<String> states = new TreeSet<>();
            gameOnlyStates().forEach(type -> states.add(DrugType.REGISTRY.getKey(type).toString()));
            for (String sub : List.of("dose", "get", "clear", "tolerance", "set", "add", "lock")) {
                Set<String> suggested = suggestions(helper, player, "drug " + target + " " + sub + " ");
                Set<String> expected = new TreeSet<>();
                if (!sub.equals("add") && !sub.equals("lock")) {
                    expected.addAll(substances);
                }
                if (sub.equals("set") || sub.equals("add") || sub.equals("lock")) {
                    expected.addAll(states);
                    expected.add("all");
                }
                if (!suggested.equals(expected)) {
                    Set<String> missing = new TreeSet<>(expected);
                    missing.removeAll(suggested);
                    Set<String> extra = new TreeSet<>(suggested);
                    extra.removeAll(expected);
                    problems.put(sub, "suggests " + extra + " too many and misses " + missing);
                }
                Set<String> suggestedAliases = new TreeSet<>(suggested);
                suggestedAliases.retainAll(aliases);
                if (!suggestedAliases.isEmpty()) {
                    problems.put(sub + "/aliases", "suggests the aliases " + suggestedAliases);
                }
            }
            Set<String> tiers = suggestions(helper, player, "drug " + target + " dose lsd ");
            Set<String> expectedTiers = new TreeSet<>();
            for (PotencyTier tier : PotencyTier.values()) {
                expectedTiers.add(tier.getSerializedName());
            }
            if (!tiers.equals(expectedTiers)) {
                problems.put("dose/tier", "suggests the tiers " + tiers + ", expected " + expectedTiers);
            }
        }
        KnownGaps.finish(helper, SUGGESTIONS, KNOWN_GAPS.get(SUGGESTIONS), FINDINGS, problems);
    }

    /**
     * {@code /hallucinate <type> <target>} sends the target a {@link MsgHallucinate} with each
     * hallucination type, and {@code /vomit <target>} makes the target vomit (nausea), which the
     * next drug state sync ({@code DrugProperties.syncIfDirty}, run at the end of every server
     * tick) sends as a {@link MsgDrugProperties}.
     */
    static void hallucinateAndVomit(GameTestHelper helper) {
        KnownGaps.start();
        Map<String, String> problems = new TreeMap<>();
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            RecordingNetworkHelper recorder = (RecordingNetworkHelper) Services.network();
            String target = player.getGameProfile().name();
            for (Identifier type : new TreeSet<>(HallucinationTypeKeys.REGISTRY)) {
                String key = "hallucinate/" + type.getPath();
                int before = recorder.sentTo(player, MsgHallucinate.class).size();
                expectSuccess(helper, Sender.OTHER, player, "hallucinate " + type + " " + target, key, problems);
                List<MsgHallucinate> sent = recorder.sentTo(player, MsgHallucinate.class);
                if (sent.size() != before + 1) {
                    problems.put(key + "/payload", "sent " + (sent.size() - before) + " MsgHallucinate payloads, expected 1");
                } else if (!sent.get(before).hallucinationId().equals(type) || sent.get(before).entityId() != player.getId()) {
                    problems.put(key + "/payload", "sent " + sent.get(before) + ", expected type " + type + " for entity " + player.getId());
                }
            }
            if (HallucinationTypeKeys.REGISTRY.isEmpty()) {
                problems.put("hallucinate/types", "no hallucination type is registered");
            }

            DrugProperties.of(player).syncIfDirty();
            int before = recorder.sentTo(player, MsgDrugProperties.class).size();
            expectSuccess(helper, Sender.OTHER, player, "vomit " + target, "vomit", problems);
            if (!player.hasEffect(MobEffects.NAUSEA)) {
                problems.put("vomit/effect", "the player has no nausea after /vomit");
            }
            DrugProperties.of(player).syncIfDirty();
            List<MsgDrugProperties> sent = recorder.sentTo(player, MsgDrugProperties.class);
            if (sent.size() != before + 1) {
                problems.put("vomit/payload", "the drug state sync after /vomit sent " + (sent.size() - before) + " MsgDrugProperties payloads, expected 1");
            } else if (!sent.get(before).compound().equals(DrugProperties.of(player).toNbt())) {
                problems.put("vomit/payload", "the payload after /vomit holds " + sent.get(before).compound() + ", the player has "
                        + DrugProperties.of(player).toNbt());
            }
        }
        KnownGaps.finish(helper, HALLUCINATE_VOMIT, KNOWN_GAPS.get(HALLUCINATE_VOMIT), FINDINGS, problems);
    }

    // Running commands

    /** The FS 4.8 game-only states, sorted by id: {@code set}, {@code add} and {@code lock} keep working on them. */
    private static List<DrugType> gameOnlyStates() {
        return GameOnlyEffects.TYPES.stream().sorted(Comparator.comparing(DrugType::id)).toList();
    }

    /**
     * Every substance id and every old drug id that is not a game-only state (the R and L16 drug
     * ids, which resolve through the FS 14 aliases), sorted.
     */
    private static Set<Identifier> substanceIdsAndOldDrugIds(SubstanceIndex index) {
        Set<Identifier> ids = new TreeSet<>();
        index.substances().forEach(substance -> ids.add(substance.id()));
        DrugType.REGISTRY.forEach(type -> {
            if (!GameOnlyEffects.TYPES.contains(type)) {
                ids.add(type.id());
            }
        });
        return ids;
    }

    /** Who runs a command: the target player itself, or a source without an entity (the console). */
    private enum Sender {
        SELF("self"),
        OTHER("other");

        final String key;

        Sender(String key) {
            this.key = key;
        }
    }

    /** What a command did: its result callbacks and the messages it sent to the source. */
    private record Outcome(String command, List<Boolean> results, List<Component> messages) {
        boolean succeeded() {
            return results.contains(true) && !results.contains(false);
        }

        boolean failed() {
            return results.contains(false) || results.isEmpty() && !messages.isEmpty();
        }

        /** The text of the exception the command threw ({@link #thrownText}), or empty when it did not throw. */
        Optional<String> thrown() {
            return messages.stream().map(CommandTests::thrownText).flatMap(Optional::stream).findFirst();
        }

        Set<String> modKeys() {
            Set<String> keys = new TreeSet<>();
            messages.forEach(message -> keys(message).stream()
                    .filter(key -> MOD_KEY_PREFIXES.stream().anyMatch(key::startsWith))
                    .forEach(keys::add));
            return keys;
        }

        @Override
        public String toString() {
            return "results " + results + ", messages " + messages.stream().map(Component::getString).toList() + " " + modKeys();
        }
    }

    /** A command source that records what it receives. */
    private static final class RecordingSource implements CommandSource {
        final List<Component> messages = new ArrayList<>();

        @Override
        public void sendSystemMessage(Component message) {
            messages.add(message);
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }
    }

    private static Outcome run(GameTestHelper helper, Sender sender, ServerPlayer player, String command) {
        RecordingSource recording = new RecordingSource();
        List<Boolean> results = new ArrayList<>();
        @Nullable Entity entity = sender == Sender.SELF ? player : null;
        CommandSourceStack source = new CommandSourceStack(recording, entity == null ? Vec3.ZERO : entity.position(), Vec2.ZERO,
                helper.getLevel(), LevelBasedPermissionSet.OWNER, "test", Component.literal("test"), helper.getLevel().getServer(), entity)
                .withCallback((success, result) -> results.add(success));
        helper.getLevel().getServer().getCommands().performPrefixedCommand(source, command);
        return new Outcome(command, results, recording.messages);
    }

    private static Outcome expectSuccess(GameTestHelper helper, Sender sender, ServerPlayer player, String command, String key,
            Map<String, String> problems) {
        Outcome outcome = run(helper, sender, player, command);
        if (!recordThrow(outcome, key, problems) && !outcome.succeeded()) {
            problems.put(key + "/result", "/" + command + " did not succeed: " + outcome);
        }
        checkLanguage(outcome, problems);
        return outcome;
    }

    private static void expectFailure(GameTestHelper helper, Sender sender, ServerPlayer player, String command, String key,
            Map<String, String> problems) {
        Outcome outcome = run(helper, sender, player, command);
        if (!recordThrow(outcome, key, problems) && !outcome.failed()) {
            problems.put(key + "/result", "/" + command + " reported success, expected a failure: " + outcome);
        }
        checkLanguage(outcome, problems);
    }

    /**
     * Records a command that threw: {@code <key>/threw} for the RC-22 exception
     * ({@link #RC_22_EXCEPTION}), {@code <key>/threw_other} for any other. Returns whether it threw.
     */
    private static boolean recordThrow(Outcome outcome, String key, Map<String, String> problems) {
        Optional<String> thrown = outcome.thrown();
        thrown.ifPresent(text -> problems.put(key + (RC_22_EXCEPTION.matcher(text).matches() ? THREW : THREW_OTHER),
                "/" + outcome.command() + " threw \"" + text + "\": " + outcome));
        return thrown.isPresent();
    }

    /**
     * The exception text of a {@code command.failed} message in {@code message} or its
     * siblings. {@code Commands.performCommand} sends that message when a command throws, with the
     * exception's message (or class name) as the hover text. Only the first line counts: a debug
     * log level appends stack frames.
     */
    private static Optional<String> thrownText(Component message) {
        if (message.getContents() instanceof TranslatableContents translatable && COMMAND_THREW.equals(translatable.getKey())) {
            String hover = message.getStyle().getHoverEvent() instanceof HoverEvent.ShowText(Component text) ? text.getString() : "";
            return Optional.of(hover.lines().findFirst().orElse(""));
        }
        return message.getSiblings().stream().map(CommandTests::thrownText).flatMap(Optional::stream).findFirst();
    }

    /**
     * Every mod message key the command sent is in {@code en_us.json}. A {@code /drug} change
     * from another source also tells the target ({@code commands.drug.<change>.changed}, sent to
     * the target's chat), so a {@code commands.drug.success.<change>.other} message needs that key
     * too ({@code get} changes nothing).
     */
    private static void checkLanguage(Outcome outcome, Map<String, String> problems) {
        Set<String> missing = new TreeSet<>(outcome.modKeys());
        outcome.modKeys().stream()
                .filter(sent -> sent.startsWith(DRUG_SUCCESS) && sent.endsWith(OTHER) && !sent.startsWith(DRUG_SUCCESS + "get"))
                .map(sent -> "commands.drug." + sent.substring(DRUG_SUCCESS.length(), sent.length() - OTHER.length()) + ".changed")
                .forEach(missing::add);
        missing.removeAll(languageKeys());
        // Keyed by the message key: many commands send the same one.
        missing.forEach(message -> problems.putIfAbsent("lang/" + message, "missing from en_us.json; /" + outcome.command() + " sends it"));
    }

    private static Set<String> languageKeys;

    private static synchronized Set<String> languageKeys() {
        if (languageKeys == null) {
            JsonElement json = RegistryCoverageTests.readModJson("assets/orangesunshine/lang/en_us.json")
                    .orElseThrow(() -> new IllegalStateException("assets/orangesunshine/lang/en_us.json is missing"));
            JsonObject object = json.getAsJsonObject();
            languageKeys = Set.copyOf(object.keySet());
        }
        return languageKeys;
    }

    /** The translation keys of a message and of the messages it contains. */
    private static Set<String> keys(Component message) {
        Set<String> keys = new TreeSet<>();
        if (message.getContents() instanceof TranslatableContents translatable) {
            keys.add(translatable.getKey());
            for (Object argument : translatable.getArgs()) {
                if (argument instanceof Component component) {
                    keys.addAll(keys(component));
                }
            }
        }
        message.getSiblings().forEach(sibling -> keys.addAll(keys(sibling)));
        return keys;
    }

    private static void expectValue(DrugProperties properties, DrugType type, double expected, String key, Map<String, String> problems) {
        Drug drug = properties.getDrug(type);
        double actual = drug instanceof SimpleDrug simple ? simple.getDesiredValue() : Double.NaN;
        if (Math.abs(actual - expected) > 1e-6) {
            problems.put(key + "/value", DrugType.REGISTRY.getKey(type) + " has the desired value " + actual + ", expected " + expected);
        }
    }

    private static void expectLocked(Drug drug, boolean locked, String key, Map<String, String> problems) {
        if (drug.isLocked() != locked) {
            problems.put(key + "/locked", DrugType.REGISTRY.getKey(drug.getType()) + " is " + (drug.isLocked() ? "locked" : "unlocked")
                    + ", expected " + (locked ? "locked" : "unlocked"));
        }
    }

    /** Substance {@code s} has one fresh dose of {@code tier}: its units, the tier band and the onset (FS 3.1). */
    private static void expectDose(SubstanceState state, SubstanceIndex index, int s, PotencyTier tier, String key, Map<String, String> problems) {
        if (s < 0) {
            problems.put(key + "/substance", "the substance is not loaded");
            return;
        }
        if (state.units(s) != tier.units() || state.tier(s).orElse(null) != tier || state.phase(s) != Phase.ONSET) {
            problems.put(key + "/dose", index.get(s).id() + " has " + state.units(s) + " units, tier " + state.tier(s) + ", phase "
                    + state.phase(s) + ", expected one " + tier.getSerializedName() + " dose (" + tier.units() + " units) in the onset");
        }
    }

    private static void expectNoDose(SubstanceState state, SubstanceIndex index, int s, String key, Map<String, String> problems) {
        if (s < 0) {
            problems.put(key + "/substance", "the substance is not loaded");
            return;
        }
        if (state.phase(s) != Phase.NONE || state.units(s) != 0f) {
            problems.put(key + "/dose", index.get(s).id() + " still has " + state.units(s) + " units in phase " + state.phase(s));
        }
    }

    private static void expectTolerance(SubstanceState state, int s, float expected, long gameTime, String key, Map<String, String> problems) {
        if (s < 0) {
            problems.put(key + "/substance", "the substance is not loaded");
            return;
        }
        float actual = state.tolerance(s, gameTime);
        if (Math.abs(actual - expected) > 1e-6) {
            problems.put(key + "/tolerance", "the tolerance is " + actual + ", expected " + expected);
        }
    }

    /** The arguments, as text, of the first message (or contained message) with translation key {@code key}. Empty when none. */
    private static List<String> messageArgs(Outcome outcome, String key) {
        for (Component message : outcome.messages()) {
            Optional<List<String>> args = argsOf(message, key);
            if (args.isPresent()) {
                return args.get();
            }
        }
        return List.of();
    }

    private static Optional<List<String>> argsOf(Component message, String key) {
        if (message.getContents() instanceof TranslatableContents translatable && key.equals(translatable.getKey())) {
            List<String> args = new ArrayList<>();
            for (Object argument : translatable.getArgs()) {
                args.add(argument instanceof Component component ? plain(component) : String.valueOf(argument));
            }
            return Optional.of(args);
        }
        return message.getSiblings().stream().map(sibling -> argsOf(sibling, key)).flatMap(Optional::stream).findFirst();
    }

    /** The text of a component, with a translatable component as its key's last part (the server has no mod language). */
    private static String plain(Component component) {
        if (component.getContents() instanceof TranslatableContents translatable) {
            String key = translatable.getKey();
            return key.substring(key.lastIndexOf('.') + 1);
        }
        return component.getString();
    }

    /** The suggestions the dispatcher gives for {@code command} from the player as the source. */
    private static Set<String> suggestions(GameTestHelper helper, ServerPlayer player, String command) {
        CommandDispatcher<CommandSourceStack> dispatcher = helper.getLevel().getServer().getCommands().getDispatcher();
        CommandSourceStack source = player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.OWNER);
        ParseResults<CommandSourceStack> parse = dispatcher.parse(command, source);
        Set<String> texts = new TreeSet<>();
        dispatcher.getCompletionSuggestions(parse).join().getList().forEach(suggestion -> texts.add(suggestion.getText()));
        return texts;
    }
}
