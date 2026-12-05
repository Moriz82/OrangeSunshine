package moriz.orangesunshine.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Source checks of the mod's block entity renderers. The client render itself does not run in the
 * test suites, so these checks catch the two mistakes that made barrels invisible.
 */
class BlockEntityRendererSourceTest {
    private static final Path BLOCKS = Path.of("src/main/java/moriz/orangesunshine/client/render/blocks");
    private static final Path RENDER = Path.of("src/main/java/moriz/orangesunshine/client/render");
    private static final Path ASSETS = Path.of("src/main/resources/assets/orangesunshine");

    /**
     * A renderer that overrides {@code extractRenderState} must call the default method or
     * {@code BlockEntityRenderState.extractBase}. They set the block position, light and break
     * progress of the render state. Without them the block draws at the world origin, unlit.
     * Every block entity renderer of the mod is checked, with no exception (ruling P3-R25).
     */
    @Test
    void extractRenderStateKeepsTheBaseExtraction() throws IOException {
        List<Path> files;
        try (Stream<Path> stream = Files.list(BLOCKS)) {
            files = stream.filter(p -> p.toString().endsWith("Renderer.java")).sorted().toList();
        }
        assertTrue(files.size() >= 9, "block entity renderer sources not found in " + BLOCKS.toAbsolutePath());
        Set<String> without = new TreeSet<>();
        for (Path file : files) {
            String text = Files.readString(file);
            if (text.contains("void extractRenderState(")
                    && !text.contains("BlockEntityRenderer.super.extractRenderState(")
                    && !text.contains("BlockEntityRenderState.extractBase(")) {
                without.add(file.getFileName().toString());
            }
        }
        assertEquals(Set.of(), without, "renderers without the base extraction");
    }

    /**
     * The renderer poses a model when it draws it ({@code Model.setupAnim}), and the default
     * {@code setupAnim} resets the pose. So the barrel model sets its pose in {@code setupAnim}.
     */
    @Test
    void barrelModelPosesItselfInSetupAnim() throws IOException {
        String text = Files.readString(BLOCKS.resolve("BarrelModel.java"));
        assertTrue(text.contains("extends Model<BarrelRenderState>"), "BarrelModel is a Model<BarrelRenderState>");
        assertTrue(text.contains("public void setupAnim(BarrelRenderState state)"), "BarrelModel overrides setupAnim");
    }

    /**
     * The rift jar model opens its cork and lifts its knot from the render state. It sets that
     * pose in {@code setupAnim}, as the barrel model does (ruling P3-R25).
     */
    @Test
    void riftJarModelPosesItselfInSetupAnim() throws IOException {
        String text = Files.readString(BLOCKS.resolve("RiftJarModel.java"));
        assertTrue(text.contains("extends Model<RiftJarRenderState>"), "RiftJarModel is a Model<RiftJarRenderState>");
        assertTrue(text.contains("public void setupAnim(RiftJarRenderState state)"), "RiftJarModel overrides setupAnim");
    }

    /**
     * Every model submit names tint, sprite and outline colour ({@code submitModel} with 10
     * arguments). The 8-argument form takes the outline colour in the place of a tint: a renderer
     * that passed its tint there drew the barrels, the rift jar and the peyote as flat white
     * silhouettes.
     */
    @Test
    void modelSubmitsNameTintSpriteAndOutline() throws IOException {
        Set<String> wrong = new TreeSet<>();
        for (Path file : rendererSources()) {
            String text = Files.readString(file);
            for (String args : callArguments(text, ".submitModel(")) {
                List<String> parts = splitTopLevel(args);
                if (parts.size() != 10 || !parts.get(8).strip().equals("0")) {
                    wrong.add(file.getFileName() + ": submitModel(" + args.replaceAll("\\s+", " ") + ")");
                }
            }
        }
        assertEquals(Set.of(), wrong, "model submits without an explicit tint, sprite and outline colour 0");
    }

