package moriz.orangesunshine.client.clienttest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.clienttest.EffectScene.Variant;
import moriz.orangesunshine.effect.BreakthroughStyle;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;

/**
 * The tracked list of reference frames, {@code dev-tools/playtest/reference-frames.tsv} (Plan 4 Task 6). One row per
 * frame, tab-separated: the module path ({@code visual/tracers}), the {@link Variant}, the frame path relative to the
 * local reference root, an optional wiki level and an optional breakthrough style ({@link BreakthroughStyle}
 * serialized name). Lines that are blank or start with {@code #} are skipped. The list holds paths only: the media
 * stays local and is never committed.
 */
public final class ReferenceFrames {
    /** The list's path relative to the repository root. */
    public static final String TSV = "dev-tools/playtest/reference-frames.tsv";

    private ReferenceFrames() {
    }

    /**
     * One reference frame. {@code level} is 0 and {@code style} is -1 when the column is empty. Only
     * {@code visual/breakthrough} rows set {@code style}, and each of them must (pre-flight N7).
     */
    public record Entry(EffectKey key, Variant variant, String referencePath, int level, int style) {
    }

    public static List<Entry> load(Path tsv) {
        List<String> lines;
        try {
            lines = Files.readAllLines(tsv, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read " + tsv, e);
        }
        List<Entry> entries = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            try {
                entries.add(parse(line.split("\t", -1)));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(tsv + " line " + (i + 1) + ": " + e.getMessage(), e);
            }
        }
        return entries;
    }

    private static Entry parse(String[] cells) {
        if (cells.length < 3 || cells.length > 5) {
            throw new IllegalArgumentException("expected 3 to 5 tab-separated columns, found " + cells.length);
        }
        String path = cells[0].trim();
        EffectKey key = Effects.all().stream()
                .filter(k -> k.id().getNamespace().equals(OrangeSunshine.MOD_ID) && k.id().getPath().equals(path))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown effect " + path));
        Variant variant = Variant.valueOf(cells[1].trim());
        String reference = cells[2].trim();
        if (reference.isEmpty() || reference.startsWith("/") || reference.contains("..")) {
            throw new IllegalArgumentException("reference path must be relative and inside the reference root: " + reference);
        }
        String levelCell = cells.length > 3 ? cells[3].trim() : "";
        int level = levelCell.isEmpty() ? 0 : Integer.parseInt(levelCell);
        String styleCell = cells.length > 4 ? cells[4].trim() : "";
        int style = -1;
        if (!styleCell.isEmpty()) {
            for (BreakthroughStyle candidate : BreakthroughStyle.values()) {
                if (candidate.getSerializedName().equals(styleCell)) {
                    style = candidate.ordinal();
                }
            }
            if (style < 0) {
                throw new IllegalArgumentException("unknown breakthrough style " + styleCell);
            }
        }
        boolean breakthrough = key.equals(Effects.BREAKTHROUGH);
        if (breakthrough != (style >= 0)) {
            throw new IllegalArgumentException(breakthrough ? "a breakthrough row needs a style" : "only breakthrough rows set a style");
        }
        if (level < 0 || level > Math.max(EffectExpectations.levels(key), 0) || level > 0 && EffectExpectations.levels(key) == 0) {
            throw new IllegalArgumentException("level " + level + " for " + path + " with " + EffectExpectations.levels(key) + " levels");
        }
        return new Entry(key, variant, reference, level, style);
    }

    /** {@value #TSV} in the working folder or the nearest parent that has it. */
    public static Path locate() {
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            Path tsv = dir.resolve(TSV);
            if (Files.isRegularFile(tsv)) {
                return tsv;
            }
        }
        throw new IllegalStateException("no " + TSV + " in " + Path.of("").toAbsolutePath() + " or a parent folder");
    }
}
