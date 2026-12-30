package org.tbc.world.persist;

import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Trainer tiers a Hero bought (`character_hero_trainer_tier`, custom). The table appears with the first purchase. */
final class HeroTrainerTierPersist {
    private static final SavedRows.Table TIERS =
            SavedRows.Table.of("character_hero_trainer_tier", 1, "class", "tier");

    private HeroTrainerTierPersist() {}

    static void write(Connection c, Player p, SavedRows saved) throws SQLException {
        int guid = Guid.low(p.guid);
        Map<Integer, Integer> tiers = p.hero.heroTrainerTiers.all();
        if (!saved.knows(guid, TIERS.name())) {
            if (tiers.isEmpty() && (!ClasslessCharacterPolicy.isClassless(p) || !hasTable(c))) {
                return;
            }
            // Also without tiers: a new Hero can get the guid of a deleted one.
            ensureTable(c);
        }
        List<List<Object>> rows = new ArrayList<>();
        tiers.forEach((clazz, tier) -> rows.add(List.of(clazz, tier)));
        saved.write(c, TIERS, guid, rows);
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
        p.hero.heroTrainerTiers.replaceWith(tiers);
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

    private static boolean hasTable(Connection c) throws SQLException {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT 1 FROM character_hero_trainer_tier WHERE guid = 0")) {
            return true;
        } catch (SQLException e) {
            if (!MissingTable.is(e)) {
                throw e;
            }
            return false;
        }
    }
}
