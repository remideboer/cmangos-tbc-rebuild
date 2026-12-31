package org.tbc.world.persist;

import org.tbc.world.content.FlightPaths;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** The flight paths that a character has discovered ({@code character_taxi_node}). */
final class TaxiPersist {
    private static final SavedRows.Table NODES = SavedRows.Table.of("character_taxi_node", 1, "taxi_node_id");

    private TaxiPersist() {}

    static void write(Connection c, Player p, SavedRows saved) throws SQLException {
        List<List<Object>> rows = new ArrayList<>();
        for (int bit = 0; bit < p.taxiMask.length * Integer.SIZE; bit++) {
            if ((p.taxiMask[bit / Integer.SIZE] >>> bit % Integer.SIZE & 1) != 0) {
                rows.add(List.of(bit + 1));
            }
        }
        saved.write(c, NODES, Guid.low(p.guid), rows);
    }

    static void load(Connection c, Player p) throws SQLException {
        FlightPaths.giveStartingNodes(p);
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT taxi_node_id FROM character_taxi_node WHERE character_id = ?")) {
            ps.setInt(1, Guid.low(p.guid));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int bit = rs.getInt(1) - 1;
                    p.taxiMask[bit / Integer.SIZE] |= 1 << bit % Integer.SIZE;
                }
            }
        }
    }
}
