package org.tbc.world.persist;

import org.tbc.MySqlServer;
import org.tbc.common.DbPool;

/** TP-SL34-1246: all of {@link SavedRowsTest} on MySQL, with the triggers. */
class SavedRowsMySqlTest extends SavedRowsTest {
    @Override
    DbPool database(String name) throws Exception {
        DbPool pool = MySqlServer.database(name);
        OwnTables.GAME.update(pool);
        return pool;
    }
}
