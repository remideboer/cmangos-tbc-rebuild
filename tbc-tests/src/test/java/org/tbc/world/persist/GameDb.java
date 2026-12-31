package org.tbc.world.persist;

import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

/** The same as the GameDb among the tests of tbc-world, which Maven does not share with this module. */
public final class GameDb {
    private GameDb() {}

    public static DbPool h2(String name) throws SQLException {
        DbPool pool = new DbPool("jdbc:h2:mem:" + name + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "",
                name);
        create(pool);
        return pool;
    }

    public static void create(DbPool pool) throws SQLException {
        new OwnTables("game", List.of("0001_tables.sql")).update(pool);
        run(pool, "INSERT INTO own_tables_version (version, file) VALUES (2, '0002_guards.sql')");
    }

    /** A character without anything else. */
    public static void character(DbPool pool, int id, int account, String name) throws SQLException {
        run(pool, "INSERT INTO owner (id, kind) VALUES (" + id + ", 'character')",
                "INSERT INTO player_character VALUES (" + id + ", " + account + ", 1, 1, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, "
                        + "0, 12, -8949, -132, 83, 0, 60, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0)",
                "INSERT INTO character_name (character_id, name) VALUES (" + id + ", '" + name + "')");
    }

    public static void run(DbPool pool, String... sql) throws SQLException {
        try (Connection c = pool.get(); Statement st = c.createStatement()) {
            for (String one : sql) {
                st.execute(one);
            }
        }
    }
}
