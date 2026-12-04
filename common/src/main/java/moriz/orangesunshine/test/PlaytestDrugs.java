package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import moriz.orangesunshine.entity.drug.Drug;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.entity.drug.type.SimpleDrug;
import net.minecraft.world.entity.player.Player;

/**
 * Drug doses and the drug state of one player, as the client playtests of both loaders read it
 * on each side.
 */
public final class PlaytestDrugs {
    /** Largest difference of a dose (desired value) between server and client that still matches. */
    public static final double DOSE_TOLERANCE = 0.005;
    /**
     * Largest difference of an active value that still matches. Each side moves the active value
     * towards the dose on its own every tick (5 % of the gap plus 0.005, {@code SimpleDrug.update}),
     * so the two sides can be one or two ticks apart.
     */
    public static final double ACTIVE_TOLERANCE = 0.05;
    /** Ticks for the client to receive a dose (Plan 1b: client state matches within 40 ticks). */
    public static final int SYNC_TICKS = 40;
    /** Ticks for a drug to reach its peak (the active value rises for about 47 ticks at heavy). */
    public static final int PEAK_TICKS = 200;
    /** Ticks for a cleared drug to reach 0 again. */
    public static final int CLEAR_TICKS = 200;

    private PlaytestDrugs() {
    }

    /**
     * The tiers of feature spec 3.1. Until Plan 3 brings the tier engine, {@code /drug set}
     * takes the legacy value from 0 to 1, so a tier maps to its units over the heavy units:
     * light 1/10, common 3/10, heavy 10/10.
     */
    public enum Tier {
        LIGHT(0.1), COMMON(0.3), HEAVY(1.0);

        public final double value;

        Tier(double value) {
            this.value = value;
        }

        public String label() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Every drug type, sorted by id. */
    public static List<DrugType> all() {
        return DrugType.REGISTRY.stream().sorted(Comparator.comparing(DrugType::id)).toList();
    }

    /** {@code /drug <target> set <drug> <value>}. The drug argument needs the full id. */
    public static String setCommand(String target, DrugType type, double value) {
        return String.format(Locale.ROOT, "drug %s set %s %s", target, type.id(), value);
    }

    /** {@code /drug <target> set all <value>}: every drug at once. */
    public static String setAllCommand(String target, double value) {
        return String.format(Locale.ROOT, "drug %s set all %s", target, value);
    }

    /** One drug of one player: the dose it moves towards and the value that drives the effects. */
    public record State(double dose, double active) {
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

    /** The state of every drug type of one player. Read it on that player's thread. */
    public static Map<DrugType, State> states(Player player) {
        Map<DrugType, State> states = new LinkedHashMap<>();
        for (DrugType type : all()) {
            states.put(type, State.of(player, type));
        }
        return states;
    }

    /** The drug types whose client state does not match the server state, with both states. */
    public static List<String> mismatches(Map<DrugType, State> server, Map<DrugType, State> client) {
        List<String> mismatches = new ArrayList<>();
        for (DrugType type : all()) {
            State s = server.get(type);
            State c = client.get(type);
            if (Math.abs(s.dose() - c.dose()) > DOSE_TOLERANCE || Math.abs(s.active() - c.active()) > ACTIVE_TOLERANCE) {
                mismatches.add(type.id().getPath() + ": server " + s + ", client " + c);
            }
        }
        return mismatches;
    }
}
