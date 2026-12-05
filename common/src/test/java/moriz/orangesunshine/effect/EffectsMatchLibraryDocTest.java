package moriz.orangesunshine.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class EffectsMatchLibraryDocTest {
    private static final Path DOC = Path.of("../docs/effect-library.md");

    private static List<Identifier> ids(List<EffectKey> keys) {
        return keys.stream().map(EffectKey::id).toList();
    }

    @Test
    void everyLibraryRowIsRegistered() throws IOException {
        LibraryDoc doc = LibraryDoc.parse(DOC);
        assertFalse(doc.moduleIds().isEmpty());
        assertEquals(doc.moduleIds(), ids(Effects.all()));
        Map<Identifier, Identifier> aliasTargets = new LinkedHashMap<>();
        Effects.aliases().forEach((from, key) -> aliasTargets.put(from, key.id()));
        assertEquals(doc.aliases(), aliasTargets);
        assertEquals(doc.omittedIds(), Effects.omitted());
        doc.allIds().forEach(id -> assertTrue(id.getPath().matches("(visual|auditory|physical|cognitive)/[a-z0-9_]+"), id.toString()));
    }

    @Test
    void keyCategoryMatchesIdPrefix() {
        for (EffectKey key : Effects.all()) {
            assertEquals(key.category().path() + "/", key.id().getPath().substring(0, key.category().path().length() + 1));
        }
    }

    @Test
    void keysAliasesAndOmittedIdsAreDisjoint() {
        for (EffectKey key : Effects.all()) {
            assertFalse(Effects.aliases().containsKey(key.id()), key.id().toString());
            assertFalse(Effects.omitted().contains(key.id()), key.id().toString());
        }
        Effects.aliases().keySet().forEach(id -> assertFalse(Effects.omitted().contains(id), id.toString()));
    }
}
