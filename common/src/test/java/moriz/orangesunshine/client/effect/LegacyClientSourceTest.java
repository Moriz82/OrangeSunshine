package moriz.orangesunshine.client.effect;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import moriz.orangesunshine.effect.MutableEffectIntensities;
import moriz.orangesunshine.test.AllocationProbe;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class LegacyClientSourceTest {
    @Test void legacySourceIsTheDefault() {
        assertSame(LegacyClientSource.INSTANCE, ClientEffectSources.get());
    }

    @Test void noPlayerLeavesTheLocalSnapshotsSober() {
        LegacyClientSource.tick(null);
        assertFalse(LegacyClientSource.INSTANCE.isActive(null));
        MutableEffectIntensities sink = new MutableEffectIntensities();
        LegacyClientSource.INSTANCE.write(null, 0.5f, sink);
        assertTrue(sink.isEmpty());
    }

    @Tag("alloc") @Test void localWriteDoesNotAllocate() {
        LegacyClientSource.tick(null);
        MutableEffectIntensities sink = new MutableEffectIntensities();
        AllocationProbe.assertNoAllocation("legacy client write", () -> {
            sink.clear();
            LegacyClientSource.INSTANCE.isActive(null);
            LegacyClientSource.INSTANCE.write(null, 0.5f, sink);
        }, 20_000, 100_000);
    }
}
