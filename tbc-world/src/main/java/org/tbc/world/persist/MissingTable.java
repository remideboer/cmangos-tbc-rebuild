package org.tbc.world.persist;

import java.sql.SQLException;

/**
 * Tells a table that this database does not have from a read or write that went wrong. Without the table there is
 * nothing to lose, so the work goes on; after any other failure nobody knows what is in it.
 */
final class MissingTable {
    private MissingTable() {}

    static boolean is(Throwable e) {
        String state = e instanceof SQLException sql ? sql.getSQLState() : null;
        // MySQL uses 42S02; H2 also 42S03 and 42S04, for a name that it almost knows and for an empty database.
        return state != null && (state.equals("42S02") || state.equals("42S03") || state.equals("42S04"));
    }
}
