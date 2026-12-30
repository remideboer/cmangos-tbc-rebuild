package org.tbc.world;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Reads the lines of a Java file for {@link ArchitectureRulesTest}: which are code, and whether its type has a header. */
final class JavaSource {
    private static final Pattern TOP_LEVEL_TYPE = Pattern.compile(
            "^(?:(?:public|final|abstract|sealed|non-sealed|strictfp) )*(?:class|interface|enum|record|@interface) \\w.*");

    private JavaSource() {}

    /** The lines that are neither blank nor only comment, so that documentation never counts as growth. */
    static List<String> codeLines(List<String> lines) {
        List<String> code = new ArrayList<>();
        boolean comment = false;
        for (String line : lines) {
            String t = line.trim();
            if (comment) {
                comment = !t.contains("*/");
            } else if (t.startsWith("/*")) {
                comment = !t.contains("*/");
            } else if (!t.isEmpty() && !t.startsWith("//")) {
                code.add(line);
            }
        }
        return code;
    }

    /** Whether Javadoc stands directly above the first top-level type, apart from its annotations. */
    static boolean typeHasJavadoc(List<String> lines) {
        int type = 0;
        while (type < lines.size() && !TOP_LEVEL_TYPE.matcher(lines.get(type)).matches()) {
            type++;
        }
        if (type == lines.size()) {
            return true;
        }
        int end = type - 1;
        while (end >= 0 && !lines.get(end).endsWith("*/")) {
            if (lines.get(end).endsWith(";")) {
                return false;
            }
            end--;
        }
        int start = end;
        while (start >= 0 && !lines.get(start).startsWith("/*")) {
            start--;
        }
        return start >= 0 && lines.get(start).startsWith("/**");
    }
}
