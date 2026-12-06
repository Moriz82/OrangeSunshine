package moriz.orangesunshine.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;

import com.google.common.collect.Streams;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.Dynamic3CommandExceptionType;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.substance.DoseEngine;
import moriz.orangesunshine.substance.DoseLookup;
import moriz.orangesunshine.substance.Phase;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.Substance;
import moriz.orangesunshine.substance.SubstanceIndex;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.SubstanceState;
import moriz.orangesunshine.substance.effect.GameOnlyEffects;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * {@code /drug} (FS 13). The substance commands {@code dose}, {@code get}, {@code clear} and
 * {@code tolerance} work on the substances of {@link SubstanceManager#current()}. A substance
 * argument suggests the substance ids and also accepts the FS 14 aliases
 * ({@link SubstanceIndex#indexOf}). {@code set}, {@code add} and {@code lock} are kept for the
 * FS 4.8 game-only states ({@link GameOnlyEffects#TYPES}); {@code set} on a substance doses the
 * tier nearest to {@code value x heavy units} (ruling P3-R56) and {@code set 0} clears its dose.
 * An id without a namespace names the {@code orangesunshine} substance or state.
 *
 * <p>Message arguments are strings, numbers or components only: NeoForge refuses an
 * {@link Identifier} as a translatable argument (RC-22). A bad argument throws, so the command
 * fails (RC-23).
 */
class DrugCommand {
    private static final String TARGETS = "targets";
    private static final String DRUG = "drug";
    private static final String SUBSTANCE = "substance";
    private static final String TIER = "tier";
    private static final String VALUE = "value";
    private static final String LOCKED = "locked";

    private static final DynamicCommandExceptionType UNKNOWN = new DynamicCommandExceptionType(
            id -> Component.translatable("commands.drug.fail.unknown", String.valueOf(id)));
    private static final DynamicCommandExceptionType NOT_A_SUBSTANCE = new DynamicCommandExceptionType(
            id -> Component.translatable("commands.drug.fail.not_substance", String.valueOf(id)));
    private static final DynamicCommandExceptionType STATE_ONLY = new DynamicCommandExceptionType(
            id -> Component.translatable("commands.drug.fail.state_only", String.valueOf(id)));
    private static final DynamicCommandExceptionType UNKNOWN_TIER = new DynamicCommandExceptionType(
            tier -> Component.translatable("commands.drug.fail.tier", String.valueOf(tier)));
    private static final Dynamic3CommandExceptionType TOLERANCE_RANGE = new Dynamic3CommandExceptionType(
            (value, min, max) -> Component.translatable("commands.drug.fail.tolerance", String.valueOf(min), String.valueOf(max),
                    String.valueOf(value)));

    private static final SuggestionProvider<CommandSourceStack> SUBSTANCES = (context, builder) ->
            SharedSuggestionProvider.suggestResource(substanceIds(), builder);
    private static final SuggestionProvider<CommandSourceStack> STATES = (context, builder) ->
            SharedSuggestionProvider.suggestResource(stateIds(), builder);
    private static final SuggestionProvider<CommandSourceStack> STATES_AND_SUBSTANCES = (context, builder) ->
            SharedSuggestionProvider.suggestResource(Stream.concat(stateIds().stream(), substanceIds().stream()), builder);
    private static final SuggestionProvider<CommandSourceStack> TIERS = (context, builder) ->
            SharedSuggestionProvider.suggest(Arrays.stream(PotencyTier.values()).map(PotencyTier::getSerializedName), builder);

    private DrugCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("drug")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .then(Commands.argument(TARGETS, EntityArgument.players())
                .then(Commands.literal("dose")
                    .then(Commands.argument(SUBSTANCE, IdentifierArgument.id()).suggests(SUBSTANCES)
                        .then(Commands.argument(TIER, StringArgumentType.word()).suggests(TIERS).executes(DrugCommand::dose))))
                .then(Commands.literal("get").executes(DrugCommand::getAll)
                    .then(Commands.argument(DRUG, IdentifierArgument.id()).suggests(SUBSTANCES).executes(DrugCommand::get)))
                .then(Commands.literal("clear").executes(DrugCommand::clearAll)
                    .then(Commands.argument(SUBSTANCE, IdentifierArgument.id()).suggests(SUBSTANCES).executes(DrugCommand::clear)))
                .then(Commands.literal("tolerance")
                    .then(Commands.argument(SUBSTANCE, IdentifierArgument.id()).suggests(SUBSTANCES)
                        .then(Commands.argument(VALUE, FloatArgumentType.floatArg()).executes(DrugCommand::tolerance))))
                .then(Commands.literal("set")
                    .then(Commands.literal("all")
                        .then(Commands.argument(VALUE, DoubleArgumentType.doubleArg(0, 1)).executes(DrugCommand::setAll)))
                    .then(Commands.argument(DRUG, IdentifierArgument.id()).suggests(STATES_AND_SUBSTANCES)
                        .then(Commands.argument(VALUE, DoubleArgumentType.doubleArg(0, 1)).executes(DrugCommand::set))))
                .then(Commands.literal("add")
                    .then(Commands.literal("all")
                        .then(Commands.argument(VALUE, DoubleArgumentType.doubleArg(0, 1)).executes(DrugCommand::addAll)))
                    .then(Commands.argument(DRUG, IdentifierArgument.id()).suggests(STATES)
                        .then(Commands.argument(VALUE, DoubleArgumentType.doubleArg(0, 1)).executes(DrugCommand::add))))
                .then(Commands.literal("lock")
                    .then(Commands.literal("all")
                        .then(Commands.argument(LOCKED, BoolArgumentType.bool()).executes(DrugCommand::lockAll)))
                    .then(Commands.argument(DRUG, IdentifierArgument.id()).suggests(STATES)
                        .then(Commands.argument(LOCKED, BoolArgumentType.bool()).executes(DrugCommand::lock))))
            )
        );
    }

    // Resolving arguments

    private static List<Identifier> substanceIds() {
        return SubstanceManager.current().substances().stream().map(Substance::id).toList();
    }

    private static List<Identifier> stateIds() {
        return GameOnlyEffects.TYPES.stream().map(DrugType::id).sorted().toList();
    }

    /** The id argument {@code name}. An id without a namespace parses as {@code minecraft:}; it names the mod's substance or state. */
    private static Identifier id(CommandContext<CommandSourceStack> context, String name) {
        Identifier id = IdentifierArgument.getId(context, name);
        return Identifier.DEFAULT_NAMESPACE.equals(id.getNamespace()) ? OrangeSunshine.id(id.getPath()) : id;
    }

    /** The game-only state with this id, or null. */
    @Nullable
    private static DrugType state(Identifier id) {
        return DrugType.REGISTRY.getOptional(id).filter(GameOnlyEffects.TYPES::contains).orElse(null);
    }

    /** The substance index of the argument {@code name}: a substance id or alias. */
    private static int substance(CommandContext<CommandSourceStack> context, String name) throws CommandSyntaxException {
        Identifier id = id(context, name);
        int s = SubstanceManager.current().indexOf(id);
        if (s < 0) {
            throw (state(id) != null ? NOT_A_SUBSTANCE : UNKNOWN).create(id.toString());
        }
        return s;
    }

    private static PotencyTier tier(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String name = StringArgumentType.getString(context, TIER);
        for (PotencyTier tier : PotencyTier.values()) {
            if (tier.getSerializedName().equals(name.toLowerCase(Locale.ROOT))) {
                return tier;
            }
        }
        throw UNKNOWN_TIER.create(name);
    }

    private static Collection<ServerPlayer> targets(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return EntityArgument.getPlayers(context, TARGETS);
    }

    // Substance commands

    private static int dose(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        int s = substance(context, SUBSTANCE);
        PotencyTier tier = tier(context);
        Collection<ServerPlayer> players = targets(context);
        for (ServerPlayer player : players) {
            dose(player, s, tier);
            sendFeedback(context.getSource(), player, "dose", path(s), Component.translatable(tier.tooltipKey()));
        }
        return players.size();
    }

    /** One dose of {@code tier} on the first route of substance {@code s}. */
    private static void dose(ServerPlayer player, int s, PotencyTier tier) {
        SubstanceIndex index = SubstanceManager.current();
        DoseEngine.applyDose(player, new DoseLookup(s, index.get(s).routes().get(0).route(), tier, List.of()));
    }

    private static int clear(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        int s = substance(context, SUBSTANCE);
        Collection<ServerPlayer> players = targets(context);
        for (ServerPlayer player : players) {
            DrugProperties properties = DrugProperties.of(player);
            if (properties.getSubstances().clearDose(s)) {
                properties.markDirty();
            }
            sendFeedback(context.getSource(), player, "clear", path(s));
        }
        return players.size();
    }

    private static int clearAll(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Collection<ServerPlayer> players = targets(context);
        for (ServerPlayer player : players) {
            clearDoses(DrugProperties.of(player));
            sendFeedback(context.getSource(), player, "clear.all");
        }
        return players.size();
    }

    /** Clears every substance dose and keeps the tolerance (FS 13). */
    private static void clearDoses(DrugProperties properties) {
        properties.getSubstances().clearDoses();
        properties.markDirty();
    }

    private static int tolerance(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        int s = substance(context, SUBSTANCE);
        float value = FloatArgumentType.getFloat(context, VALUE);
        if (!(value >= SubstanceState.MIN_TOLERANCE && value <= SubstanceState.MAX_TOLERANCE)) {
            throw TOLERANCE_RANGE.create(value, SubstanceState.MIN_TOLERANCE, SubstanceState.MAX_TOLERANCE);
        }
        Collection<ServerPlayer> players = targets(context);
        for (ServerPlayer player : players) {
            DrugProperties properties = DrugProperties.of(player);
            properties.getSubstances().setTolerance(s, value, player.level().getGameTime());
            properties.markDirty();
            sendFeedback(context.getSource(), player, "tolerance", path(s), format(value));
        }
        return players.size();
    }

    private static int get(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Identifier id = id(context, DRUG);
        @Nullable DrugType state = state(id);
        int s = state == null ? substance(context, DRUG) : -1;
        CommandSourceStack source = context.getSource();
        Collection<ServerPlayer> players = targets(context);
        for (ServerPlayer player : players) {
            String side = player == source.getEntity() ? "self" : "other";
            if (state != null) {
                DrugProperties properties = DrugProperties.of(player);
                float value = properties.isDrugActive(state) ? properties.getDrugValue(state) : 0;
                source.sendSuccess(() -> Component.translatable("commands.drug.success.get." + side, player.getDisplayName(),
                        id.getPath(), value), false);
            } else {
                source.sendSuccess(() -> Component.translatable("commands.drug.success.get.substance." + side,
                        substanceArgs(player, s)), false);
            }
        }
        return players.size();
    }

    /** The player, substance, units, tier, phase and tolerance (FS 13 {@code get}). */
    private static Object[] substanceArgs(ServerPlayer player, int s) {
        SubstanceState state = DrugProperties.of(player).getSubstances();
        Optional<PotencyTier> tier = state.tier(s);
        return new Object[] {
                player.getDisplayName(),
                path(s),
                format(state.units(s)),
                Component.translatable(tier.map(PotencyTier::tooltipKey).orElse("commands.drug.tier.none")),
                Component.translatable("commands.drug.phase." + state.phase(s).name().toLowerCase(Locale.ROOT)),
                format(state.tolerance(s, player.level().getGameTime()))};
    }

    private static int getAll(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        Collection<ServerPlayer> players = targets(context);
        for (ServerPlayer player : players) {
            DrugProperties properties = DrugProperties.of(player);
            SubstanceState state = properties.getSubstances();
            List<Component> lines = new ArrayList<>();
            String side = player == source.getEntity() ? "self" : "other";
            for (int s = 0; s < SubstanceManager.current().size(); s++) {
                if (state.phase(s) != Phase.NONE) {
                    lines.add(Component.translatable("commands.drug.success.get.substance." + side, substanceArgs(player, s)));
                }
            }
            for (DrugType type : GameOnlyEffects.TYPES.stream().sorted(Comparator.comparing(DrugType::id)).toList()) {
                if (properties.isDrugActive(type)) {
                    lines.add(Component.translatable("commands.drug.get.state", type.id().getPath(), properties.getDrugValue(type)));
                }
            }
            if (lines.isEmpty()) {
                source.sendSuccess(() -> Component.translatable("commands.drug.success.get.sober", player.getDisplayName()), false);
            } else {
                source.sendSuccess(() -> Component.translatable("commands.drug.success.get", player.getDisplayName(), lines.size()), false);
                lines.forEach(line -> source.sendSuccess(() -> line, false));
            }
        }
        return players.size();
    }

    // Game-only state commands

    private static int set(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Identifier id = id(context, DRUG);
        double value = DoubleArgumentType.getDouble(context, VALUE);
        @Nullable DrugType state = state(id);
        if (state != null) {
            return changeState(context, state, (properties, type) -> properties.setDrugValue(type, value), "set", id.getPath(), value);
        }
        int s = substance(context, DRUG);
        Collection<ServerPlayer> players = targets(context);
        for (ServerPlayer player : players) {
            setSubstance(player, s, value);
            if (value == 0) {
                sendFeedback(context.getSource(), player, "clear", path(s));
            } else {
                sendFeedback(context.getSource(), player, "dose", path(s), Component.translatable(nearest(value).tooltipKey()));
            }
        }
        return players.size();
    }

    /**
     * {@code set} on a substance: 0 clears its dose, any other value replaces the dose with one
     * dose of the tier nearest to {@code value x heavy units} (ruling P3-R56).
     */
    private static void setSubstance(ServerPlayer player, int s, double value) {
        DrugProperties properties = DrugProperties.of(player);
        if (properties.getSubstances().clearDose(s)) {
            properties.markDirty();
        }
        if (value > 0) {
            dose(player, s, nearest(value));
        }
    }

    private static PotencyTier nearest(double value) {
        return PotencyTier.nearest((float) value * PotencyTier.HEAVY.units());
    }

    private static int setAll(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        double value = DoubleArgumentType.getDouble(context, VALUE);
        Collection<ServerPlayer> players = targets(context);
        for (ServerPlayer player : players) {
            DrugProperties properties = DrugProperties.of(player);
            GameOnlyEffects.TYPES.forEach(type -> properties.setDrugValue(type, value));
            if (value == 0) {
                clearDoses(properties);
            } else {
                for (int s = 0; s < SubstanceManager.current().size(); s++) {
                    setSubstance(player, s, value);
                }
            }
            sendFeedback(context.getSource(), player, "set.all", value);
        }
        return players.size();
    }

    private static int add(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        double value = DoubleArgumentType.getDouble(context, VALUE);
        Identifier id = id(context, DRUG);
        return changeState(context, requireState(id), (properties, type) -> properties.addToDrug(type, value), "add", id.getPath(), value);
    }

    private static int addAll(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        double value = DoubleArgumentType.getDouble(context, VALUE);
        return changeAllStates(context, (properties, type) -> properties.addToDrug(type, value), "add.all", value);
    }

    private static int lock(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        boolean locked = BoolArgumentType.getBool(context, LOCKED);
        Identifier id = id(context, DRUG);
        return changeState(context, requireState(id), (properties, type) -> properties.getDrug(type).setLocked(locked),
                locked ? "lock" : "unlock", id.getPath());
    }

    private static int lockAll(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        boolean locked = BoolArgumentType.getBool(context, LOCKED);
        return changeAllStates(context, (properties, type) -> properties.getDrug(type).setLocked(locked), locked ? "lock.all" : "unlock.all");
    }

    /** The game-only state {@code id}. A substance has no level to add to or lock (FS 13). */
    private static DrugType requireState(Identifier id) throws CommandSyntaxException {
        @Nullable DrugType state = state(id);
        if (state == null) {
            throw (SubstanceManager.current().indexOf(id) >= 0 ? STATE_ONLY : UNKNOWN).create(id.toString());
        }
        return state;
    }

    private static int changeState(CommandContext<CommandSourceStack> context, DrugType type, BiConsumer<DrugProperties, DrugType> change,
            String key, Object... arguments) throws CommandSyntaxException {
        Collection<ServerPlayer> players = targets(context);
        for (ServerPlayer player : players) {
            DrugProperties properties = DrugProperties.of(player);
            change.accept(properties, type);
            properties.markDirty();
            sendFeedback(context.getSource(), player, key, arguments);
        }
        return players.size();
    }

    private static int changeAllStates(CommandContext<CommandSourceStack> context, BiConsumer<DrugProperties, DrugType> change,
            String key, Object... arguments) throws CommandSyntaxException {
        Collection<ServerPlayer> players = targets(context);
        for (ServerPlayer player : players) {
            DrugProperties properties = DrugProperties.of(player);
            GameOnlyEffects.TYPES.forEach(type -> change.accept(properties, type));
            properties.markDirty();
            sendFeedback(context.getSource(), player, key, arguments);
        }
        return players.size();
    }

    // Feedback

    private static String path(int s) {
        return SubstanceManager.current().get(s).id().getPath();
    }

    /** A game number (units, tolerance) with two decimals. */
    private static String format(float value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    /**
     * {@code commands.drug.success.<key>.self} to a player who changed their own state. Otherwise
     * {@code .other} to the source, with the player first, and {@code commands.drug.<key>.changed}
     * to the player when the source sends command feedback.
     */
    private static void sendFeedback(CommandSourceStack source, ServerPlayer player, String key, Object... arguments) {
        if (source.getEntity() == player) {
            source.sendSuccess(() -> Component.translatable("commands.drug.success." + key + ".self", arguments), true);
        } else {
            if (source.getLevel().getGameRules().get(GameRules.SEND_COMMAND_FEEDBACK)) {
                player.sendSystemMessage(Component.translatable("commands.drug." + key + ".changed", arguments));
            }
            source.sendSuccess(() -> Component.translatable("commands.drug.success." + key + ".other", Streams.concat(
                    Stream.of(player.getDisplayName()),
                    Arrays.stream(arguments)).toArray()
            ), true);
        }
    }
}
