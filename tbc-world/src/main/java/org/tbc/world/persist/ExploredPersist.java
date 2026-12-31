package org.tbc.world.persist;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** The areas that a character has discovered: {@code characters.exploredZones}, 128 numbers with a space after each. */
final class ExploredPersist {
    private static final int BASE = UpdateFields.PLAYER_EXPLORED_ZONES_1;

    private ExploredPersist() {}

    /** Empty without a discovery. */
    static String text(Player p) {
        StringBuilder zones = new StringBuilder();
        boolean any = false;
        for (int i = 0; i < Player.PLAYER_EXPLORED_ZONES_SIZE; i++) {
            any |= p.getInt(BASE + i) != 0;
            zones.append(Integer.toUnsignedLong(p.getInt(BASE + i))).append(' ');
        }
        return any ? zones.toString() : "";
    }

    static void load(Connection c, Player p) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT exploredZones FROM characters WHERE guid = ?")) {
            ps.setInt(1, Guid.low(p.guid));
            try (ResultSet rs = ps.executeQuery()) {
                String zones = rs.next() ? rs.getString(1) : null;
                String[] numbers = zones == null || zones.isBlank() ? new String[0] : zones.trim().split("\\s+");
                for (int i = 0; i < Math.min(numbers.length, Player.PLAYER_EXPLORED_ZONES_SIZE); i++) {
                    p.setInt(BASE + i, (int) Long.parseLong(numbers[i]));
                }
            }
        }
    }
}
