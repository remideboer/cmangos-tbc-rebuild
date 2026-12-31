package org.tbc.world.persist;

import org.tbc.world.content.FlightPaths;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** The flight paths that a character has discovered: {@code characters.taximask}, 16 numbers with a space after each. */
final class TaxiPersist {
    private TaxiPersist() {}

    static String text(Player p) {
        StringBuilder mask = new StringBuilder();
        for (int word : p.taxiMask) {
            mask.append(Integer.toUnsignedLong(word)).append(' ');
        }
        return mask.toString();
    }

    static void load(Connection c, Player p) throws SQLException {
        FlightPaths.giveStartingNodes(p);
        try (PreparedStatement ps = c.prepareStatement("SELECT taximask FROM characters WHERE guid = ?")) {
            ps.setInt(1, Guid.low(p.guid));
            try (ResultSet rs = ps.executeQuery()) {
                String mask = rs.next() ? rs.getString(1) : null;
                String[] words = mask == null || mask.isBlank() ? new String[0] : mask.trim().split("\\s+");
                for (int i = 0; i < Math.min(words.length, p.taxiMask.length); i++) {
                    p.taxiMask[i] |= (int) Long.parseLong(words[i]);
                }
            }
        }
    }
}
