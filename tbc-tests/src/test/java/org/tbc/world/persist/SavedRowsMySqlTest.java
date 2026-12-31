package org.tbc.world.persist;

import org.tbc.MySqlServer;
import org.tbc.common.DbPool;

/** TP-SL34-1246: all of {@link SavedRowsTest} on MySQL, with the keys and types of CMaNGOS. */
class SavedRowsMySqlTest extends SavedRowsTest {
    @Override
    DbPool database(String name) throws Exception {
        DbPool pool = MySqlServer.database(name);
        MySqlServer.load(pool, "/cmangos-characters.sql");
        OwnTables.CHARACTERS.update(pool);
        return pool;
    }

    @Override
    String numberType() {
        return "INT UNSIGNED";
    }
}
