package moriz.orangesunshine.substance;

/**
 * A resolved {@link SecondaryDose}: the substance (index in its {@link SubstanceIndex}), the route and
 * the tier. The route is the primary route when the secondary substance has it, else its first route.
 */
public record SecondaryLookup(int substance, Route route, PotencyTier tier) {
}