    /**
     * A submitted geometry renderer runs after {@code submit} returned. It must draw with its own
     * {@code pose} and never with the caller's pose stack ({@code matrices}): that stack then
     * holds another transform, and the rift jar drew its rift on the screen instead of in the jar.
     * Its body must also draw something (no stub).
     */
    @Test
    void geometryRenderersDrawWithTheirOwnPose() throws IOException {
        Set<String> wrong = new TreeSet<>();
        for (Path file : rendererSources()) {
            String text = Files.readString(file);
            for (String args : callArguments(text, ".submitCustomGeometry(")) {
                List<String> parts = splitTopLevel(args);
                String lambda = parts.get(parts.size() - 1);
                String body = lambda.substring(lambda.indexOf("->") + 2).replaceAll("//[^\\n]*", "").strip();
                if (Pattern.compile("\\bmatrices\\b").matcher(body).find()) {
                    wrong.add(file.getFileName() + ": uses matrices in " + lambda.strip().split("\\n")[0]);
                }
                if (body.replaceAll("[{}\\s;]", "").isEmpty()) {
                    wrong.add(file.getFileName() + ": empty geometry renderer");
                }
            }
        }
        assertEquals(Set.of(), wrong, "geometry renderers that use the caller's pose stack or draw nothing");
    }

    /** Every block entity renderer's {@code submit} hands something to the collector (no stub body). */
    @Test
    void submitBodiesSubmitSomething() throws IOException {
        Set<String> stubs = new TreeSet<>();
        for (Path file : rendererSources()) {
            String text = Files.readString(file);
            int start = text.indexOf("public void submit(");
            assertTrue(start >= 0, file.getFileName() + " has a submit method");
            String body = methodBody(text, start).replaceAll("//[^\\n]*", "");
            if (!Pattern.compile("\\bcollector\\b").matcher(body).find()) {
                stubs.add(file.getFileName().toString());
            }
        }
        assertEquals(Set.of(), stubs, "submit methods that never use the collector");
    }

