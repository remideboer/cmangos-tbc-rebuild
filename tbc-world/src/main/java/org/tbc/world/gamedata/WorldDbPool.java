package org.tbc.world.gamedata;

import org.tbc.common.Conf;
import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * The connections to the world database, which notes every query that fails while the server starts (ADR-0006).
 *
 * <p>The readers of game content go on after a failure, each with a fallback of its own. Because the connection keeps
 * the note, no reader can forget to report one.
 *
 * <p>Changes when: another moment ends the start.
 * <p>Works with: {@link FailedQueries} (the notes), {@code WorldMain} (makes the pool and ends the start).
 */
public final class WorldDbPool extends DbPool {
    /** The setting that names the content database. Without it all content comes from the world database. */
    public static final String CONTENT = "ContentDatabaseInfo";

    private final FailedQueries failures = new FailedQueries();
    private volatile boolean starting = true;

    public WorldDbPool(Conf.DbInfo info, String poolName) {
        super(info, poolName);
    }

    public WorldDbPool(String jdbcUrl, String user, String password, String poolName) {
        super(jdbcUrl, user, password, poolName);
    }

    @Override
    public Connection get() throws SQLException {
        if (!starting) {
            return super.get();
        }
        try {
            return failures.watch(super.get());
        } catch (SQLException e) {
            failures.note("a connection to the world database", e);
            throw e;
        }
    }

    /**
     * Queries after this moment are no longer noted.
     *
     * @throws IllegalStateException when game content is missing that nobody chose to miss, with every failure in it
     */
    public void startIsOver() {
        starting = false;
        failures.refuseWhenAny();
    }
}
