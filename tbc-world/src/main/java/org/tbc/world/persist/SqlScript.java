package org.tbc.world.persist;

import java.util.ArrayList;
import java.util.List;

/**
 * Cuts a file of SQL into statements, by the rules of the mysql client: a line that ends with the delimiter ends the
 * statement, and {@code DELIMITER $$} sets another one, for a trigger with semicolons of its own.
 */
final class SqlScript {
    private SqlScript() {}

    static List<String> statements(String script) {
        List<String> out = new ArrayList<>();
        StringBuilder statement = new StringBuilder();
        String delimiter = ";";
        for (String line : script.lines().map(String::stripTrailing).toList()) {
            if (line.isBlank() || line.startsWith("--")) {
                continue;
            }
            if (line.toUpperCase().startsWith("DELIMITER ")) {
                delimiter = line.substring("DELIMITER ".length()).trim();
                continue;
            }
            boolean ends = line.endsWith(delimiter);
            statement.append(ends ? line.substring(0, line.length() - delimiter.length()) : line).append('\n');
            if (ends) {
                out.add(statement.toString().strip());
                statement.setLength(0);
            }
        }
        if (!statement.isEmpty()) {
            throw new IllegalArgumentException("no " + delimiter + " after: " + statement.toString().strip());
        }
        return out;
    }
}
