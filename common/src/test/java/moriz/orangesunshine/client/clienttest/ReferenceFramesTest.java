package moriz.orangesunshine.client.clienttest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import moriz.orangesunshine.client.clienttest.EffectScene.Variant;
import moriz.orangesunshine.client.clienttest.ReferenceFrames.Entry;
import moriz.orangesunshine.effect.BreakthroughStyle;
import moriz.orangesunshine.effect.Effects;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The tracked reference-frame list (Plan 4 Task 6). It holds paths only, never media. */
class ReferenceFramesTest {
    private static final Path TSV = Path.of("../dev-tools/playtest/reference-frames.tsv");
    private static final Path LOCAL_REFERENCES = Path.of("../.superpowers/research/references/psychonautwiki");

    @Test
    void parsesLevelAndStyleColumns(@TempDir Path dir) throws IOException {
        Path tsv = dir.resolve("frames.tsv");
        Files.writeString(tsv, """
                # module\tvariant\treference\tlevel\tstyle
                visual/tracers\tMOTION\ttracers/a/frames/f010.png\t\t
                visual/visual_disconnection\tDAY\tvisual_disconnection/b/frames/f009.png\t4\t

                visual/breakthrough\tDAY\tgeometry/c/frames/f007.png\t\tdmt
                """);
        List<Entry> entries = ReferenceFrames.load(tsv);
        assertEquals(List.of(
                new Entry(Effects.TRACERS, Variant.MOTION, "tracers/a/frames/f010.png", 0, -1),
                new Entry(Effects.VISUAL_DISCONNECTION, Variant.DAY, "visual_disconnection/b/frames/f009.png", 4, -1),
                new Entry(Effects.BREAKTHROUGH, Variant.DAY, "geometry/c/frames/f007.png", 0, BreakthroughStyle.DMT.ordinal())), entries);
    }

    @Test
    void rejectsUnknownKeysAndStylesOnModuleRows(@TempDir Path dir) throws IOException {
        Path unknown = dir.resolve("unknown.tsv");
        Files.writeString(unknown, "visual/no_such_effect\tDAY\tx/frames/f001.png\t\t\n");
        assertThrows(IllegalArgumentException.class, () -> ReferenceFrames.load(unknown));
        Path styled = dir.resolve("styled.tsv");
        Files.writeString(styled, "visual/tracers\tDAY\tx/frames/f001.png\t\tdmt\n");
        assertThrows(IllegalArgumentException.class, () -> ReferenceFrames.load(styled));
        Path unstyled = dir.resolve("unstyled.tsv");
        Files.writeString(unstyled, "visual/breakthrough\tDAY\tx/frames/f001.png\t\t\n");
        assertThrows(IllegalArgumentException.class, () -> ReferenceFrames.load(unstyled));
    }

    @Test
    void trackedListCoversTheModulesWithMedia() throws IOException {
        List<Entry> entries = ReferenceFrames.load(TSV);
        Set<String> modules = entries.stream().filter(e -> e.style() < 0).map(e -> e.key().id().getPath()).collect(Collectors.toSet());
        // R1: 29 of 36 visual modules have media.
        assertEquals(29, modules.size(), () -> "modules " + modules);
        Set<String> styles = entries.stream().filter(e -> e.style() >= 0)
                .map(e -> BreakthroughStyle.byOrdinal(e.style()).getSerializedName()).collect(Collectors.toSet());
        assertEquals(Set.of("dmt", "5_meo_dmt", "ketamine"), styles);
        for (Entry e : entries) {
            assertTrue(!e.referencePath().startsWith("/") && !e.referencePath().contains(".."), e.referencePath());
            assertTrue(e.referencePath().endsWith(".png"), e.referencePath());
        }
    }

    @Test
    void trackedPathsExistLocally() throws IOException {
        Assumptions.assumeTrue(Files.isDirectory(LOCAL_REFERENCES), "no local reference folder");
        for (Entry e : ReferenceFrames.load(TSV)) {
            assertTrue(Files.isRegularFile(LOCAL_REFERENCES.resolve(e.referencePath())), e.referencePath());
        }
    }
}
