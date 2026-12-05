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
import net.minecraft.resources.Identifier;

/** Reads the effect ids from the tables and the section 12 index of docs/effect-library.md. */
final class LibraryDoc {
    private static final Pattern ALIAS = Pattern.compile("^Alias of `orangesunshine:([^`]+)`");
    private static final Pattern INDEX_BULLET = Pattern.compile("^- \\*\\*(Physical|Cognitive) \\(\\w\\):\\*\\* (.*)$");
    private static final Pattern NAME = Pattern.compile("`([a-z0-9_]+)`");

    private final List<Identifier> moduleIds = new ArrayList<>();
    private final Map<Identifier, Identifier> aliases = new LinkedHashMap<>();
    private final Set<Identifier> omittedIds = new HashSet<>();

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
