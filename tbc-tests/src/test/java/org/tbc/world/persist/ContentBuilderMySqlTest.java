package org.tbc.world.persist;

import org.tbc.MySqlServer;
import org.tbc.common.DbPool;

/** TP-SL34-1272: all of {@link ContentBuilderTest} with the content on MySQL. */
class ContentBuilderMySqlTest extends ContentBuilderTest {
    @Override
    DbPool content() throws Exception {
        return MySqlServer.database("content");
    }
}
