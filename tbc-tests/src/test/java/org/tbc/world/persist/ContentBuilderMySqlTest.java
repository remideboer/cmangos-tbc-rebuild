package org.tbc.world.persist;

import org.junit.jupiter.api.Test;
import org.tbc.MySqlServer;
import org.tbc.common.DbPool;
import org.tbc.world.gamedata.WorldDbPool;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** TP-SL34-1272 and 1277: all of {@link ContentBuilderTest} with the content on MySQL. */
class ContentBuilderMySqlTest extends ContentBuilderTest {
    @Override
    DbPool content() throws Exception {
        return MySqlServer.database("content");
    }

    /**
     * TP-SL34-1277: a database that only has the loot, as it is since 2027-01-01, gets the items beside it.
     * H2 refuses a foreign key on rows that break it, whatever the setting says.
     */
    @Test
    void aDatabaseWithOnlyLootShouldGetTheItems() throws Exception {
        cmangosTables();
        try (DbPool content = content()) {
            new OwnTables("content", List.of("0001_loot.sql")).update(content);
            try (Connection c = content.get(); Statement st = c.createStatement()) {
                st.execute("INSERT INTO loot_table VALUES (1, 'creature', 1)");
                st.execute("INSERT INTO loot_entry VALUES (1, 1, 'item', 100, 0)");
                st.execute("INSERT INTO loot_entry_item (loot_table_id, position, item_kind_id, min_count, max_count) "
                        + "VALUES (1, 1, 4711, 1, 1)");
            }
            try (WorldDbPool world = world()) {
                ContentBuilder.build(world, content);
            }
            assertEquals(8, stored(content).rows());
            assertEquals(7, storedItems(content).kinds().size());
            try (Connection c = content.get(); Statement st = c.createStatement()) {
                assertThrows(SQLException.class, () -> st.execute("UPDATE loot_entry_item SET item_kind_id = 4711"));
            }
        }
    }
}
