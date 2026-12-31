package org.tbc;

import org.tbc.common.DbPool;
import org.tbc.world.persist.OwnTables;

/** TP-SL34-1255: all of {@link AuctionHouseTest} on MySQL, where a wrong order of writing is refused. */
class AuctionHouseMySqlTest extends AuctionHouseTest {
    @Override
    DbPool database() throws Exception {
        DbPool pool = MySqlServer.database("auction");
        OwnTables.GAME.update(pool);
        return pool;
    }
}
