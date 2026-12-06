package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.entity.drug.Drug;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.entity.drug.type.SimpleDrug;
import moriz.orangesunshine.substance.Phase;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.SubstanceIndex;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.SubstanceState;
import moriz.orangesunshine.substance.Timeline;
import moriz.orangesunshine.substance.effect.GameOnlyEffects;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * The drug channels of one player, as the client playtests of both loaders dose them and read
 * them on each side. A channel is a game-only state (FS 4.8, a level from 0 to 1 that
 * {@code /drug set} sets) or a substance (FS 3, a dose tier that {@code /drug dose} applies and
 * {@code /drug clear} clears). Plan 3 Task 16 ported this class from the old drug types: every
 * old drug type that is not a game-only state is a substance or an alias of one now.
 */
public final class PlaytestDrugs {
    /** Largest difference of a dose (a state's desired value, a substance's units) between server and client that still matches. */
    public static final double DOSE_TOLERANCE = 0.005;
    /**
     * Largest difference of an active value that still matches. Each side moves a state's
     * active value towards the dose on its own every tick (5 % of the gap plus 0.005,
     * {@code SimpleDrug.update}), and each side advances a substance's timeline on its own, so
     * the two sides can be one or two ticks apart.
     */
    public static final double ACTIVE_TOLERANCE = 0.05;
    /** Ticks for the client to receive a dose (Plan 1b: client state matches within 40 ticks). */
    public static final int SYNC_TICKS = 40;
    /** Ticks for a dose to reach its peak (a state's active value rises for about 47 ticks at heavy). */
    public static final int PEAK_TICKS = 200;
    /** Ticks for a cleared dose to reach 0 again. */
    public static final int CLEAR_TICKS = 200;

    private PlaytestDrugs() {
    }

    /**
     * The tiers of feature spec 3.1 that the playtests use. A substance takes the tier
     * ({@link #potency}); a game-only state takes the old level from 0 to 1, the tier's units over
     * the heavy units ({@link #value}): light 1/10, common 3/10, heavy 10/10. {@code /drug set} on
     * a substance maps that level back to the same tier (ruling P3-R56).
     */
    public enum Tier {
        LIGHT(0.1, PotencyTier.LIGHT), COMMON(0.3, PotencyTier.COMMON), HEAVY(1.0, PotencyTier.HEAVY);

        public final double value;
        public final PotencyTier potency;

        Tier(double value, PotencyTier potency) {
            this.value = value;
            this.potency = potency;
        }

