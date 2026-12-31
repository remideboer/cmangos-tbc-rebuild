package org.tbc.world.persist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;

import java.sql.Connection;
import java.util.List;
import java.util.UUID;

/** What the start of the server makes of the numbers in the database. */
class CharacterStoreDanglingGuidTest {
    @Test
    void newNumbersComeAfterEveryNumberThatIsInUse() throws Exception {
        try (DbPool chars = GameDb.h2("numbers")) {
            assertEquals(1, new CharacterStore(chars).nextItemGuid());
            GameDb.character(chars, 9, 1, "Nine");
            GameDb.run(chars, "INSERT INTO item VALUES (10, 9, 'carried', 25, 1, 0, 0)",
                    "INSERT INTO item_carried (item_id, owner_id, slot) VALUES (10, 9, 23)");
            CharacterStore store = new CharacterStore(chars);
            assertEquals(11, store.nextItemGuid());
            assertEquals(10, store.allocateGuid());
        }
    }

    /** TP-SL34-1250: the one thing the keys cannot refuse. */
    @Test
    void anItemThatIsNowhereIsFound() throws Exception {
        try (DbPool chars = GameDb.h2("nowhere"); Connection c = chars.get()) {
            GameDb.character(chars, 9, 1, "Nine");
            GameDb.run(chars, "INSERT INTO item VALUES (10, 9, 'carried', 25, 1, 0, 0)",
                    "INSERT INTO item VALUES (11, 9, 'carried', 25, 1, 0, 0)",
                    "INSERT INTO item_carried (item_id, owner_id, slot) VALUES (10, 9, 23)");
            assertEquals(List.of(11), CharacterRows.itemsWithoutPlace(c));
        }
    }

    /** A new character with a number that is taken would overwrite another. */
    @Test
    void theServerDoesNotStartWithoutTheTables() throws Exception {
        try (DbPool chars = GameDb.h2("broken")) {
            GameDb.run(chars, "ALTER TABLE item RENAME TO something");
            assertThrows(IllegalStateException.class, () -> new CharacterStore(chars));
        }
    }

    /** TP-SL34-1251: beside the old tables, empty new ones would look as if every character is gone. */
    @Test
    void aDatabaseOfCmangosIsRefused() throws Exception {
        try (DbPool chars = new DbPool("jdbc:h2:mem:old" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "",
                "old")) {
            GameDb.run(chars, "CREATE TABLE characters (guid INT PRIMARY KEY)");
            String message = assertThrows(IllegalStateException.class, () -> new CharacterStore(chars)).getMessage();
            assertTrue(message.contains("docs/game-database.md"), message);
        }
    }
}
