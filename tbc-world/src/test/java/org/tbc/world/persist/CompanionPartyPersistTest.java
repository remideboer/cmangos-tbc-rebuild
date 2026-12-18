package org.tbc.world.persist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
            CompanionPartyPersist.write(chars, 7, List.of(
                    new PartySeat(-1, "Alder"),
                    new PartySeat(0, "Left"),
                    new PartySeat(1, "Right")));

            List<PartySeat> loaded = CompanionPartyPersist.load(chars, 7);

            assertEquals(3, loaded.size());
            assertEquals(-1, loaded.get(0).slot());
            assertEquals("Alder", loaded.get(0).name());
            assertEquals(0, loaded.get(1).slot());
            assertEquals("Left", loaded.get(1).name());
            assertEquals(1, loaded.get(2).slot());
            assertEquals("Right", loaded.get(2).name());

            CompanionPartyPersist.write(chars, 7, List.of(new PartySeat(-1, "Alder")));
            List<PartySeat> replaced = CompanionPartyPersist.load(chars, 7);
            assertEquals(1, replaced.size());
            assertEquals("Alder", replaced.get(0).name());
            assertTrue(CompanionPartyPersist.load(chars, 8).isEmpty());
        }
    }

    @Test
    void loadWhenNoDatabaseShouldReturnNull() {
        assertNull(CompanionPartyPersist.load(null, 1));
        CompanionPartyPersist.write(null, 1, List.of(new PartySeat(-1, "Alder")));
    }
}