        public String label() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * One drug channel: a game-only state ({@link #state} present) or a substance id. Two
     * channels are equal when their ids are equal.
     */
    public record Channel(Identifier id, Optional<DrugType> state) {
        public static Channel of(DrugType state) {
            if (!GameOnlyEffects.TYPES.contains(state)) {
                throw new IllegalArgumentException(state.id() + " is not a game-only state; use the substance it resolves to");
            }
            return new Channel(state.id(), Optional.of(state));
        }

        public static Channel substance(String path) {
            return new Channel(OrangeSunshine.id(path), Optional.empty());
        }

        public boolean isSubstance() {
            return state.isEmpty();
        }

        public String name() {
            return id.getPath();
        }

        @Override
        public String toString() {
            return id.toString();
        }
    }

    /** Every game-only state, then every substance of the server, each sorted by id. */
    public static List<Channel> all() {
        List<Channel> channels = new ArrayList<>();
        GameOnlyEffects.TYPES.stream().sorted(Comparator.comparing(DrugType::id)).forEach(type -> channels.add(Channel.of(type)));
        SubstanceManager.current().substances().forEach(substance -> channels.add(new Channel(substance.id(), Optional.empty())));
        return channels;
    }

    /** The command that doses {@code channel} at {@code tier}: {@code /drug dose} for a substance, {@code /drug set} for a state. */
    public static String doseCommand(String target, Channel channel, Tier tier) {
        return channel.isSubstance()
                ? String.format(Locale.ROOT, "drug %s dose %s %s", target, channel.id(), tier.potency.getSerializedName())
                : setCommand(target, channel, tier.value);
    }

    /** The command that clears {@code channel}: {@code /drug clear} for a substance, {@code /drug set 0} for a state. */
    public static String clearCommand(String target, Channel channel) {
        return channel.isSubstance()
                ? String.format(Locale.ROOT, "drug %s clear %s", target, channel.id())
                : setCommand(target, channel, 0);
    }

    /** {@code /drug <target> set <channel> <value>}: a state's level, or a substance's nearest tier (0 clears it). */
    public static String setCommand(String target, Channel channel, double value) {
        return String.format(Locale.ROOT, "drug %s set %s %s", target, channel.id(), value);
    }

    /** {@code /drug <target> set all <value>}: every state and every substance at once (0 clears them). */
    public static String setAllCommand(String target, double value) {
        return String.format(Locale.ROOT, "drug %s set all %s", target, value);
    }

    /**
     * Puts the dosed substance {@code channel} at the start of its peak, so a playtest does not
     * wait for the onset and the come-up, and marks the state for the sync. A state peaks on its
     * own. Run it on the server thread.
     */
    public static void toPeak(ServerPlayer player, Channel channel) {
        if (!channel.isSubstance()) {
            return;
        }
        DrugProperties properties = DrugProperties.of(player);
        SubstanceState state = properties.getSubstances();
        int s = SubstanceManager.current().indexOf(channel.id());
        if (s < 0 || state.phase(s) == Phase.NONE) {
            throw new IllegalStateException(channel + " has no dose to put at its peak");
        }
        state.setPhaseForTest(s, Phase.PEAK, 0);
        properties.markDirty();
    }

    /**
     * One channel of one player. For a state: the dose it moves towards and the value that
     * drives the effects. For a substance: the accumulated units and the timeline curve
     * ({@link Timeline#curve}, 0 without a dose, 1 at the peak).
     */
    public record State(double dose, double active) {
        public static State of(Player player, Channel channel) {
            Optional<DrugType> type = channel.state();
            if (type.isPresent()) {
                return of(player, type.get());
            }
            SubstanceState state = DrugProperties.of(player).getSubstances();
            SubstanceIndex index = SubstanceManager.forLevel(player.level());
            int s = index.indexOf(channel.id());
            if (s < 0 || state.phase(s) == Phase.NONE) {
                return new State(0, 0);
            }
            return new State(state.units(s), Timeline.curve(state.phase(s), state.ticksInPhase(s), state.phaseTicks(s)));
        }

        /** An old drug: a game-only state, or an old drug that the legacy bridge drives on the client. */
        public static State of(Player player, DrugType type) {
            Drug drug = DrugProperties.of(player).getDrug(type);
            double dose = drug instanceof SimpleDrug simple ? simple.getDesiredValue() : drug.getActiveValue();
            return new State(dose, drug.getActiveValue());
        }

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "dose %.4f active %.4f", dose, active);
        }
    }

    /** The state of every channel of one player. Read it on that player's thread. */
    public static Map<Channel, State> states(Player player) {
        Map<Channel, State> states = new LinkedHashMap<>();
        for (Channel channel : all()) {
            states.put(channel, State.of(player, channel));
        }
        return states;
    }

    /** The channels whose client state does not match the server state, with both states. */
    public static List<String> mismatches(Map<Channel, State> server, Map<Channel, State> client) {
        List<String> mismatches = new ArrayList<>();
        for (Channel channel : all()) {
            State s = server.get(channel);
            State c = client.get(channel);
            if (s == null || c == null) {
                mismatches.add(channel.name() + ": server " + s + ", client " + c);
            } else if (Math.abs(s.dose() - c.dose()) > DOSE_TOLERANCE || Math.abs(s.active() - c.active()) > ACTIVE_TOLERANCE) {
                mismatches.add(channel.name() + ": server " + s + ", client " + c);
            }
        }
        return mismatches;
    }
}
