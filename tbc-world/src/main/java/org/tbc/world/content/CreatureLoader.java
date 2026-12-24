package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;

/**
 * SQL load of the creature family: creature_template (column-set fallbacks), equipment, MinLevelMana,
 * creature_model_info and the creature / gameobject loot templates. Carved from ObjectMgr in refactoring
 * plan cycle 4.2.
 */
final class CreatureLoader {
    private static final Logger log = LoggerFactory.getLogger(CreatureLoader.class);
    private final ObjectMgr m;

    private CreatureLoader(ObjectMgr m) {
        this.m = m;
    }

    /** Same order as ObjectMgr.load. */
    static void load(ObjectMgr m, Connection c) {
        CreatureLoader l = new CreatureLoader(m);
        l.loadCreatures(c);
        l.loadDisplayChances(c);
        l.loadUnitFlags(c);
        l.loadStaticFlags(c);
        l.loadEquipment(c);
        l.loadCreatureMana(c);
        l.loadModelInfo(c);
        CreatureArmorLoader.load(c, m.models.armor);
        m.models.addons.load(c);
        l.loadCreatureLoot(c);
        l.loadGameObjectLoot(c);
        l.loadSkinningLootIds(c);
        l.loadSkinningLoot(c);
    }
    /** Side-load gear ids. A missing column must not fail the creature_template name/display load. */
    private void loadEquipment(Connection c) {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT Entry, EquipmentTemplateId FROM creature_template");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int id = rs.getInt(2);
                if (id > 0) {
                    m.equipmentByEntry.put(rs.getInt(1), id);
                }
            }
        } catch (Exception e) {
            log.warn("creature equipment id load failed: {}", e.getMessage());
        }
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT entry, equipentry1, equipentry2, equipentry3 FROM creature_equip_template");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                m.equipmentItems.put(rs.getInt(1), new int[] {rs.getInt(2), rs.getInt(3), rs.getInt(4)});
            }
        } catch (Exception e) {
            log.warn("creature_equip_template load failed: {}", e.getMessage());
        }
    }

    private void loadCreatures(Connection c) {
        if (loadCreaturesSql(c,
                "SELECT Entry, Name, SubName, IconName, DisplayId1, DisplayId2, DisplayId3, DisplayId4, "
                        + "CreatureTypeFlags, CreatureType, Family, `Rank`, PetSpellDataId, HealthMultiplier, "
                        + "PowerMultiplier, RacialLeader, Faction, MinLevelHealth, MinLevel, NpcFlags, ScriptName, "
                        + "AIName, ExtraFlags, MinMeleeDmg, MaxMeleeDmg, MeleeBaseAttackTime, LootId, MinLootGold, MaxLootGold, InhabitType "
                        + "FROM creature_template",
                true, true)) {
            log.info("loaded {} creature_template rows", m.creatures.size());
            return;
        }
        if (loadCreaturesSql(c,
                "SELECT Entry, Name, SubName, IconName, ModelId1, ModelId2, ModelId3, ModelId4, "
                        + "CreatureTypeFlags, CreatureType, Family, `Rank`, PetSpellDataId, HealthMultiplier, "
                        + "PowerMultiplier, RacialLeader, Faction, MinLevelHealth, MinLevel, NpcFlags, ScriptName, "
                        + "AIName, ExtraFlags, MinMeleeDmg, MaxMeleeDmg, MeleeBaseAttackTime, LootId, MinLootGold, MaxLootGold, InhabitType "
                        + "FROM creature_template",
                true, true)) {
            log.info("loaded {} creature_template rows", m.creatures.size());
            return;
        }
        if (loadCreaturesSql(c,
                "SELECT Entry, Name, SubName, IconName, ModelId1, ModelId2, ModelId3, ModelId4, "
                        + "CreatureTypeFlags, CreatureType, Family, `Rank`, PetSpellDataId, HealthMultiplier, "
                        + "PowerMultiplier, RacialLeader, Faction, MinLevelHealth, MinLevel, NpcFlags, ScriptName, "
                        + "AIName, ExtraFlags, MinMeleeDmg, MaxMeleeDmg, MeleeBaseAttackTime, LootId, MinLootGold, MaxLootGold "
                        + "FROM creature_template",
                true, true)) {
            log.info("loaded {} creature_template rows", m.creatures.size());
            return;
        }
        if (loadCreaturesSql(c,
                "SELECT Entry, Name, SubName, IconName, DisplayId1, DisplayId2, DisplayId3, DisplayId4, "
                        + "CreatureTypeFlags, CreatureType, Family, `Rank`, PetSpellDataId, HealthMultiplier, "
                        + "PowerMultiplier, RacialLeader, Faction, MinLevelHealth, MinLevel, NpcFlags, ScriptName, "
                        + "AIName, ExtraFlags, MinMeleeDmg, MaxMeleeDmg, MeleeBaseAttackTime, LootId, MinLootGold, MaxLootGold "
                        + "FROM creature_template",
                true, true)) {
            log.info("loaded {} creature_template rows", m.creatures.size());
            return;
        }
        if (loadCreaturesSql(c,
                "SELECT Entry, Name, SubName, IconName, ModelId1, ModelId2, ModelId3, ModelId4, "
                        + "CreatureTypeFlags, CreatureType, Family, `Rank`, PetSpellDataId, HealthMultiplier, "
                        + "PowerMultiplier, RacialLeader, Faction, MinLevelHealth, MinLevel, NpcFlags, ScriptName "
                        + "FROM creature_template",
                true, false)) {
            log.info("loaded {} creature_template rows", m.creatures.size());
            return;
        }
        if (loadCreaturesSql(c,
                "SELECT Entry, Name, SubName, IconName, DisplayId1, DisplayId2, DisplayId3, DisplayId4, "
                        + "CreatureTypeFlags, CreatureType, Family, `Rank`, PetSpellDataId, HealthMultiplier, "
                        + "PowerMultiplier, RacialLeader, Faction, MinLevelHealth, MinLevel, NpcFlags, ScriptName "
                        + "FROM creature_template",
                true, false)) {
            log.info("loaded {} creature_template rows", m.creatures.size());
            return;
        }
        if (loadCreaturesSimple(c,
                "SELECT Entry, Name, ModelId1, Faction, MinLevelHealth, MinLevel, NpcFlags, ScriptName "
                        + "FROM creature_template")) {
            log.info("loaded {} creature_template rows (simple)", m.creatures.size());
            return;
        }
        if (loadCreaturesSimple(c,
                "SELECT Entry, Name, DisplayId1, Faction, MinLevelHealth, MinLevel, NpcFlags, ScriptName "
                        + "FROM creature_template")) {
            log.info("loaded {} creature_template rows (simple)", m.creatures.size());
            return;
        }
        if (loadCreaturesSimple(c,
                "SELECT entry, name, modelid_1, faction_A, minhealth, minlevel, npcflag, ScriptName "
                        + "FROM creature_template")) {
            log.info("loaded {} creature_template rows (trinity)", m.creatures.size());
            return;
        }
        log.warn("creature_template column mismatch, using seed templates");
    }

    /** creature_template MinLevelMana → {@link ObjectMgr#creatureMana} (CMaNGOS SelectLevel). */
    private void loadCreatureMana(Connection c) {
        String[] sqls = {
                "SELECT Entry, MinLevelMana FROM creature_template WHERE MinLevelMana > 0",
                "SELECT entry, minmana FROM creature_template WHERE minmana > 0",
                "SELECT Entry, MinLevelMana FROM creature_template WHERE MinLevelMana > 0"
        };
        for (String sql : sqls) {
            try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                int n = 0;
                while (rs.next()) {
                    int mana = rs.getInt(2);
                    if (mana > 0) {
                        m.creatureMana.put(rs.getInt(1), mana);
                        n++;
                    }
                }
                log.info("loaded MinLevelMana for {} creatures", n);
                return;
            } catch (Exception e) {
                log.debug("creature mana query skipped: {}", e.getMessage());
            }
        }
    }

    private boolean loadCreaturesSql(Connection c, String sql, boolean full, boolean combat) {
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int entry = rs.getInt(1);
                String name = SqlText.nz(rs.getString(2));
                if (full && combat) {
                    int inhabit = inhabitTypeOrDefault(rs);
                    m.creatures.put(entry, new CreatureTemplate(
                            entry, name, rs.getInt(5), rs.getInt(17), Math.max(1, rs.getInt(18)), rs.getInt(19),
                            rs.getInt(20), SqlText.nz(rs.getString(21)), "", 0,
                            SqlText.nz(rs.getString(3)), SqlText.nz(rs.getString(4)), rs.getInt(6), rs.getInt(7), rs.getInt(8),
                            rs.getInt(9), rs.getInt(10), rs.getInt(11), rs.getInt(12), rs.getInt(13),
                            rs.getFloat(14), rs.getFloat(15), rs.getInt(16),
                            SqlText.nz(rs.getString(22)), rs.getInt(23), rs.getFloat(24), rs.getFloat(25),
                            Math.max(1, rs.getInt(26)), 0f, rs.getInt(27), rs.getInt(28), rs.getInt(29), inhabit));
                } else if (full) {
                    m.creatures.put(entry, new CreatureTemplate(
                            entry, name, rs.getInt(5), rs.getInt(17), Math.max(1, rs.getInt(18)), rs.getInt(19),
                            rs.getInt(20), SqlText.nz(rs.getString(21)), "", 0,
                            SqlText.nz(rs.getString(3)), SqlText.nz(rs.getString(4)), rs.getInt(6), rs.getInt(7), rs.getInt(8),
                            rs.getInt(9), rs.getInt(10), rs.getInt(11), rs.getInt(12), rs.getInt(13),
                            rs.getFloat(14), rs.getFloat(15), rs.getInt(16)));
                } else {
                    m.creatures.put(entry, new CreatureTemplate(
                            entry, name, rs.getInt(5), rs.getInt(17), Math.max(1, rs.getInt(18)), rs.getInt(19),
                            rs.getInt(20), SqlText.nz(rs.getString(21)), "", 0));
                }
            }
            return true;
        } catch (Exception e) {
            log.warn("creature_template query failed: {}", e.getMessage());
            return false;
        }
    }

    private static int inhabitTypeOrDefault(ResultSet rs) {
        try {
            int v = rs.getInt("InhabitType");
            if (rs.wasNull() || v <= 0) {
                return org.tbc.world.map.CreatureGrounding.DEFAULT_INHABIT;
            }
            return v;
        } catch (Exception e) {
            return org.tbc.world.map.CreatureGrounding.DEFAULT_INHABIT;
        }
    }

    /** DisplayIdProbability1-4 (schema s2479+). The old ModelId1-4 schema has none: even pick at spawn. */
    private void loadDisplayChances(Connection c) {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT Entry, DisplayIdProbability1, DisplayIdProbability2, DisplayIdProbability3, "
                        + "DisplayIdProbability4 FROM creature_template");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                m.models.displayChances.put(rs.getInt(1),
                        new int[] {rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getInt(5)});
            }
            log.info("loaded display probabilities for {} creature_template rows", m.models.displayChances.size());
        } catch (Exception e) {
            log.info("creature_template has no DisplayIdProbability columns, even display pick: {}", e.getMessage());
        }
    }

    /** UnitFlags / DynamicFlags (same names in the ModelId and DisplayId schema). */
    private void loadUnitFlags(Connection c) {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT Entry, UnitFlags, DynamicFlags FROM creature_template "
                        + "WHERE UnitFlags <> 0 OR DynamicFlags <> 0");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                // Unsigned columns: getInt refuses a flag in the top bit.
                int unitFlags = (int) rs.getLong(2);
                int dynamicFlags = (int) rs.getLong(3);
                if (unitFlags != 0) {
                    m.models.unitFlags.put(rs.getInt(1), unitFlags);
                }
                if (dynamicFlags != 0) {
                    m.models.dynamicFlags.put(rs.getInt(1), dynamicFlags);
                }
            }
            log.info("loaded UnitFlags for {} and DynamicFlags for {} creature_template rows",
                    m.models.unitFlags.size(), m.models.dynamicFlags.size());
        } catch (Exception e) {
            log.warn("creature_template UnitFlags / DynamicFlags not loaded: {}", e.getMessage());
        }
    }

    private void loadStaticFlags(Connection c) {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT Entry, StaticFlags1 FROM creature_template WHERE StaticFlags1 <> 0");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                m.models.staticFlags.put(rs.getInt(1), (int) rs.getLong(2));
            }
            log.info("loaded StaticFlags1 for {} creature_template rows", m.models.staticFlags.size());
        } catch (Exception e) {
            log.warn("creature_template StaticFlags1 not loaded: {}", e.getMessage());
        }
    }

    private void loadModelInfo(Connection c) {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT modelid, combat_reach FROM creature_model_info");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                m.models.combatReach.put(rs.getInt(1), rs.getFloat(2));
            }
            log.info("loaded {} creature_model_info rows", m.models.combatReach.size());
        } catch (Exception e) {
            log.debug("creature_model_info load skipped: {}", e.getMessage());
        }
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT modelid, modelid_other_gender FROM creature_model_info WHERE modelid_other_gender <> 0");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                m.models.otherGender.put(rs.getInt(1), rs.getInt(2));
            }
        } catch (Exception e) {
            log.debug("creature_model_info other gender skipped: {}", e.getMessage());
        }
    }

    private void loadCreatureLoot(Connection c) {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT entry, item, ChanceOrQuestChance, mincountOrRef, maxcount FROM creature_loot_template");
             ResultSet rs = ps.executeQuery()) {
            int n = 0;
            while (rs.next()) {
                int minCount = rs.getInt(4);
                if (minCount < 0) {
                    // Reference rows are not expanded yet.
                    continue;
                }
                float chanceRaw = rs.getFloat(3);
                boolean needsQuest = chanceRaw < 0f;
                float chance = Math.abs(chanceRaw);
                m.creatureLoot.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>())
                        .add(new LootRow(rs.getInt(2), chance, minCount, Math.max(minCount, rs.getInt(5)), needsQuest));
                n++;
            }
            log.info("loaded {} creature_loot_template rows", n);
        } catch (Exception e) {
            log.debug("creature_loot_template load skipped: {}", e.getMessage());
        }
    }

    private void loadSkinningLootIds(Connection c) {
        String[] sqls = {
                "SELECT Entry, SkinningLootId FROM creature_template WHERE SkinningLootId > 0",
                "SELECT entry, skinning_lootid FROM creature_template WHERE skinning_lootid > 0"
        };
        for (String sql : sqls) {
            try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                int n = 0;
                while (rs.next()) {
                    m.skinning.lootIdByEntry.put(rs.getInt(1), rs.getInt(2));
                    n++;
                }
                log.info("loaded {} SkinningLootId rows", n);
                return;
            } catch (Exception e) {
                log.debug("SkinningLootId load skipped: {}", e.getMessage());
            }
        }
    }

    private void loadSkinningLoot(Connection c) {
        String[] sqls = {
                "SELECT entry, item, ChanceOrQuestChance, groupid, mincountOrRef, maxcount FROM skinning_loot_template",
                "SELECT entry, item, ChanceOrQuestChance, mincountOrRef, maxcount FROM skinning_loot_template"
        };
        for (String sql : sqls) {
            try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                int cols = rs.getMetaData().getColumnCount();
                int n = 0;
                while (rs.next()) {
                    int minIndex = cols >= 6 ? 5 : 4;
                    int maxIndex = cols >= 6 ? 6 : 5;
                    int minCount = rs.getInt(minIndex);
                    if (minCount < 0) {
                        continue;
                    }
                    float chanceRaw = rs.getFloat(3);
                    boolean needsQuest = chanceRaw < 0f;
                    float chance = Math.abs(chanceRaw);
                    int group = cols >= 6 ? rs.getInt(4) : 0;
                    m.skinning.rows.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>())
                            .add(new LootRow(rs.getInt(2), chance, minCount, Math.max(minCount, rs.getInt(maxIndex)),
                                    needsQuest, group));
                    n++;
                }
                log.info("loaded {} skinning_loot_template rows", n);
                return;
            } catch (Exception e) {
                log.debug("skinning_loot_template load skipped: {}", e.getMessage());
            }
        }
    }

    private void loadGameObjectLoot(Connection c) {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT entry, item, ChanceOrQuestChance, mincountOrRef, maxcount FROM gameobject_loot_template");
             ResultSet rs = ps.executeQuery()) {
            int n = 0;
            while (rs.next()) {
                int minCount = rs.getInt(4);
                if (minCount < 0) {
                    continue;
                }
                float chanceRaw = rs.getFloat(3);
                boolean needsQuest = chanceRaw < 0f;
                float chance = Math.abs(chanceRaw);
                m.gameObjectLoot.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>())
                        .add(new LootRow(rs.getInt(2), chance, minCount, Math.max(minCount, rs.getInt(5)), needsQuest));
                n++;
            }
            log.info("loaded {} gameobject_loot_template rows", n);
        } catch (Exception e) {
            log.debug("gameobject_loot_template load skipped: {}", e.getMessage());
        }
    }

    private boolean loadCreaturesSimple(Connection c, String sql) {
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int entry = rs.getInt(1);
                m.creatures.put(entry, new CreatureTemplate(
                        entry, SqlText.nz(rs.getString(2)), rs.getInt(3), rs.getInt(4),
                        Math.max(1, rs.getInt(5)), rs.getInt(6), rs.getInt(7), SqlText.nz(rs.getString(8)), "", 0));
            }
            return true;
        } catch (Exception e) {
            log.warn("creature_template simple query failed: {}", e.getMessage());
            return false;
        }
    }
}
