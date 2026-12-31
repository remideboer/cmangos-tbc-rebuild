package org.tbc.world.persist;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** The areas that a character has discovered ({@code character_explored_area}). */
final class ExploredPersist {
    private static final int BASE = UpdateFields.PLAYER_EXPLORED_ZONES_1;
    private static final SavedRows.Table AREAS = SavedRows.Table.of("character_explored_area", 1, "area_bit");

    private ExploredPersist() {}

    static void write(Connection c, Player p, SavedRows saved) throws SQLException {
        List<List<Object>> rows = new ArrayList<>();
        for (int bit = 0; bit < Player.PLAYER_EXPLORED_ZONES_SIZE * Integer.SIZE; bit++) {
            if ((p.getInt(BASE + bit / Integer.SIZE) >>> bit % Integer.SIZE & 1) != 0) {
                rows.add(List.of(bit));
            }
        }
        saved.write(c, AREAS, Guid.low(p.guid), rows);
    }

    static void load(Connection c, Player p) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT area_bit FROM character_explored_area WHERE character_id = ?")) {
            ps.setInt(1, Guid.low(p.guid));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int field = BASE + rs.getInt(1) / Integer.SIZE;
                    p.setInt(field, p.getInt(field) | 1 << rs.getInt(1) % Integer.SIZE);
                }
            }
        }
    }
}
