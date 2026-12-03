package moriz.orangesunshine.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import org.junit.jupiter.api.Test;

class PSGameTestsTest {
    @Test
    void namesAreUniqueSnakeCaseIdPaths() {
        var seen = new HashSet<String>();
        assertFalse(PSGameTests.ALL.isEmpty());
        for (var entry : PSGameTests.ALL) {
            assertTrue(entry.name().matches("[a-z0-9]+(_[a-z0-9]+)*"), entry.name());
            assertTrue(seen.add(entry.name()), "duplicate " + entry.name());
        }
    }

    @Test
    void getFindsEntriesByName() {
        assertEquals("smoke_mod_loaded", PSGameTests.get("smoke_mod_loaded").name());
        assertThrows(IllegalArgumentException.class, () -> PSGameTests.get("missing"));
    }
}
