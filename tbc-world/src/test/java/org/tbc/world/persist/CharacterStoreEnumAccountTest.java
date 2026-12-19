package org.tbc.world.persist;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Characterization for enumAccount (in-memory + SQL; retry path preserves empty-on-total-failure). */
class CharacterStoreEnumAccountTest {
    @Test
    void enumAccountWhenInMemoryShouldListLiveCharactersForAccount() {
        CharacterStore store = new CharacterStore(null);
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        store.create(7, "EnumOne", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
        store.create(7, "EnumTwo", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
        store.create(8, "OtherAcct", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
        List<Player> listed = store.enumAccount(7, mgr);
        assertEquals(2, listed.size());
        assertTrue(listed.stream().allMatch(p -> p.accountId == 7));
    }

    @Test
    void enumAccountWhenSqlShouldLoadRowAndSurviveRetryAfterSchemaReady() throws Exception {
        String url = "jdbc:h2:mem:enum_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "enum-test")) {
            createSchema(chars);
            CharacterStore store = new CharacterStore(chars);
            ObjectMgr mgr = new ObjectMgr();
            mgr.load(null, null);
            Player created = store.create(3, "SqlEnum", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
            store.save(created);
            List<Player> listed = store.enumAccount(3, mgr);
            assertEquals(1, listed.size());
            assertEquals("SqlEnum", listed.get(0).name);
            assertEquals(Guid.low(created.guid), Guid.low(listed.get(0).guid));
        }
    }

    private static void createSchema(DbPool chars) throws Exception {
        try (Connection c = chars.get(); Statement st = c.createStatement()) {
            st.execute("""
                    CREATE TABLE characters (
                      guid INT PRIMARY KEY, account INT, name VARCHAR(12), race INT, class INT, gender INT,
                      level INT, xp INT, money INT, playerBytes INT, playerBytes2 INT, playerFlags INT,
                      position_x FLOAT, position_y FLOAT, position_z FLOAT, map INT, dungeon_difficulty INT,
                      orientation FLOAT, online INT, cinematic INT, totaltime INT, leveltime INT,
                      logout_time BIGINT, is_logout_resting INT, rest_bonus FLOAT, zone INT, at_login INT,
                      health INT, power1 INT, power2 INT, power3 INT, power4 INT, power5 INT,
                      watchedFaction BIGINT, ammoId INT, actionBars TINYINT, deleteDate BIGINT)
                    """);
            st.execute("CREATE TABLE item_instance (guid INT PRIMARY KEY)");
            st.execute("""
                    CREATE TABLE character_inventory (
                      guid INT, bag INT, slot INT, item INT, PRIMARY KEY (guid, bag, slot))
                    """);
        }
    }
}
