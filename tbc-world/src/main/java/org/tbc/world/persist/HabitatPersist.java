package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/** Stand of the WorldSim habitats ({@code worldsim_habitat}, custom). Writes run in order, off the world thread. */
public final class HabitatPersist {
    private static final Logger log = LoggerFactory.getLogger(HabitatPersist.class);

    /** @param savedAtMs wall clock at the time of saving */
    public record Row(List<Integer> missing, long nextInMs, long savedAtMs) {}

    private final DbPool chars;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "habitat-save");
        t.setDaemon(true);
        return t;
    });

    /** @param chars null keeps nothing (in-memory world) */
    public HabitatPersist(DbPool chars) {
        this.chars = chars;
    }

    /** All stored habitats; creates the table when it is missing. */
    public Map<String, Row> load() {
        Map<String, Row> out = new HashMap<>();
        if (chars == null) {
            return out;
        }
        try (Connection c = chars.get(); Statement st = c.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS worldsim_habitat (id VARCHAR(64) NOT NULL PRIMARY KEY, "
                    + "missing TEXT NOT NULL, next_in_ms BIGINT NOT NULL, saved_at_ms BIGINT NOT NULL)");
            try (ResultSet rs = st.executeQuery("SELECT id, missing, next_in_ms, saved_at_ms FROM worldsim_habitat")) {
                while (rs.next()) {
                    List<Integer> missing = Arrays.stream(rs.getString(2).split(","))
                            .filter(s -> !s.isBlank()).map(Integer::valueOf).toList();
                    out.put(rs.getString(1), new Row(missing, rs.getLong(3), rs.getLong(4)));
                }
            }
        } catch (SQLException e) {
            log.warn("worldsim_habitat: {}", e.getMessage());
        }
        return out;
    }

    public void save(String id, Row row) {
        if (chars != null) {
            writer.execute(() -> write(id, row));
        }
    }

    /** Blocks until every queued write is done (world stop, tests). */
    public void flush() {
        try {
            writer.submit(() -> { }).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException e) {
            log.warn("worldsim_habitat: {}", e.getMessage());
        }
    }

    private void write(String id, Row row) {
        String missing = row.missing().stream().map(String::valueOf).collect(Collectors.joining(","));
        try (Connection c = chars.get(); PreparedStatement ps = c.prepareStatement(
                "REPLACE INTO worldsim_habitat (id, missing, next_in_ms, saved_at_ms) VALUES (?, ?, ?, ?)")) {
            ps.setString(1, id);
            ps.setString(2, missing);
            ps.setLong(3, row.nextInMs());
            ps.setLong(4, row.savedAtMs());
            ps.executeUpdate();
        } catch (SQLException e) {
            log.warn("worldsim_habitat {}: {}", id, e.getMessage());
        }
    }
}
