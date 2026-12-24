package org.tbc.world.persist;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** The inn of the Hearthstone (`character_homebind`, CMaNGOS Player::_LoadHomeBind and SetHomebindToLocation). */
final class HomebindPersist {
    private HomebindPersist() {}

    static void write(Connection c, Player p) throws SQLException {
        if (p.bindX == 0 && p.bindY == 0) {
            return;
        }
        try (PreparedStatement del = c.prepareStatement("DELETE FROM character_homebind WHERE guid = ?")) {
            del.setInt(1, Guid.low(p.guid));
            del.executeUpdate();
        }
        try (PreparedStatement ins = c.prepareStatement("INSERT INTO character_homebind "
                + "(guid, map, zone, position_x, position_y, position_z) VALUES (?, ?, ?, ?, ?, ?)")) {
            ins.setInt(1, Guid.low(p.guid));
            ins.setInt(2, p.bindMap);
            ins.setInt(3, p.bindZone);
            ins.setFloat(4, p.bindX);
            ins.setFloat(5, p.bindY);
            ins.setFloat(6, p.bindZ);
            ins.executeUpdate();
        }
    }

    /** Without a row the start place of the race stays. */
    static void load(Connection c, Player p) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT map, zone, position_x, position_y, position_z FROM character_homebind WHERE guid = ?")) {
            ps.setInt(1, Guid.low(p.guid));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    p.bindMap = rs.getInt(1);
                    p.bindZone = rs.getInt(2);
                    p.bindX = rs.getFloat(3);
                    p.bindY = rs.getFloat(4);
                    p.bindZ = rs.getFloat(5);
                }
            }
        }
    }
}
