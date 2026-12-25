package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The *_loot_template tables, which share one layout. */
final class LootLoader {
    private static final Logger log = LoggerFactory.getLogger(ObjectMgr.class);

    private LootLoader() {
    }

    static void load(ObjectMgr m, Connection c) {
        table(c, "creature_loot_template", m.creatureLoot);
        table(c, "gameobject_loot_template", m.gameObjectLoot);
        table(c, "skinning_loot_template", m.skinning.rows);
        table(c, "item_loot_template", m.loot.containers);
        table(c, "disenchant_loot_template", m.loot.disenchanted);
        table(c, "prospecting_loot_template", m.loot.prospected);
        table(c, "pickpocketing_loot_template", m.loot.pockets);
        pairs(c, "SELECT Entry, PickpocketLootId FROM creature_template WHERE PickpocketLootId > 0", m.loot.pocketsOf);
        table(c, "fishing_loot_template", m.loot.fish);
        pairs(c, "SELECT entry, skill FROM skill_fishing_base_level", m.loot.fishingSkill);
        table(c, "reference_loot_template", m.loot.references);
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

    private static void table(Connection c, String name, Map<Integer, List<LootRow>> into) {
        try (PreparedStatement ps = c.prepareStatement("SELECT entry, item, ChanceOrQuestChance, groupid, "
                + "mincountOrRef, maxcount, condition_id FROM " + name);
             ResultSet rs = ps.executeQuery()) {
            int n = 0;
            while (rs.next()) {
                float chance = rs.getFloat(3);
                int min = rs.getInt(5);
                into.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>()).add(new LootRow(rs.getInt(2),
                        Math.abs(chance), Math.max(0, min), Math.max(min, rs.getInt(6)), chance < 0f, rs.getInt(4),
                        Math.max(0, -min), rs.getInt(7)));
                n++;
            }
            log.info("loaded {} {} rows", n, name);
        } catch (Exception e) {
            log.debug("{} load skipped: {}", name, e.getMessage());
        }
    }
}
