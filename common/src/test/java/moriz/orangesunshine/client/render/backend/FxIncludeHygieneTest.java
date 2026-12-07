package moriz.orangesunshine.client.render.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Canonical {@code include/fx/} bodies stay era neutral: file-scope declarations belong to the wrappers (library section 10). */
class FxIncludeHygieneTest {
    private static final List<String> EXPECTED = List.of(
            "common", "world", "visual_drifting", "heat", "double_vision", "symmetry", "cells", "twist", "depth_warp",
            "lens", "colour", "patterning", "geometry", "internal", "recursion", "edges", "chroma", "liquid", "acuity",
            "blur_mix", "diffraction", "after", "radial_blur", "vignette", "tracers", "slicing", "breakthrough",
            "being");

    private static Path fxDir() throws URISyntaxException {
        var url = FxIncludeHygieneTest.class.getResource("/assets/orangesunshine/shaders/include/fx");
        assertNotNull(url, "include/fx directory is missing");
        return Path.of(url.toURI());
    }

    private static List<Path> fxIncludes() throws IOException, URISyntaxException {
        try (Stream<Path> s = Files.list(fxDir())) {
            return s.filter(p -> p.toString().endsWith(".glsl")).sorted().toList();
        }
    }

    @Test
    void fxFileSetIsExactlyTheLibraryList() throws IOException, URISyntaxException {
        TreeSet<String> found = new TreeSet<>();
        for (Path p : fxIncludes()) {
            String n = p.getFileName().toString();
            found.add(n.substring(0, n.length() - ".glsl".length()));
        }
        assertEquals(new TreeSet<>(EXPECTED), found); // digital.glsl is removed with the digital look (A1)
        assertFalse(Files.exists(fxDir().resolve("digital.glsl")));
    }

    @Test
    void fxIncludesAreEraNeutral() throws IOException, URISyntaxException {
        // file-scope declarations only: a function parameter on its own line passes
        Pattern bad = Pattern.compile("^(#version.*|(uniform|in|out|layout)\\b.*;)\\s*$", Pattern.MULTILINE);
        List<Path> files = fxIncludes();
        assertFalse(files.isEmpty());
        for (Path p : files) {
            assertFalse(bad.matcher(Files.readString(p)).find(), p.toString());
        }
    }

    @Test
    void fxIncludesHaveFunctionsAndNoImportCycles() throws IOException, URISyntaxException {
        Pattern fn = Pattern.compile("^(float|vec2|vec3|vec4|int|bool|mat2|void)\\s+fx_\\w+\\s*\\(", Pattern.MULTILINE);
        for (Path p : fxIncludes()) {
            String src = Files.readString(p);
            boolean common = p.getFileName().toString().equals("common.glsl");
            assertTrue(common || fn.matcher(src).find(), p + " defines at least one fx_ function");
            assertFalse(src.contains("#moj_import"), p + " has no imports, so the wrapper owns the include order");
        }
    }
}
