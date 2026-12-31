package org.tbc.world.persist;

import org.tbc.common.Conf;
import org.tbc.common.DbPool;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Copies the character database of CMaNGOS, as this server used it before, into a new game database on the same MySQL
 * server. It only reads the old one. All or nothing: it is one transaction. What is not copied is in the report.
 *
 * <p>Run it with {@code java -cp tbc-world.jar org.tbc.world.persist.CmangosConverter <conf file> <old database>}; see
 * docs/game-database.md.
 *
 * <p>Changes when: rows turn up in an old database that it does not understand.
 * <p>Works with: {@code db/convert/cmangos.sql} (what fits in a query), {@link CmangosItems} (items, letters and
 * auctions), {@link OwnTables} (makes the new tables).
 */
public final class CmangosConverter {
    private static final Pattern NAME = Pattern.compile("\\{old\\.(\\w+)(?:\\.(\\w+)\\|([^}]*))?}");
    /** What belongs to one character, and the column that says to which. */
    private static final List<List<String>> OF_A_CHARACTER = List.of(
            List.of("character_spell", "guid"), List.of("character_skills", "guid"), List.of("character_action", "guid"),
            List.of("character_aura", "guid"), List.of("character_spell_cooldown", "guid"),
            List.of("character_reputation", "guid"), List.of("character_queststatus", "guid"),
            List.of("character_daily_quest", "guid"), List.of("character_homebind", "guid"),
            List.of("character_social", "guid"), List.of("character_social", "friend"),
            List.of("character_account_data", "guid"), List.of("character_pet", "owner"),
            List.of("character_hero_stats", "guid"), List.of("character_hero_trainer_tier", "guid"),
            List.of("mail", "receiver"));
    /** Read by code instead of by the script. The last two say which updates a database has had. */
    private static final List<String> READ_ELSEWHERE = List.of("item_instance", "character_inventory", "mail",
            "mail_items", "item_text", "auction", "character_tutorial", "worldsim_habitat", "character_db_version",
            "own_tables_version");

    private final Connection c;
    private final String old;
    private final Set<String> columns = new HashSet<>();
    private final Set<String> tables = new TreeSet<>();
    private final Set<String> read = new HashSet<>(READ_ELSEWHERE);
    private final List<String> report = new ArrayList<>();

