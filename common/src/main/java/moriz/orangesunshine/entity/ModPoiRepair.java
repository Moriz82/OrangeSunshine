package moriz.orangesunshine.entity;

import java.util.Optional;

import moriz.orangesunshine.OrangeSunshine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Repairs the POI records of the mod's job site blocks in a loaded section (final review C, Task 14
 * M-3). A world saved before Plan 3 keeps its drying tables under the {@code drug_dealer} POI and
 * has no record for a mixing table placed while the mixing table was no POI. Vanilla rebuilds the
 * records of a section only when the section is invalid, so these stale records would last until
 * each block is broken. The repair runs after vanilla's check of each loaded section.
 */
public final class ModPoiRepair {
    private ModPoiRepair() {
    }

    /** True when {@code state} is the job site of one of the mod's POI types. */
    static boolean isModPoiState(BlockState state) {
        return PoiTypes.forState(state)
                .flatMap(Holder::unwrapKey)
                .filter(key -> key.identifier().getNamespace().equals(OrangeSunshine.MOD_ID))
                .isPresent();
    }

    /** Gives every mod job site block in {@code section} the record of its POI type, replacing a stale or missing record. */
    public static void repair(PoiManager pois, SectionPos sectionPos, LevelChunkSection section) {
        if (!section.maybeHas(ModPoiRepair::isModPoiState)) {
            return;
        }
        sectionPos.blocksInside().forEach(pos -> {
            BlockState state = section.getBlockState(SectionPos.sectionRelative(pos.getX()), SectionPos.sectionRelative(pos.getY()),
                    SectionPos.sectionRelative(pos.getZ()));
            if (!isModPoiState(state)) {
                return;
            }
            Holder<PoiType> expected = PoiTypes.forState(state).orElseThrow();
            Optional<Holder<PoiType>> actual = pois.getType(pos);
            if (actual.isPresent() && actual.get().equals(expected)) {
                return;
            }
            BlockPos immutable = pos.immutable();
            if (actual.isPresent()) {
                pois.remove(immutable);
            }
            pois.add(immutable, expected);
            OrangeSunshine.LOGGER.info("Repaired the POI record at {}: {} -> {}", immutable,
                    actual.map(Holder::getRegisteredName).orElse("none"), expected.getRegisteredName());
        });
    }
}
