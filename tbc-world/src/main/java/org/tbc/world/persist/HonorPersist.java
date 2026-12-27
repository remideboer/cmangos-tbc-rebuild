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

    /** After the characters row was written anew; without honor the default (0) is right. */
    static void write(Connection c, Player p) throws SQLException {
        if (p.honorPoints == 0) {
            return;
        }
        try (PreparedStatement ps = c.prepareStatement("UPDATE characters SET totalHonorPoints = ? WHERE guid = ?")) {
            ps.setInt(1, p.honorPoints);
            ps.setInt(2, Guid.low(p.guid));
            ps.executeUpdate();
        }
    }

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
