package org.tbc.world.persist;

import org.tbc.common.DbPool;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CMSG_CHAR_DELETE — a character loaded from SQL lives in {@code memory} but not in
 * {@code byAccount} (that index is only filled on create in this process). Delete must not
 * call {@code removeIf} on {@code List.of()}.
 */
class CharacterStoreDeleteTest {

    @Test
    void deleteWhenLoadedFromSqlWithoutAccountIndexShouldSucceed() throws Exception {
        String url = "jdbc:h2:mem:char_del_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "char-delete-test")) {
            GameDb.create(chars);
            ObjectMgr mgr = new ObjectMgr();
            mgr.load(null, null);
            CharacterStore creator = new CharacterStore(chars);
            Player p = creator.create(1, "Doomed", 10, 8, 0, 1, 1, 1, 1, 0, mgr);
            creator.save(p);
            long guid = p.guid;

            CharacterStore afterRestart = new CharacterStore(chars);
            assertTrue(afterRestart.load(1, guid, mgr) != null);

            assertDoesNotThrow(() -> assertEquals(CharacterStore.Deletion.DONE, afterRestart.delete(1, guid)));
            assertNull(afterRestart.load(1, guid, mgr));
        }
    }
}
