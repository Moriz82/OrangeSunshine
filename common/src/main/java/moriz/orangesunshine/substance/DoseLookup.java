package moriz.orangesunshine.substance;

import java.util.List;

/**
 * The substance (index in its {@link SubstanceIndex}), route and tier that one use doses, and the
 * secondary doses of the same use ({@code also}, often empty).
 */
public record DoseLookup(int substance, Route route, PotencyTier tier, List<SecondaryLookup> also) {
    public DoseLookup {
        also = List.copyOf(also);
    }
}
