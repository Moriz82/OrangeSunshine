package moriz.orangesunshine.test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import moriz.orangesunshine.OrangeSunshine;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * The missing-art checks that the client playtests of both loaders share: the missing sprite and
 * the model loader's warnings in the client log. Client only.
 */
public final class MissingArtChecks {
    /** Client log lines about missing models and textures (art batches 2 and 3 pass condition). */
    private static final List<String> LOG_PATTERNS = List.of(
            "Missing textures", "Missing texture", "Unable to load model", "Unable to resolve texture",
            "Unresolved texture references", "Using missing texture", "Missing sprite");

    private MissingArtChecks() {
    }

    /** The sprite is the missing texture. */
    public static boolean isMissing(TextureAtlasSprite sprite) {
        return sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation());
    }

    /** The lines of the client log {@code log} about missing {@code orangesunshine} models and textures. */
    public static List<String> logProblems(Path log) {
        try {
            return Files.readAllLines(log, StandardCharsets.UTF_8).stream()
                    .filter(line -> line.contains(OrangeSunshine.MOD_ID + ":") || line.contains(OrangeSunshine.MOD_ID + "/"))
                    .filter(line -> LOG_PATTERNS.stream().anyMatch(line::contains))
                    .map(line -> "client log: " + line.strip())
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read the client log " + log, e);
        }
    }
}
