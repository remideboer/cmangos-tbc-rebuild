package org.tbc.world.persist;

import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Reads the row of one character for {@link CharacterStore#load}. */
final class CharacterLoadPersist {
    private CharacterLoadPersist() {}

    static boolean exists(Connection c, int accountId, int g) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT 1 FROM player_character WHERE id = ? AND account_id = ?")) {
            ps.setInt(1, g);
            ps.setInt(2, accountId);
            return ps.executeQuery().next();
        }
    }

    static Player loadRow(Connection c, int accountId, int g, ObjectMgr mgr) throws Exception {
        try (PreparedStatement ps = c.prepareStatement(CharacterRowMapper.SELECT + "p.id = ? AND p.account_id = ?")) {
            ps.setInt(1, g);
            ps.setInt(2, accountId);
            ResultSet rs = ps.executeQuery();
            return rs.next() ? CharacterRowMapper.from(rs, accountId, mgr) : null;
        }
    }
}
