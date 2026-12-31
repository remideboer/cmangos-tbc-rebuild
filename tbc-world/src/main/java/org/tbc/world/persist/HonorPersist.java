package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

/** The honor that a character can spend ({@code characters.totalHonorPoints}). */
final class HonorPersist {
    private HonorPersist() {}

    static void load(Connection c, Player p) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT totalHonorPoints FROM characters WHERE guid = ?")) {
            ps.setInt(1, Guid.low(p.guid));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    p.honorPoints = rs.getInt(1);
                    p.setInt(UpdateFields.PLAYER_FIELD_HONOR_CURRENCY, p.honorPoints);
                }
            }
        }
    }
}
