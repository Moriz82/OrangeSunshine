package moriz.orangesunshine.substance;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.effect.BreakthroughStyle;
import net.minecraft.resources.Identifier;

/**
 * One substance definition, loaded from {@code data/<namespace>/substance/<path>.json} (FS 4).
 *
 * <ul>
 *   <li>{@code aliases}: old drug ids (FS 14) that {@link SubstanceIndex#indexOf} resolves to this substance,
 *       as paths in the namespace of {@code id}.</li>
 *   <li>{@code groups}: FS 4.5 interaction classes ({@code psychedelic}, {@code stimulant}, {@code opioid},
 *       {@code benzodiazepine}, {@code depressant}, {@code dissociative}, {@code deliriant}, {@code maoi}).
 *       They are separate from the tolerance group.</li>
 *   <li>{@code tintRgb} feeds {@code EffectSink.setTintRgb}. {@code geometryStyle} feeds
 *       {@code EffectSink.setGeometryStyle} as its ordinal.</li>
 *   <li>{@code breakthrough} (FS 4.9, owner decisions P4-R5 and P4-R6): the style of the designed
 *       heavy-tier breakthrough. Only DMT, 5-MeO-DMT, ayahuasca, ketamine, salvia and PCP carry it.</li>
 * </ul>
 *
 * A file leaves {@code id} out: the reload listener sets it from the file path ({@link #withId}).
 * The network form carries it.
 */
public record Substance(Identifier id, Optional<String> wikiPage, List<String> aliases, List<String> groups,
        List<SubstanceRoute> routes, ToleranceSpec tolerance, List<InteractionSpec> interactions,
        Optional<OverdoseSpec> overdose, List<EffectEntry> effects, OptionalInt tintRgb, Optional<GeometryStyle> geometryStyle,
        Optional<BreakthroughStyle> breakthrough) {
    /** The id of a decoded file before the reload listener sets the id from the file path. */
    public static final Identifier UNBOUND_ID = Identifier.fromNamespaceAndPath(OrangeSunshine.MOD_ID, "unbound");

    private static final Codec<String> PATH = Codec.STRING.validate(path -> Identifier.isValidPath(path)
            ? DataResult.success(path)
            : DataResult.error(() -> "invalid id path " + path));
    private static final Codec<Integer> RGB = Codec.intRange(0, 0xFFFFFF);

    public static final Codec<Substance> CODEC = RecordCodecBuilder.<Substance>create(instance -> instance.group(
            Identifier.CODEC.optionalFieldOf("id", UNBOUND_ID).forGetter(Substance::id),
            Codec.STRING.optionalFieldOf("wiki_page").forGetter(Substance::wikiPage),
            PATH.listOf().optionalFieldOf("aliases", List.of()).forGetter(Substance::aliases),
            PATH.listOf().optionalFieldOf("groups", List.of()).forGetter(Substance::groups),
            SubstanceRoute.CODEC.listOf().fieldOf("routes").forGetter(Substance::routes),
            ToleranceSpec.CODEC.fieldOf("tolerance").forGetter(Substance::tolerance),
            InteractionSpec.CODEC.listOf().optionalFieldOf("interactions", List.of()).forGetter(Substance::interactions),
            OverdoseSpec.CODEC.optionalFieldOf("overdose").forGetter(Substance::overdose),
            EffectEntry.CODEC.listOf().optionalFieldOf("effects", List.of()).forGetter(Substance::effects),
            RGB.optionalFieldOf("tint").forGetter(substance -> substance.tintRgb().isPresent()
                    ? Optional.of(substance.tintRgb().getAsInt()) : Optional.empty()),
            GeometryStyle.CODEC.optionalFieldOf("geometry_style").forGetter(Substance::geometryStyle),
            BreakthroughStyle.CODEC.optionalFieldOf("breakthrough").forGetter(Substance::breakthrough)
    ).apply(instance, Substance::decoded)).validate(Substance::validate);

    public Substance {
        aliases = List.copyOf(aliases);
        groups = List.copyOf(groups);
        routes = List.copyOf(routes);
        interactions = List.copyOf(interactions);
        effects = List.copyOf(effects);
    }

    private static Substance decoded(Identifier id, Optional<String> wikiPage, List<String> aliases, List<String> groups,
            List<SubstanceRoute> routes, ToleranceSpec tolerance, List<InteractionSpec> interactions,
            Optional<OverdoseSpec> overdose, List<EffectEntry> effects, Optional<Integer> tint, Optional<GeometryStyle> geometryStyle,
            Optional<BreakthroughStyle> breakthrough) {
        return new Substance(id, wikiPage, aliases, groups, routes, tolerance, interactions, overdose, effects,
                tint.map(OptionalInt::of).orElseGet(OptionalInt::empty), geometryStyle, breakthrough);
    }

    private static DataResult<Substance> validate(Substance substance) {
        if (substance.routes.isEmpty()) {
            return DataResult.error(() -> "a substance needs at least one route");
        }
        Set<Route> seen = EnumSet.noneOf(Route.class);
        for (SubstanceRoute route : substance.routes) {
            if (!seen.add(route.route())) {
                return DataResult.error(() -> "route " + route.route().getSerializedName() + " is listed twice");
            }
        }
        return DataResult.success(substance);
    }

    /** This substance with another id. The reload listener sets the id from the file path. */
    public Substance withId(Identifier newId) {
        return new Substance(newId, wikiPage, aliases, groups, routes, tolerance, interactions, overdose, effects, tintRgb, geometryStyle,
                breakthrough);
    }
}
