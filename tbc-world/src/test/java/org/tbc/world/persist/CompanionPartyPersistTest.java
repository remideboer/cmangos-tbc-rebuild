package org.tbc.world.persist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.world.persist.CompanionPartyPersist.PartySeat;

/** One saved party per account. */
class CompanionPartyPersistTest {

    @Test
    void writeThenLoadShouldReplaceTheAccountParty() throws Exception {
        try (DbPool chars = party()) {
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

    /** TP-SL34-1249: the seat is of the character, not of the name. */
    @Test
    void aSeatShouldFollowItsCharacter() throws Exception {
        try (DbPool chars = party()) {
            CompanionPartyPersist.write(chars, 7, List.of(new PartySeat(-1, "Alder", "TANK"),
                    new PartySeat(0, "Left", "HEALER"), new PartySeat(1, "Nobody", "DPS")));
            assertEquals(2, CompanionPartyPersist.load(chars, 7).size(), "a seat needs a character");
            GameDb.run(chars, "UPDATE character_name SET name = 'Renamed' WHERE name = 'Left'");
            assertEquals("Renamed", CompanionPartyPersist.load(chars, 7).get(1).name());
            GameDb.run(chars, "DELETE FROM owner WHERE id = 2");
            assertEquals(1, CompanionPartyPersist.load(chars, 7).size());
        }
    }

    private static DbPool party() throws Exception {
        DbPool chars = GameDb.h2("party");
        GameDb.character(chars, 1, 7, "Alder");
        GameDb.character(chars, 2, 7, "Left");
        GameDb.character(chars, 3, 7, "Right");
        return chars;
    }
}
