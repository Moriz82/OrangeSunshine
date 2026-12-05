package moriz.orangesunshine.registry;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AliasTableTest {
    @Test
    void everyAliasTargetIsCanonical() {
        PSAliases.ITEMS.forEach((from, to) -> assertFalse(PSAliases.ITEMS.containsKey(to), from));
        PSAliases.BLOCKS.forEach((from, to) -> assertFalse(PSAliases.BLOCKS.containsKey(to), from));
        PSAliases.ENTITY_TYPES.forEach((from, to) -> assertFalse(PSAliases.ENTITY_TYPES.containsKey(to), from));
        PSAliases.VILLAGER_PROFESSIONS.forEach((from, to) -> assertFalse(PSAliases.VILLAGER_PROFESSIONS.containsKey(to), from));
        PSAliases.DRUG_TYPES.forEach((from, to) -> assertFalse(PSAliases.DRUG_TYPES.containsKey(to), from));
    }

    @Test
    void aliasesAreLowerCaseIdPaths() {
        for (Map<String, String> table : List.of(PSAliases.ITEMS, PSAliases.BLOCKS, PSAliases.ENTITY_TYPES, PSAliases.VILLAGER_PROFESSIONS,
                PSAliases.DRUG_TYPES)) {
            table.forEach((from, to) -> {
                assertTrue(from.matches("[a-z0-9_]+"), from);
                assertTrue(to.matches("([a-z0-9_]+:)?[a-z0-9_]+"), to);
                assertFalse(from.equals(to), from);
            });
        }
    }
}
