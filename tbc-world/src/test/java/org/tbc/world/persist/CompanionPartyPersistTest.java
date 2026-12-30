package org.tbc.world.persist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.world.persist.CompanionPartyPersist.PartySeat;

/** account_companion_party rows, one saved party per account. */
class CompanionPartyPersistTest {

    @Test
    void writeThenLoadShouldReplaceTheAccountParty() throws Exception {
        String url = "jdbc:h2:mem:party_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "party-test")) {
            OwnTables.CHARACTERS.update(chars);
            CompanionPartyPersist.write(chars, 7, List.of(
                    new PartySeat(-1, "Alder", "TANK"),
                    new PartySeat(0, "Left", "HEALER"),
                    new PartySeat(1, "Right", "DPS")));

            List<PartySeat> loaded = CompanionPartyPersist.load(chars, 7);

            assertEquals(3, loaded.size());
            assertEquals(-1, loaded.get(0).slot());
            assertEquals("Alder", loaded.get(0).name());
            assertEquals("TANK", loaded.get(0).role());
            assertEquals(0, loaded.get(1).slot());
            assertEquals("Left", loaded.get(1).name());
            assertEquals("HEALER", loaded.get(1).role());
            assertEquals(1, loaded.get(2).slot());
            assertEquals("Right", loaded.get(2).name());
            assertEquals("DPS", loaded.get(2).role());

            CompanionPartyPersist.write(chars, 7, List.of(new PartySeat(-1, "Alder", "HEAL")));
            List<PartySeat> replaced = CompanionPartyPersist.load(chars, 7);
            assertEquals(1, replaced.size());
            assertEquals("Alder", replaced.get(0).name());
            assertEquals("HEALER", replaced.get(0).role());
            assertTrue(CompanionPartyPersist.load(chars, 8).isEmpty());
        }
    }

    @Test
    void loadWhenNoDatabaseShouldReturnNull() {
        assertNull(CompanionPartyPersist.load(null, 1));
        CompanionPartyPersist.write(null, 1, List.of(new PartySeat(-1, "Alder")));
    }

    @Test
    void loadWhenTableHasNoRoleColumnShouldDefaultToDps() throws Exception {
        String url = "jdbc:h2:mem:party_legacy_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "party-legacy")) {
            try (Connection c = chars.get(); Statement st = c.createStatement()) {
                st.execute("""
                        CREATE TABLE account_companion_party (
                          account INT NOT NULL,
                          slot INT NOT NULL,
                          name VARCHAR(12) NOT NULL,
                          PRIMARY KEY (account, slot))
                        """);
                st.execute("INSERT INTO account_companion_party (account, slot, name) VALUES (7, 0, 'Left')");
            }
            OwnTables.CHARACTERS.update(chars);

            List<PartySeat> loaded = CompanionPartyPersist.load(chars, 7);

            assertEquals(1, loaded.size());
            assertEquals("Left", loaded.get(0).name());
            assertEquals("DPS", loaded.get(0).role());
        }
    }
}
