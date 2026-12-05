package moriz.orangesunshine.substance;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** One route of a substance: its timeline (FS 4.3) and the uses that dose through it (FS 4.2). */
public record SubstanceRoute(Route route, Timeline timeline, List<DoseSource> sources) {
    public static final Codec<SubstanceRoute> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Route.CODEC.fieldOf("route").forGetter(SubstanceRoute::route),
            Timeline.CODEC.fieldOf("timeline").forGetter(SubstanceRoute::timeline),
            DoseSource.CODEC.listOf().optionalFieldOf("sources", List.of()).forGetter(SubstanceRoute::sources)
    ).apply(instance, SubstanceRoute::new));

    public SubstanceRoute {
        sources = List.copyOf(sources);
    }
}