    /** Every texture a renderer names as a literal ({@code OrangeSunshine.id("textures/...")}) exists. */
    @Test
    void rendererTexturesExist() throws IOException {
        Pattern literal = Pattern.compile("OrangeSunshine\\.id\\(\"(textures/[^\"]+\\.png)\"\\)");
        Pattern indexed = Pattern.compile("IntStream\\.range\\(0, (\\d+)\\)\\s*\\.mapToObj\\(i -> OrangeSunshine\\.id\\(\"(textures/[^\"]+)\" \\+ i \\+ \"(\\.png)\"\\)\\)");
        List<String> checked = new ArrayList<>();
        Set<String> missing = new TreeSet<>();
        List<Path> files;
        try (Stream<Path> stream = Files.walk(RENDER)) {
            files = stream.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
        for (Path file : files) {
            String text = Files.readString(file);
            Matcher m = literal.matcher(text);
            while (m.find()) {
                checked.add(m.group(1));
            }
            Matcher n = indexed.matcher(text);
            while (n.find()) {
                for (int i = 0; i < Integer.parseInt(n.group(1)); i++) {
                    checked.add(n.group(2) + i + n.group(3));
                }
            }
        }
        // Barrels pick textures/entity/barrel/<block id>.png.
        try (Stream<Path> stream = Files.list(ASSETS.resolve("blockstates"))) {
            stream.map(p -> p.getFileName().toString())
                    .filter(name -> name.endsWith("_barrel.json"))
                    .forEach(name -> checked.add("textures/entity/barrel/" + name.replace(".json", ".png")));
        }
        for (String texture : checked) {
            if (!Files.isRegularFile(ASSETS.resolve(texture))) {
                missing.add(texture);
            }
        }
        assertTrue(checked.size() >= 6 + 4 + 2 + 8, "renderer textures found: " + checked);
        assertEquals(Set.of(), missing, "renderer textures without a file");
    }

    /**
     * Each placeable drink has the item model definitions the renderer draws
     * ({@code items/<id>_on_ground} and {@code items/<id>_on_ground_fluid}), and every face of its
     * fluid model takes the fluid tint ({@code tintindex} 0).
     */
    @Test
    void placeableDrinksHaveGroundModels() throws IOException {
        JsonObject config = JsonParser.parseString(Files.readString(ASSETS.resolve("placeable_drinks.json"))).getAsJsonObject();
        Set<String> wrong = new TreeSet<>();
        int count = 0;
        for (JsonElement value : config.getAsJsonArray("values")) {
            String path = value.getAsJsonObject().get("id").getAsString().replace("orangesunshine:", "");
            count++;
            for (String suffix : List.of("_on_ground", "_on_ground_fluid")) {
                Path definition = ASSETS.resolve("items/" + path + suffix + ".json");
                if (!Files.isRegularFile(definition)) {
                    wrong.add("missing " + definition.getFileName());
                    continue;
                }
                String model = JsonParser.parseString(Files.readString(definition)).getAsJsonObject()
                        .getAsJsonObject("model").get("model").getAsString();
                if (!model.equals("orangesunshine:item/" + path + suffix)) {
                    wrong.add(definition.getFileName() + " names " + model);
                }
            }
            JsonObject fluid = JsonParser.parseString(Files.readString(ASSETS.resolve("models/item/" + path + "_on_ground_fluid.json"))).getAsJsonObject();
            for (JsonElement element : fluid.getAsJsonArray("elements")) {
                for (var face : element.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                    JsonObject faceObject = face.getValue().getAsJsonObject();
                    if (!faceObject.has("tintindex") || faceObject.get("tintindex").getAsInt() != 0) {
                        wrong.add(path + "_on_ground_fluid face " + face.getKey() + " has no tintindex 0");
                    }
                }
            }
        }
        assertTrue(count >= 5, "placeable drinks found: " + count);
        assertEquals(Set.of(), wrong, "placeable drink model problems");
    }

    /**
     * The peyote plant is drawn by its block entity renderer only. Its block model gives only the
     * particle texture, so no second, flat plant shows under the entity model.
     */
    @Test
    void peyotePlantBlockModelHasNoGeometry() throws IOException {
        JsonObject variants = JsonParser.parseString(Files.readString(ASSETS.resolve("blockstates/peyote_plant.json")))
                .getAsJsonObject().getAsJsonObject("variants");
        Set<String> wrong = new TreeSet<>();
        for (var variant : variants.entrySet()) {
            String model = variant.getValue().getAsJsonObject().get("model").getAsString().replace("orangesunshine:", "");
            JsonObject json = JsonParser.parseString(Files.readString(ASSETS.resolve("models/" + model + ".json"))).getAsJsonObject();
            if (json.has("parent") || json.has("elements")) {
                wrong.add(variant.getKey() + " -> " + model);
            }
        }
        assertEquals(Set.of(), wrong, "peyote_plant variants with block geometry");
    }

    private static List<Path> rendererSources() throws IOException {
        try (Stream<Path> stream = Files.list(BLOCKS)) {
            return stream.filter(p -> p.toString().endsWith("Renderer.java")).sorted().toList();
        }
    }

    /** The argument text of every call {@code name(...)} in {@code text}, with nested brackets kept. */
    private static List<String> callArguments(String text, String name) {
        List<String> calls = new ArrayList<>();
        int from = 0;
        while ((from = text.indexOf(name, from)) >= 0) {
            int open = from + name.length() - 1;
            int depth = 0;
            int i = open;
            for (; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c == '(' || c == '{' || c == '[') {
                    depth++;
                } else if (c == ')' || c == '}' || c == ']') {
                    depth--;
                    if (depth == 0) {
                        break;
                    }
                }
            }
            calls.add(text.substring(open + 1, i));
            from = i;
        }
        return calls;
    }

    /** Splits an argument list at the commas outside brackets. */
    private static List<String> splitTopLevel(String args) {
        List<String> parts = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i < args.length(); i++) {
            char c = args.charAt(i);
            if (c == '(' || c == '{' || c == '[') {
                depth++;
            } else if (c == ')' || c == '}' || c == ']') {
                depth--;
            } else if (c == ',' && depth == 0) {
                parts.add(args.substring(start, i));
                start = i + 1;
            }
        }
        parts.add(args.substring(start));
        return parts;
    }

    /** The text between the braces of the method that starts at {@code start}. */
    private static String methodBody(String text, int start) {
        int open = text.indexOf('{', start);
        int depth = 0;
        for (int i = open; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return text.substring(open + 1, i);
                }
            }
        }
        throw new IllegalStateException("unbalanced braces after " + start);
    }
}
