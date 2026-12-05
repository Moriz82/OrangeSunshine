package moriz.orangesunshine.substance;

import java.util.Optional;

import net.minecraft.resources.Identifier;

/**
 * FS 4.5: the interaction risk of two substances. Each side's {@link Substance#interactions()} are
 * checked against the other side's id and interaction groups ({@code #group}). The higher level
 * wins. A substance never pairs with itself. Pure, and it does not allocate.
 */
public final class InteractionResolver {
    private static final RiskLevel[] LEVELS = RiskLevel.values();
    /** One instance per level, so {@link #risk} does not allocate. */
    @SuppressWarnings("unchecked")
    private static final Optional<RiskLevel>[] PRESENT = new Optional[LEVELS.length];

    static {
        for (RiskLevel level : LEVELS) {
            PRESENT[level.ordinal()] = Optional.of(level);
        }
    }

    private InteractionResolver() {
    }

    /** The higher level that {@code a} lists for {@code b} or {@code b} lists for {@code a}. Empty when neither lists the other. */
    public static Optional<RiskLevel> risk(Substance a, Substance b) {
        if (a.id().equals(b.id())) {
            return Optional.empty();
        }
        RiskLevel best = higher(listed(a, b), listed(b, a));
        return best == null ? Optional.empty() : PRESENT[best.ordinal()];
    }

    /** The highest level that {@code from} lists for {@code to}, or null. */
    private static RiskLevel listed(Substance from, Substance to) {
        RiskLevel best = null;
        for (InteractionSpec spec : from.interactions()) {
            if (matches(spec.with(), from.id(), to)) {
                best = higher(best, spec.level());
            }
        }
        return best;
    }

    /**
     * True when {@code with} names {@code to}: {@code #group} matches an interaction group of
     * {@code to}, a path without a namespace matches in the namespace of the listing substance.
     */
    private static boolean matches(String with, Identifier listing, Substance to) {
        if (with.startsWith("#")) {
            int length = with.length() - 1;
            for (String group : to.groups()) {
                if (group.length() == length && with.regionMatches(1, group, 0, length)) {
                    return true;
                }
            }
            return false;
        }
        Identifier target = to.id();
        int colon = with.indexOf(':');
        if (colon < 0) {
            return with.equals(target.getPath()) && listing.getNamespace().equals(target.getNamespace());
        }
        String namespace = target.getNamespace();
        String path = target.getPath();
        return colon == namespace.length()
                && with.regionMatches(0, namespace, 0, colon)
                && with.length() - colon - 1 == path.length()
                && with.regionMatches(colon + 1, path, 0, path.length());
    }

    private static RiskLevel higher(RiskLevel a, RiskLevel b) {
        if (a == null) {
            return b;
        }
        return b == null || a.compareTo(b) >= 0 ? a : b;
    }
}
