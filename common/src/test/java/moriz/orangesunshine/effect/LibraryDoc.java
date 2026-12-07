package moriz.orangesunshine.effect;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import moriz.orangesunshine.client.render.backend.PassPlan;
import net.minecraft.resources.Identifier;

/**
 * Reads the effect ids from the tables and the section 12 index of docs/effect-library.md, and the pass mask of each
 * row from its Pass and Uniforms cells.
 */
public final class LibraryDoc {
    static final Path DOC = Path.of("../docs/effect-library.md");
    private static Map<Identifier, Integer> cachedMasks;

    private static final Pattern ALIAS = Pattern.compile("^Alias of `orangesunshine:([^`]+)`");
    private static final Pattern INDEX_BULLET = Pattern.compile("^- \\*\\*(Physical|Cognitive) \\(\\w\\):\\*\\* (.*)$");
    private static final Pattern NAME = Pattern.compile("`([a-z0-9_]+)`");

    private final List<Identifier> moduleIds = new ArrayList<>();
    private final Map<Identifier, Identifier> aliases = new LinkedHashMap<>();
    private final Set<Identifier> omittedIds = new HashSet<>();
    private final Map<Identifier, Integer> passMasks = new LinkedHashMap<>();

    static LibraryDoc parse(Path file) throws IOException {
        LibraryDoc doc = new LibraryDoc();
        boolean index = false;
        for (String line : Files.readAllLines(file)) {
            if (line.startsWith("## ")) {
                index = line.startsWith("## 12.");
            }
            if (index) {
                Matcher m = INDEX_BULLET.matcher(line);
                if (m.matches()) {
                    Matcher names = NAME.matcher(m.group(2));
                    while (names.find()) {
                        doc.omittedIds.add(id(m.group(1).toLowerCase() + "/" + names.group(1)));
                    }
                }
            } else if (line.startsWith("| `orangesunshine:")) {
                String[] cells = line.substring(1).split("\\|");
                Identifier id = id(cells[0].trim().replace("`", "").substring("orangesunshine:".length()));
                String technique = cells[2].trim();
                doc.passMasks.put(id, mask(id, cells[3], cells[4]));
                Matcher alias = ALIAS.matcher(technique);
                if (alias.find()) {
                    doc.aliases.put(id, id(alias.group(1)));
                } else if (technique.startsWith("None:")) {
                    doc.omittedIds.add(id);
                } else {
                    doc.moduleIds.add(id);
                }
            }
        }
        return doc;
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("orangesunshine", path);
    }

    /**
     * The pass mask the library row of {@code key} gives (Task 4 brief): {@code F1} is {@code WARP}, {@code F2}
     * {@code COMPOSITE}, {@code F3} {@code TEMPORAL}, {@code L} {@code LOWRES}, {@code DEPTH} where the Uniforms
     * cell lists {@code UseDepth} or {@code V.*}, {@code AFTER} for after images. CPU-only rows give 0.
     */
    public static synchronized int passMask(EffectKey key) {
        if (cachedMasks == null) {
            try {
                cachedMasks = parse(DOC).passMasks;
            } catch (IOException e) {
                throw new IllegalStateException("cannot read " + DOC.toAbsolutePath(), e);
            }
        }
        Integer mask = cachedMasks.get(key.id());
        if (mask == null) {
            throw new IllegalArgumentException("no library row for " + key.id());
        }
        return mask;
    }

    private static int mask(Identifier id, String passCell, String uniformCell) {
        int mask = 0;
        for (String pass : passCell.split(",")) {
            switch (pass.trim()) {
                case "F1" -> mask |= PassPlan.WARP;
                case "F2" -> mask |= PassPlan.COMPOSITE;
                case "F3" -> mask |= PassPlan.TEMPORAL;
                case "L" -> mask |= PassPlan.LOWRES;
                default -> {
                    // ENT, CAM, SND, HUD, SRV, INP and n/a run no screen pass.
                }
            }
        }
        if (mask != 0 && (uniformCell.contains("UseDepth") || uniformCell.contains("`V.*`"))) {
            mask |= PassPlan.DEPTH;
        }
        if (id.getPath().equals("visual/after_images")) {
            mask |= PassPlan.AFTER;
        }
        return mask;
    }

    List<Identifier> moduleIds() {
        return moduleIds;
    }

    /** Alias id to target id. */
    Map<Identifier, Identifier> aliases() {
        return aliases;
    }

    Set<Identifier> omittedIds() {
        return omittedIds;
    }

    Set<Identifier> allIds() {
        Set<Identifier> all = new HashSet<>(moduleIds);
        all.addAll(aliases.keySet());
        all.addAll(aliases.values());
        all.addAll(omittedIds);
        return all;
    }
}
