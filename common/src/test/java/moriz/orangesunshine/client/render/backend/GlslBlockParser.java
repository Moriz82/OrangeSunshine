package moriz.orangesunshine.client.render.backend;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Test helper: reads the {@code layout(std140) uniform Name { ... };} blocks of a GLSL file. */
final class GlslBlockParser {
    private static final Pattern BLOCK =
            Pattern.compile("layout\\s*\\(\\s*std140\\s*\\)\\s*uniform\\s+(\\w+)\\s*\\{([^}]*)\\}");
    private static final Pattern FIELD = Pattern.compile("^(\\w+)\\s+(\\w+)$");

    /** One uniform block: its name and its fields in declaration order. */
    record Std140Block(String name, List<String> fieldsInOrder, List<String> typesInOrder) {
    }

    private GlslBlockParser() {
    }

    /** Returns every std140 block of {@code source}, in file order. Comments are ignored. */
    static List<Std140Block> parseAll(String source) {
        String code = source.replaceAll("(?s)/\\*.*?\\*/", " ").replaceAll("//[^\n]*", " ");
        List<Std140Block> blocks = new ArrayList<>();
        Matcher m = BLOCK.matcher(code);
        while (m.find()) {
            List<String> names = new ArrayList<>();
            List<String> types = new ArrayList<>();
            for (String decl : m.group(2).split(";")) {
                String trimmed = decl.strip().replaceAll("\\s+", " ");
                if (trimmed.isEmpty()) {
                    continue;
                }
                Matcher f = FIELD.matcher(trimmed);
                if (!f.matches()) {
                    throw new IllegalArgumentException("unparsable field '" + trimmed + "' in block " + m.group(1));
                }
                types.add(f.group(1));
                names.add(f.group(2));
            }
            blocks.add(new Std140Block(m.group(1), List.copyOf(names), List.copyOf(types)));
        }
        return blocks;
    }
}