    private CmangosConverter(Connection c, String old) {
        this.c = c;
        this.old = old;
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            System.err.println("usage: CmangosConverter <conf file> <old database>");
            System.exit(2);
        }
        Conf.DbInfo db = Conf.load(Path.of(args[0]), "Mangosd_").db("CharacterDatabaseInfo");
        try (DbPool game = new DbPool(db.jdbcUrl(), db.user(), db.password(), "convert")) {
            convert(game, args[1]).forEach(System.out::println);
        }
    }

    /** @return what was copied and what was not, in lines for people */
    static List<String> convert(DbPool game, String old) throws SQLException {
        if (!old.matches("\\w+")) {
            throw new IllegalArgumentException("not the name of a database: " + old);
        }
        OwnTables.GAME.update(game);
        try (Connection c = game.get()) {
            c.setAutoCommit(false);
            try {
                CmangosConverter converter = new CmangosConverter(c, "`" + old + "`");
                converter.run(old);
                c.commit();
                return converter.report;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(true);
            }
        }
    }

    private void run(String name) throws SQLException {
        if (count("player_character") > 0) {
            throw new SQLException("the new database already has characters");
        }
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT table_name, column_name FROM information_schema.columns WHERE table_schema = ?")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    columns.add(rs.getString(1).toLowerCase(Locale.ROOT));
                    tables.add(rs.getString(1).toLowerCase(Locale.ROOT));
                    columns.add((rs.getString(1) + "." + rs.getString(2)).toLowerCase(Locale.ROOT));
                }
            }
        }
        if (!columns.contains("characters")) {
            throw new SQLException("there are no characters in " + name);
        }
        for (String sql : SqlScript.statements(script())) {
            String complete = complete(sql);
            if (complete != null) {
                ItemPersist.update(c, complete);
            }
        }
        copyNumbers();
        CmangosItems.copy(c, old, report);
        tell();
    }

    /** The names filled in, or null when the old database lacks one of the tables. */
    private String complete(String sql) {
        Matcher m = NAME.matcher(sql);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String table = m.group(1).toLowerCase(Locale.ROOT);
            read.add(table);
            if (m.group(2) != null) {
                boolean has = columns.contains(table + "." + m.group(2).toLowerCase(Locale.ROOT));
                m.appendReplacement(out, Matcher.quoteReplacement(has ? m.group(2) : m.group(3)));
            } else if (columns.contains(table)) {
                m.appendReplacement(out, Matcher.quoteReplacement(old + "." + m.group(1)));
            } else {
                report.add("the old database has no " + m.group(1));
                return null;
            }
        }
        return m.appendTail(out).toString();
    }

    private static String script() {
        try (InputStream in = CmangosConverter.class.getResourceAsStream("/db/convert/cmangos.sql")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private interface Row {
        void read(ResultSet rs, List<List<Object>> into) throws SQLException;
    }

    /** Columns that hold a list of numbers as text. */
    private void copyNumbers() throws SQLException {
        copy("SELECT guid, exploredZones FROM " + old + ".characters",
                Upsert.of("character_explored_area", "character_id", "area_bit"),
                (rs, out) -> bits(numbers(rs.getString(2)), bit -> out.add(List.of(rs.getInt(1), bit))));
        copy("SELECT guid, taximask FROM " + old + ".characters",
                Upsert.of("character_taxi_node", "character_id", "taxi_node_id"),
                (rs, out) -> bits(numbers(rs.getString(2)), bit -> out.add(List.of(rs.getInt(1), bit + 1))));
        if (columns.contains("character_tutorial")) {
            copy("SELECT account, CONCAT_WS(' ', tut0, tut1, tut2, tut3, tut4, tut5, tut6, tut7) FROM " + old
                            + ".character_tutorial", Upsert.of("account_tutorial", "account_id", "tutorial_id"),
                    (rs, out) -> bits(numbers(rs.getString(2)), bit -> out.add(List.of(rs.getInt(1), bit))));
        }
        if (columns.contains("worldsim_habitat")) {
            copy("SELECT id, missing FROM " + old + ".worldsim_habitat",
                    Upsert.of("habitat_missing", "habitat", "spawn_id"), (rs, out) -> {
                        for (long spawn : numbers(rs.getString(2).replace(',', ' '))) {
                            out.add(List.of(rs.getString(1), (int) spawn));
                        }
                    });
        }
        // abdata: kind and spell or command of each of the ten buttons. Half a bar is no bar.
        copy("SELECT owner, number, abdata FROM old_pet",
                Upsert.of("character_pet_button", "character_id", "number", "button", "action_type", "action_id"),
                (rs, out) -> {
                    long[] words = numbers(rs.getString(3));
                    for (int i = 0; words.length == 20 && i < words.length; i += 2) {
                        if (words[i] != 0 || words[i + 1] != 0) {
                            out.add(List.of(rs.getInt(1), rs.getInt(2), i / 2, (int) words[i], (int) words[i + 1]));
                        }
                    }
                });
        ItemPersist.update(c, "DROP TEMPORARY TABLE old_pet");
    }

    private void copy(String sql, Upsert into, Row row) throws SQLException {
        List<List<Object>> rows = new ArrayList<>();
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                row.read(rs, rows);
            }
        }
        into.write(c, rows);
    }

    private interface Bit {
        void set(int bit) throws SQLException;
    }

    private static void bits(long[] words, Bit each) throws SQLException {
        for (int bit = 0; bit < words.length * Integer.SIZE; bit++) {
            if ((words[bit / Integer.SIZE] >>> bit % Integer.SIZE & 1) != 0) {
                each.set(bit);
            }
        }
    }

    /** What is no number counts as 0, as it always did. */
    static long[] numbers(String text) {
        String[] words = text == null || text.isBlank() ? new String[0] : text.trim().split("\\s+");
        long[] out = new long[words.length];
        for (int i = 0; i < words.length; i++) {
            out[i] = words[i].matches("-?\\d{1,18}") ? Long.parseLong(words[i]) : 0;
        }
        return out;
    }

    private void tell() throws SQLException {
        report.add(0, count("character_name") + " characters, " + count("archived_character") + " deleted ones that are "
                + "still kept, " + count("item") + " items, " + count("mail") + " letters, " + count("auction")
                + " auctions");
        names("a character without a name of its own gets a new one at login", "SELECT p.id, '' FROM player_character p "
                + "LEFT JOIN character_name n ON n.character_id = p.id LEFT JOIN archived_character a "
                + "ON a.character_id = p.id WHERE n.name IS NULL AND a.character_id IS NULL");
        for (List<String> of : OF_A_CHARACTER) {
            if (columns.contains(of.get(0))) {
                names("not copied: rows in " + of.get(0) + " of characters that do not exist, by " + of.get(1),
                        "SELECT " + of.get(1) + ", CONCAT(COUNT(*), 'x') FROM " + old + "." + of.get(0) + " WHERE "
                                + of.get(1) + " NOT IN (SELECT id FROM player_character) GROUP BY " + of.get(1));
            }
        }
        names("not copied: pets that their owner cannot have", "SELECT pet.id, CONCAT('of ', pet.owner) FROM " + old
                + ".character_pet pet JOIN player_character p ON p.id = pet.owner WHERE NOT EXISTS (SELECT 1 FROM "
                + "character_pet n WHERE n.character_id = pet.owner AND n.creature_id = pet.entry)");
        names("not copied: items", "SELECT guid, CONCAT(count, ' of kind ', itemEntry, ', owner ', owner_guid) FROM "
                + old + ".item_instance WHERE guid NOT IN (SELECT id FROM item)");
        for (String table : tables) {
            int rows = read.contains(table) ? 0 : count(old + "." + table);
            if (rows > 0) {
                report.add("not copied, because this server does not use it: " + table + ", " + rows + " rows");
            }
        }
    }

    private void names(String what, String sql) throws SQLException {
        List<String> found = new ArrayList<>();
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                found.add((rs.getString(1) + " " + rs.getString(2)).trim());
            }
        }
        if (!found.isEmpty()) {
            report.add(what + ": " + found.size() + " (" + String.join("; ", found) + ")");
        }
    }

    private int count(String table) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
