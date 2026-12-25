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

    /** After the characters row was written anew; without a reset the defaults (0) are right. */
    static void write(Connection c, Player p) throws Exception {
        if (p.talentResetCost == 0) {
            return;
        }
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE characters SET resettalents_cost = ?, resettalents_time = ? WHERE guid = ?")) {
            ps.setInt(1, p.talentResetCost);
            ps.setLong(2, p.talentResetSec);
            ps.setInt(3, Guid.low(p.guid));
            ps.executeUpdate();
        }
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
