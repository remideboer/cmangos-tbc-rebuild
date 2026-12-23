package org.tbc.world.persist;

import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

/** Trainer tiers a Hero bought (`character_hero_trainer_tier`, custom). The table appears with the first purchase. */
final class HeroTrainerTierPersist {
    private HeroTrainerTierPersist() {}

    static void write(Connection c, Player p) throws SQLException {
        Map<Integer, Integer> tiers = p.heroTrainerTiers.all();
        if (tiers.isEmpty() && (!ClasslessCharacterPolicy.isClassless(p) || !hasTable(c))) {
            return;
        }
        // Also without tiers: a new Hero can get the guid of a deleted one.
        ensureTable(c);
        try (PreparedStatement del = c.prepareStatement("DELETE FROM character_hero_trainer_tier WHERE guid = ?")) {
            del.setInt(1, Guid.low(p.guid));
            del.executeUpdate();
        }
        try (PreparedStatement ins = c.prepareStatement(
                "INSERT INTO character_hero_trainer_tier (guid, class, tier) VALUES (?, ?, ?)")) {
            for (Map.Entry<Integer, Integer> e : tiers.entrySet()) {
                ins.setInt(1, Guid.low(p.guid));
                ins.setInt(2, e.getKey());
                ins.setInt(3, e.getValue());
                ins.addBatch();
            }
            ins.executeBatch();
        }
    }

    static void load(Connection c, Player p) throws SQLException {
        if (!ClasslessCharacterPolicy.isClassless(p) || !hasTable(c)) {
            return;
        }
        Map<Integer, Integer> tiers = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT class, tier FROM character_hero_trainer_tier WHERE guid = ?")) {
            ps.setInt(1, Guid.low(p.guid));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    tiers.put(rs.getInt("class"), rs.getInt("tier"));
                }
            }
        }
        p.heroTrainerTiers.replaceWith(tiers);
    }

    /** CREATE TABLE commits the open save in MySQL, so only when it is really missing. */
    private static void ensureTable(Connection c) throws SQLException {
        if (hasTable(c)) {
            return;
        }
        try (Statement st = c.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS character_hero_trainer_tier (guid INT NOT NULL, "
                    + "class INT NOT NULL, tier INT NOT NULL, PRIMARY KEY (guid, class))");
        }
    }

    private static boolean hasTable(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT 1 FROM character_hero_trainer_tier WHERE guid = 0")) {
            return true;
        } catch (SQLException missing) {
            return false;
        }
    }
}
