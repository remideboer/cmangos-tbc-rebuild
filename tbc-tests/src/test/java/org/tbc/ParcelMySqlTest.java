package org.tbc;

import org.tbc.common.DbPool;
import org.tbc.world.persist.OwnTables;

/** TP-SL34-1255: all of {@link ParcelTest} on MySQL, where a wrong order of writing is refused. */
class ParcelMySqlTest extends ParcelTest {
    @Override
    DbPool database() throws Exception {
        DbPool pool = MySqlServer.database("parcelm");
        OwnTables.GAME.update(pool);
        return pool;
    }
}
