package org.tbc.world.persist;

import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Trainer tiers a Hero bought (`character_hero_trainer_tier`, custom). */
final class HeroTrainerTierPersist {
    private static final SavedRows.Table TIERS =
            SavedRows.Table.of("character_hero_trainer_tier", 1, "class", "tier");

    private HeroTrainerTierPersist() {}

    static void write(Connection c, Player p, SavedRows saved) throws SQLException {
        int guid = Guid.low(p.guid);
        Map<Integer, Integer> tiers = p.hero.heroTrainerTiers.all();
        if (tiers.isEmpty() && !ClasslessCharacterPolicy.isClassless(p) && !saved.knows(guid, TIERS.name())) {
            return;
        }
        List<List<Object>> rows = new ArrayList<>();
        tiers.forEach((clazz, tier) -> rows.add(List.of(clazz, tier)));
        saved.write(c, TIERS, guid, rows);
    }

    static void load(Connection c, Player p) throws SQLException {
        if (!ClasslessCharacterPolicy.isClassless(p)) {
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
}
