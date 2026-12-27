package org.tbc.world.persist;

import org.tbc.common.DbPool;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.Statement;
import java.util.Arrays;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * CMaNGOS character_tutorial — account-scoped tut0..tut7 survive store reload (memory + SQL).
 */
class CharacterStoreTutorialTest {
    @Test
    void saveWhenInMemoryShouldReloadTutorialsForAccount() {
        CharacterStore store = new CharacterStore(null);
        int[] cleared = new int[8];
        Arrays.fill(cleared, 0xFFFFFFFF);
        store.saveTutorials(9, cleared);
        assertArrayEquals(cleared, store.loadTutorials(9));
        assertArrayEquals(new int[8], store.loadTutorials(10));
    }

    @Test
    void saveWhenDatabaseConnectedShouldReloadFromSql() throws Exception {
        String url = "jdbc:h2:mem:tutorial_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "tutorial-test")) {
            try (Connection c = chars.get(); Statement st = c.createStatement()) {
                st.execute("""
                        CREATE TABLE character_tutorial (
                          account INT PRIMARY KEY,
                          tut0 INT, tut1 INT, tut2 INT, tut3 INT,
                          tut4 INT, tut5 INT, tut6 INT, tut7 INT)
                        """);
            }
            CharacterStore store = new CharacterStore(chars);
            int[] bits = new int[]{1, 2, 3, 4, 5, 6, 7, 8};
            store.saveTutorials(3, bits);
            CharacterStore again = new CharacterStore(chars);
            assertArrayEquals(bits, again.loadTutorials(3));
            assertEquals(0, again.loadTutorials(99)[0]);
        }
    }

    /** TP-SL34-912, D-67: tip 31 is the highest bit of its column, and "clear all" sets that bit in all eight. */
    @Test
    void saveWhenHighestBitIsSetShouldReloadFromAnUnsignedColumn() throws Exception {
        String url = "jdbc:h2:mem:tutorial_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "tutorial-test")) {
            try (Connection c = chars.get(); Statement st = c.createStatement()) {
                // H2 has no unsigned columns; the check refuses what MySQL refuses.
                StringBuilder words = new StringBuilder();
                for (int i = 0; i < 8; i++) {
                    words.append(", tut").append(i).append(" BIGINT CHECK (tut").append(i)
                            .append(" BETWEEN 0 AND 4294967295)");
                }
                st.execute("CREATE TABLE character_tutorial (account INT PRIMARY KEY" + words + ")");
            }
            CharacterStore store = new CharacterStore(chars);
            int[] tip31 = {1 << 31, 0, 0, 0, 0, 0, 0, 0};
            store.saveTutorials(3, tip31);
            assertArrayEquals(tip31, new CharacterStore(chars).loadTutorials(3), "inserted");

            int[] cleared = new int[8];
            Arrays.fill(cleared, 0xFFFFFFFF);
            store.saveTutorials(3, cleared);
            assertArrayEquals(cleared, new CharacterStore(chars).loadTutorials(3), "updated");
        }
    }
}
