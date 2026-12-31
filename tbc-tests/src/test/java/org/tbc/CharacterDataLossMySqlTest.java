package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.world.persist.GameDb;
import org.tbc.world.persist.OwnTables;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** TP-SL34-1252: all of {@link CharacterDataLossTest} on MySQL, where triggers guard what a cascade may do. */
class CharacterDataLossMySqlTest extends CharacterDataLossTest {
    @Override
    DbPool database() throws Exception {
        return MySqlServer.database("loss");
    }

    /** TP-SL34-1257: a slip of the hand in a query cannot leave items without a place. */
    @Test
    void whatOthersNeedCannotBeDeletedDirectly() throws Exception {
        try (DbPool pool = database()) {
            OwnTables.GAME.update(pool);
            GameDb.character(pool, 5, 1, "Owner");
            GameDb.run(pool, "INSERT INTO item VALUES (1, 5, 'carried', 4496, 1, 0, 0), (2, 5, 'in_bag', 25, 1, 0, 0), "
                            + "(3, 5, 'mail', 25, 1, 0, 0)",
                    "INSERT INTO item_carried (item_id, owner_id, slot) VALUES (1, 5, 19)",
                    "INSERT INTO item_in_bag (item_id, owner_id, bag_id, slot) VALUES (2, 5, 1, 0)",
                    "INSERT INTO mail VALUES (9, 5, 'character', '', '', 0, 41, 0, 0, 0)",
                    "INSERT INTO mail_item (item_id, owner_id, mail_id) VALUES (3, 5, 9)");
            for (String wrong : List.of("DELETE FROM player_character", "DELETE FROM item WHERE id = 1",
                    "DELETE FROM mail", "INSERT INTO item_carried (item_id, owner_id, slot) VALUES (2, 5, 23)",
                    "UPDATE item SET owner_id = -1 WHERE id = 1")) {
                assertThrows(SQLException.class, () -> GameDb.run(pool, wrong), wrong);
            }
            GameDb.run(pool, "DELETE FROM owner WHERE id = 5");
            try (Connection c = pool.get(); Statement st = c.createStatement();
                 ResultSet rs = st.executeQuery("SELECT (SELECT COUNT(*) FROM item) + (SELECT COUNT(*) FROM mail)")) {
                rs.next();
                assertEquals(0, rs.getInt(1));
            }
        }
    }
}
