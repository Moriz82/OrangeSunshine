package moriz.orangesunshine.substance;

/** The substance (index in its {@link SubstanceIndex}), route and tier that one use doses. */
public record DoseLookup(int substance, Route route, PotencyTier tier) {
}
