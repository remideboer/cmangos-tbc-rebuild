package org.tbc.world.persist;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** The inn of the Hearthstone (`character_homebind`, CMaNGOS Player::_LoadHomeBind and SetHomebindToLocation). */
final class HomebindPersist {
    private static final SavedRows.Table HOMEBIND =
            SavedRows.Table.of("character_homebind", 0, "map", "zone", "position_x", "position_y", "position_z");

    private HomebindPersist() {}

    static void write(Connection c, Player p, SavedRows saved) throws SQLException {
        if (p.bindX == 0 && p.bindY == 0) {
            return;
        }
        saved.write(c, HOMEBIND, Guid.low(p.guid), List.of(List.of(p.bindMap, p.bindZone, p.bindX, p.bindY, p.bindZ)));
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
