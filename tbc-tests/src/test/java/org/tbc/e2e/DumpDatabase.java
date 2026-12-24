package org.tbc.e2e;

import org.tbc.common.DbPool;

import java.io.BufferedReader;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The world database of the lab, in H2: the snapshot in {@code database_backup} with the levels of {@code tbc-db/Full_DB}.
 * The snapshot has the spawns and scripts that the lab world loads, but was made while all creatures had a lowered level;
 * the target frame of the client shows the original ones. Reading takes a while, so the result stays in {@code target/}
 * until a file changes. The live database is never opened.
 */
final class DumpDatabase {
    /** Raise this when the import below changes, so that an older copy is not used. */
    private static final int VERSION = 3;
    private static final Pattern CREATE = Pattern.compile("CREATE TABLE `(\\w+)` \\(");
    private static final Pattern COLUMN = Pattern.compile("\\s+`(\\w+)` (\\w+).*");
    /** Not the keys on the first letters of a text. */
    private static final Pattern KEY = Pattern.compile("\\s+(?:PRIMARY |UNIQUE )?KEY(?: `\\w+`)? (\\((?:`\\w+`,?)+\\))");
    private static final Pattern INSERT = Pattern.compile("INSERT INTO `(\\w+)`.*");
    /** Bit masks of 64 bits; H2 only has the signed type. */
    private static final Pattern UNSIGNED = Pattern.compile("(?<=[,(])\\d{19,20}(?=[,)])");
    private static final Set<String> LARGE_AND_UNUSED = Set.of("creature_loot_template", "gameobject_loot_template",
            "fishing_loot_template", "item_loot_template", "pickpocketing_loot_template", "page_text", "npc_text");

    private DumpDatabase() {}

    record Dumps(Path snapshot, Path levels) {}

    /** The two dumps next to this checkout, or null when one is not there. */
    static Dumps find() throws IOException {
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            Path snapshot = dir.resolve("database_backup").resolve("tbcmangos_lowlevel_snapshot.sql");
            Path folder = dir.resolve("tbc-db").resolve("Full_DB");
            if (Files.isRegularFile(snapshot) && Files.isDirectory(folder)) {
                try (Stream<Path> files = Files.list(folder)) {
                    Path levels = files.filter(f -> f.toString().endsWith(".sql")).sorted().findFirst().orElse(null);
                    return levels == null ? null : new Dumps(snapshot, levels);
                }
            }
        }
        return null;
    }

    static DbPool open(Dumps dumps) throws IOException, SQLException {
        Path dir = Files.createDirectories(Path.of("target", "tbcdb").toAbsolutePath());
        String name = "v" + VERSION + "-" + stamp(dumps.snapshot()) + "-" + stamp(dumps.levels());
        Path done = dir.resolve(name + ".done");
        DbPool pool = new DbPool("jdbc:h2:file:" + dir.resolve(name).toString().replace('\\', '/')
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE", "sa", "", "tbcdb");
        if (!Files.exists(done)) {
            try (Connection c = pool.get(); Statement s = c.createStatement()) {
                s.execute("DROP ALL OBJECTS");
                read(dumps.snapshot(), s, table -> !LARGE_AND_UNUSED.contains(table), "");
                read(dumps.levels(), s, "creature_template"::equals, "_original");
                s.execute("UPDATE creature_template t SET (MinLevel, MaxLevel) = (SELECT o.MinLevel, o.MaxLevel "
                        + "FROM creature_template_original o WHERE o.Entry = t.Entry) "
                        + "WHERE EXISTS (SELECT 1 FROM creature_template_original o WHERE o.Entry = t.Entry)");
            }
            Files.createFile(done);
        }
        return pool;
    }

    private static String stamp(Path file) throws IOException {
        return Files.size(file) + "-" + Files.getLastModifiedTime(file).toMillis();
    }

    private static void read(Path dump, Statement s, Predicate<String> wanted, String suffix)
            throws IOException, SQLException {
        List<String> indexes = new ArrayList<>();
        try (BufferedReader in = Files.newBufferedReader(dump, StandardCharsets.UTF_8)) {
            String table = null;
            List<String> columns = new ArrayList<>();
            StringBuilder insert = null;
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                Matcher m;
                if (insert != null) {
                    insert.append('\n').append(line);
                } else if ((m = CREATE.matcher(line)).lookingAt() && wanted.test(m.group(1))) {
                    table = m.group(1) + suffix;
                    columns.clear();
                } else if (table != null && (m = COLUMN.matcher(line)).matches()) {
                    columns.add("`" + m.group(1) + "` " + type(m.group(2)));
                } else if (table != null && (m = KEY.matcher(line)).lookingAt()) {
                    indexes.add("CREATE INDEX ON `" + table + "` " + m.group(1));
                } else if (table != null && line.startsWith(")")) {
                    s.execute("CREATE TABLE `" + table + "` (" + String.join(", ", columns) + ")");
                    table = null;
                } else if ((m = INSERT.matcher(line)).lookingAt() && wanted.test(m.group(1))) {
                    insert = new StringBuilder("INSERT INTO `").append(m.group(1)).append(suffix)
                            .append(line, m.end(1), line.length());
                }
                if (insert != null && line.endsWith(";")) {
                    s.execute(literals(insert));
                    insert = null;
                }
            }
        }
        for (String index : indexes) {
            s.execute(index);
        }
    }

    private static String type(String mysql) {
        String t = mysql.toLowerCase();
        if (t.endsWith("int")) {
            return "BIGINT";
        }
        return t.equals("float") || t.equals("double") || t.equals("decimal") ? "DOUBLE PRECISION" : "VARCHAR";
    }

    /** MySQL writes a quote in a text as {@code \'}, H2 wants {@code ''}. */
    private static String literals(CharSequence sql) {
        StringBuilder out = new StringBuilder(sql.length());
        for (int i = 0; i < sql.length(); i++) {
            char ch = sql.charAt(i);
            if (ch != '\\' || i + 1 == sql.length()) {
                out.append(ch);
                continue;
            }
            char next = sql.charAt(++i);
            out.append(switch (next) {
                case '\'' -> "''";
                case 'n' -> "\n";
                case 'r' -> "\r";
                case 't' -> "\t";
                case '0' -> "";
                default -> String.valueOf(next);
            });
        }
        return UNSIGNED.matcher(out).replaceAll(n -> String.valueOf(new BigInteger(n.group()).longValue()));
    }
}
