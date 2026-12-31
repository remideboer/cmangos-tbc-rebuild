package org.tbc.world.persist;

import org.tbc.common.DbPool;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CharacterStoreDeleteOldTest {
    @Test
    void deleteOldCharactersWhenKeepDaysZeroShouldLeaveRow() {
        CharacterStore store = new CharacterStore(null);
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        Player p = store.create(1, "Kept", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
        store.markDeleted(p.guid, 1);
        store.deleteOldCharacters(System.currentTimeMillis(), 0);
        assertEquals(1, store.storedCount(1));
    }

    @Test
    void onlyACharacterThatWasDeletedLongAgoGoes() throws Exception {
        long day = 86_400_000L;
        long now = 100 * day;
        try (DbPool chars = GameDb.h2("old")) {
            GameDb.character(chars, 1, 5, "Alive");
            GameDb.character(chars, 2, 5, "Recent");
            GameDb.character(chars, 3, 5, "Longago");
            GameDb.run(chars, "DELETE FROM character_name WHERE character_id > 1",
                    "INSERT INTO archived_character VALUES (2, 'Recent', " + (now - 29 * day) + ")",
                    "INSERT INTO archived_character VALUES (3, 'Longago', " + (now - 31 * day) + ")");
            CharacterStore store = new CharacterStore(chars);
            store.deleteOldCharacters(now, 30);
            store.flushSaves();
            assertEquals("Alive", new CharacterStore(chars).nameByGuid(1));
            try (var c = chars.get(); var st = c.createStatement();
                 var rs = st.executeQuery("SELECT SUM(id) FROM player_character")) {
                rs.next();
                assertEquals(1 + 2, rs.getInt(1));
            }
        }
    }
}
