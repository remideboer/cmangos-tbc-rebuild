package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Stand of the WorldSim habitats ({@code habitat}, {@code habitat_missing}). Writes run in order, off the world thread. */
public final class HabitatPersist {
    private static final Logger log = LoggerFactory.getLogger(HabitatPersist.class);

    private static final Upsert HABITAT = Upsert.of("habitat", "name", "next_return_ms", "saved_at");
    private static final Upsert MISSING = Upsert.of("habitat_missing", "habitat", "spawn_id");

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

    /** All stored habitats. */
    public Map<String, Row> load() {
        Map<String, Row> out = new HashMap<>();
        if (chars == null) {
            return out;
        }
        try (Connection c = chars.get(); Statement st = c.createStatement()) {
            Map<String, List<Integer>> missing = new HashMap<>();
            try (ResultSet rs = st.executeQuery("SELECT habitat, spawn_id FROM habitat_missing ORDER BY spawn_id")) {
                while (rs.next()) {
                    missing.computeIfAbsent(rs.getString(1), h -> new ArrayList<>()).add(rs.getInt(2));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT name, next_return_ms, saved_at FROM habitat")) {
                while (rs.next()) {
                    out.put(rs.getString(1), new Row(missing.getOrDefault(rs.getString(1), List.of()), rs.getLong(2),
                            rs.getLong(3)));
                }
            }
        } catch (SQLException e) {
            log.warn("habitat: {}", e.getMessage());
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
            log.warn("habitat: {}", e.getMessage());
        }
    }

    private void write(String id, Row row) {
        try (Connection c = chars.get()) {
            c.setAutoCommit(false);
            try (PreparedStatement forget = c.prepareStatement("DELETE FROM habitat_missing WHERE habitat = ?")) {
                HABITAT.write(c, List.of(id, row.nextInMs(), row.savedAtMs()));
                forget.setString(1, id);
                forget.executeUpdate();
                MISSING.write(c, row.missing().stream().map(spawn -> List.<Object>of(id, spawn)).toList());
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(true);
            }
        } catch (SQLException e) {
            log.warn("habitat {}: {}", id, e.getMessage());
        }
    }
}
