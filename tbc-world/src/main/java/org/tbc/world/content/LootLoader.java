package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.gamedata.Loot;
import org.tbc.world.gamedata.LootSource;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Map;

/** Hands the loot tables to the rules, and reads which creature has which pockets and how hard an area is to fish in. */
final class LootLoader {
    private static final Logger log = LoggerFactory.getLogger(ObjectMgr.class);

    private LootLoader() {
    }

    static void load(ObjectMgr m, Connection c, Loot loot) {
        m.creatureLoot.putAll(loot.from(LootSource.CREATURE));
        m.gameObjectLoot.putAll(loot.from(LootSource.OBJECT));
        m.skinning.rows.putAll(loot.from(LootSource.SKINNING));
        m.loot.containers.putAll(loot.from(LootSource.ITEM));
        m.loot.disenchanted.putAll(loot.from(LootSource.DISENCHANTING));
        m.loot.prospected.putAll(loot.from(LootSource.PROSPECTING));
        m.loot.pockets.putAll(loot.from(LootSource.PICKPOCKETING));
        m.loot.fish.putAll(loot.from(LootSource.FISHING));
        m.loot.references.putAll(loot.from(LootSource.SHARED));
        loot.from(LootSource.MAIL).forEach((mail, rows) -> rows.stream().filter(row -> row.reference() == 0)
                .forEach(row -> m.dbScriptData.addMailLoot(mail, row)));
        pairs(c, "SELECT Entry, PickpocketLootId FROM creature_template WHERE PickpocketLootId > 0", m.loot.pocketsOf);
        pairs(c, "SELECT entry, skill FROM skill_fishing_base_level", m.loot.fishingSkill);
    }

    private static void pairs(Connection c, String sql, Map<Integer, Integer> into) {
        try (PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                into.put(rs.getInt(1), rs.getInt(2));
            }
        } catch (Exception e) {
            log.warn("not loaded: {}: {}", sql, e.getMessage());
        }
    }
}
