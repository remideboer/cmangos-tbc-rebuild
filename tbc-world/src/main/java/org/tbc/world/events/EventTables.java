package org.tbc.world.events;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** game_event, game_event_time and game_event_creature_data. */
final class EventTables {
    private static final Logger log = LoggerFactory.getLogger(EventTables.class);

    final Map<Integer, String> names = new HashMap<>();
    final List<EventCalendar.Row> rows = new ArrayList<>();
    /** Groups of events of which one runs each day. */
    final Map<Integer, List<Integer>> daily = new HashMap<>();
    final Map<Integer, List<EventLooks.Look>> looks = new HashMap<>();

    @FunctionalInterface
    private interface Reader {
        void row(ResultSet rs) throws SQLException;
    }

    void load(Connection c) {
        rows.clear();
        names.clear();
        daily.clear();
        looks.clear();
        read(c, "SELECT e.entry, e.schedule_type, t.start_time, t.end_time, e.occurence, e.length, e.linkedTo "
                + "FROM game_event e LEFT JOIN game_event_time t ON t.entry = e.entry ORDER BY e.entry", rs ->
                rows.add(new EventCalendar.Row(rs.getInt(1), rs.getInt(2), time(rs, 3), time(rs, 4), rs.getInt(5),
                        rs.getInt(6), rs.getInt(7))));
        read(c, "SELECT entry, description FROM game_event", rs -> names.put(rs.getInt(1), Objects.requireNonNullElse(rs.getString(2), "")));
        read(c, "SELECT EventGroup, entry FROM game_event WHERE EventGroup <> 0 AND length = 1440", rs ->
                daily.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>()).add(rs.getInt(2)));
        read(c, "SELECT event, guid, entry_id, modelid, equipment_id, spell_start FROM game_event_creature_data", rs ->
                looks.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>()).add(
                        new EventLooks.Look(rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getInt(5), rs.getInt(6))));
        log.info("loaded {} game events, {} groups of daily events", rows.size(), daily.size());
    }

    private static LocalDateTime time(ResultSet rs, int column) throws SQLException {
        Timestamp at = rs.getTimestamp(column);
        return at == null ? null : at.toLocalDateTime();
    }

    private static void read(Connection c, String sql, Reader reader) {
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                reader.row(rs);
            }
        } catch (SQLException e) {
            log.warn("game events not loaded: {}", e.getMessage());
        }
    }
}
