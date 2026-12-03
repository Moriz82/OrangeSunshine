package moriz.orangesunshine.world.gen.structure;

import java.util.ArrayList;
import java.util.List;

import com.mojang.datafixers.util.Pair;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.platform.Services;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

/**
 * Appends the elements of each {@code orangesunshine:<path>} template pool
 * to the vanilla pool {@code minecraft:<path>}, for example the village houses.
 */
public interface MutableStructurePool {
    static void bootstrap() {
        Services.events().onServerAboutToStart(server -> {
            var pools = server.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
            pools.entrySet().forEach(entry -> {
                Identifier id = entry.getKey().identifier();
                if (id.getNamespace().equals(OrangeSunshine.MOD_ID)) {
                    pools.getOptional(Identifier.withDefaultNamespace(id.getPath())).ifPresent(target -> {
                        append(of(entry.getValue()), of(target));
                    });
                }
            });
        });
    }

    static MutableStructurePool of(StructureTemplatePool pool) {
        return (MutableStructurePool)pool;
    }

    ObjectArrayList<StructurePoolElement> getElements();

    void setElements(ObjectArrayList<StructurePoolElement> elements);

    List<Pair<StructurePoolElement, Integer>> getElementCounts();

    void setElementCounts(List<Pair<StructurePoolElement, Integer>> elementCounts);

    private static void append(MutableStructurePool source, MutableStructurePool target) {
        ObjectArrayList<StructurePoolElement> elements = new ObjectArrayList<>(target.getElements());
        elements.addAll(source.getElements());
        target.setElements(elements);

        List<Pair<StructurePoolElement, Integer>> elementCounts = new ArrayList<>(target.getElementCounts());
        elementCounts.addAll(source.getElementCounts());
        target.setElementCounts(elementCounts);
    }
}
