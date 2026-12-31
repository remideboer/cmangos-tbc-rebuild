package org.tbc.world.persist;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/** characters.resettalents_cost and resettalents_time: the next talent reset costs more. */
final class TalentResetPersist {
    private TalentResetPersist() {
    }

    static void load(Connection c, Player p) throws Exception {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT resettalents_cost, resettalents_time FROM characters WHERE guid = ?")) {
            ps.setInt(1, Guid.low(p.guid));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    p.talentResetCost = rs.getInt(1);
                    p.talentResetSec = rs.getLong(2);
                }
            }
        }
    }
}
