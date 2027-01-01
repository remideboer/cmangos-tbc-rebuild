package org.tbc.world.gamedata;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.PageText;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Items, their random properties and the pages of books as CMaNGOS writes them. It asks for fewer columns when an older
 * database lacks some, and adds the columns that came later.
 *
 * <p>Changes when: an item needs another column. Goes when all content is in tables of our own (ADR-0016).
 * <p>Works with: {@link Items} (what it makes), {@link ItemTemplate} (one item).
 */
public final class CmangosItemReader {
    private static final Logger log = LoggerFactory.getLogger(CmangosItemReader.class);
    private final Map<Integer, ItemTemplate> items = new HashMap<>();
    private final Map<Integer, List<Items.Chance>> randomLists = new HashMap<>();
    private final Map<Integer, PageText> pages = new HashMap<>();

    private CmangosItemReader() {
    }

    public static Items read(Connection c) {
        CmangosItemReader l = new CmangosItemReader();
        l.loadItems(c);
        l.loadItemSpells(c);
        l.loadItemSpellCooldowns(c);
        l.loadItemSheath(c);
        l.loadProcsPerMinute(c);
        l.loadItemTotemCategory(c);
        l.loadItemStartQuest(c);
        l.loadItemRanged(c);
        l.loadWeaponSchool(c);
        l.loadItemBuyCount(c);
        l.loadFood(c);
        l.loadTooltip(c);
        l.loadRandomLists(c);
        l.loadPages(c);
        return new Items(l.items, l.randomLists, l.pages);
    }

    private void loadFood(Connection c) {
        try (PreparedStatement ps = c.prepareStatement("SELECT entry, FoodType FROM item_template WHERE FoodType > 0");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ItemTemplate t = items.get(rs.getInt(1));
                if (t != null) {
                    t.foodType = rs.getInt(2);
                }
            }
        } catch (Exception e) {
            log.debug("item food load skipped: {}", e.getMessage());
        }
    }

    private void loadRandomLists(Connection c) {
        try (PreparedStatement ps = c.prepareStatement("SELECT entry, ench, chance FROM item_enchantment_template");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                randomLists.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>())
                        .add(new Items.Chance(rs.getInt(2), rs.getFloat(3)));
            }
        } catch (Exception e) {
            log.warn("item_enchantment_template not loaded, no item is \"of the Bear\": {}", e.getMessage());
        }
    }

    private void loadPages(Connection c) {
        try (PreparedStatement ps = c.prepareStatement("SELECT entry, text, next_page FROM page_text LIMIT 20000");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                pages.put(rs.getInt(1), new PageText(rs.getInt(1), text(rs.getString(2)), rs.getInt(3)));
            }
        } catch (Exception e) {
            log.debug("page_text load skipped: {}", e.getMessage());
        }
    }

    private static String text(String s) {
        return s == null ? "" : s;
    }

    /** item_template.startquest — the quest the client offers when the item is used. */
    private void loadItemStartQuest(Connection c) {
        String sql = "SELECT entry, startquest FROM item_template WHERE startquest <> 0";
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ItemTemplate t = items.get(rs.getInt(1));
                if (t != null) {
                    t.startQuest = rs.getInt(2);
                }
            }
        } catch (Exception e) {
            log.debug("item startquest load skipped: {}", e.getMessage());
        }
    }

    /** What the client needs for the rest of the tooltip, the sockets of the item and the page of a book. */
    private void loadTooltip(Connection c) {
        String sql = "SELECT entry, RequiredSkill, RequiredSkillRank, requiredspell, requiredhonorrank, RequiredCityRank, "
                + "RequiredReputationFaction, RequiredReputationRank, PageText, LanguageID, PageMaterial, Material, "
                + "itemset, area, Map, BagFamily, socketColor_1, socketColor_2, socketColor_3, socketContent_1, "
                + "socketContent_2, socketContent_3, socketBonus, GemProperties, ArmorDamageModifier, "
                + "RandomProperty, RandomSuffix, lockid, minMoneyLoot, maxMoneyLoot, "
                + "DisenchantID FROM item_template";
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ItemTemplate t = items.get(rs.getInt("entry"));
                if (t != null) {
                    tooltip(t, rs);
                }
            }
        } catch (Exception e) {
            log.warn("item_template tooltip columns not loaded, items have no sockets and no set: {}", e.getMessage());
        }
    }

    private static void tooltip(ItemTemplate t, ResultSet rs) throws SQLException {
        t.requiredSkill = rs.getInt("RequiredSkill");
        t.requiredSkillRank = rs.getInt("RequiredSkillRank");
        t.requiredSpell = rs.getInt("requiredspell");
        t.requiredHonorRank = rs.getInt("requiredhonorrank");
        t.requiredCityRank = rs.getInt("RequiredCityRank");
        t.requiredReputationFaction = rs.getInt("RequiredReputationFaction");
        t.requiredReputationRank = rs.getInt("RequiredReputationRank");
        t.pageText = rs.getInt("PageText");
        t.languageId = rs.getInt("LanguageID");
        t.pageMaterial = rs.getInt("PageMaterial");
        t.material = rs.getInt("Material");
        t.itemSet = rs.getInt("itemset");
        t.area = rs.getInt("area");
        t.map = rs.getInt("Map");
        t.bagFamily = rs.getInt("BagFamily");
        for (int i = 0; i < t.socketColor.length; i++) {
            t.socketColor[i] = rs.getInt("socketColor_" + (i + 1));
            t.socketContent[i] = rs.getInt("socketContent_" + (i + 1));
        }
        t.socketBonus = rs.getInt("socketBonus");
        t.gemProperties = rs.getInt("GemProperties");
        t.randomProperty = rs.getInt("RandomProperty");
        t.randomSuffix = rs.getInt("RandomSuffix");
        t.lockId = rs.getInt("lockid");
        t.minMoney = rs.getInt("minMoneyLoot");
        t.maxMoney = rs.getInt("maxMoneyLoot");
        t.disenchantId = rs.getInt("DisenchantID");
        t.armorDamageModifier = rs.getFloat("ArmorDamageModifier");
    }

    private void loadProcsPerMinute(Connection c) {
        String sql = "SELECT entry, spellppmRate_1, spellppmRate_2, spellppmRate_3, spellppmRate_4, spellppmRate_5"
                + " FROM item_template WHERE class = 2";
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ItemTemplate t = items.get(rs.getInt(1));
                for (int i = 0; t != null && i < t.spellPerMinute.length; i++) {
                    t.spellPerMinute[i] = rs.getFloat(2 + i);
                }
            }
        } catch (Exception e) {
            log.warn("procs per minute of weapons not loaded: {}", e.getMessage());
        }
    }

    /** item_template spellid_1..5 / spelltrigger_1..5 / spellcharges_1..5 — not in the base SELECT. */
    private void loadItemSpells(Connection c) {
        StringBuilder cols = new StringBuilder("SELECT entry");
        for (int i = 1; i <= 5; i++) {
            cols.append(", spellid_").append(i).append(", spelltrigger_").append(i).append(", spellcharges_").append(i);
        }
        String sql = cols.append(" FROM item_template").toString();
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ItemTemplate t = items.get(rs.getInt(1));
                if (t == null) {
                    continue;
                }
                for (int i = 0; i < 5; i++) {
                    int base = 2 + i * 3;
                    t.spellId[i] = rs.getInt(base);
                    t.spellTrigger[i] = rs.getInt(base + 1);
                    t.spellCharges[i] = rs.getInt(base + 2);
                }
            }
        } catch (Exception e) {
            log.warn("item_template spell columns load failed: {}", e.getMessage());
        }
    }

    /**
     * item_template spellcooldown_N / spellcategory_N / spellcategorycooldown_N (pickCooldowns
     * override; -1 keeps Spell.dbc). Own query so a table without them keeps the spell columns.
     */
    private void loadItemSpellCooldowns(Connection c) {
        StringBuilder cols = new StringBuilder("SELECT entry");
        for (int i = 1; i <= 5; i++) {
            cols.append(", spellcooldown_").append(i).append(", spellcategory_").append(i)
                    .append(", spellcategorycooldown_").append(i);
        }
        String sql = cols.append(" FROM item_template").toString();
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ItemTemplate t = items.get(rs.getInt(1));
                if (t == null) {
                    continue;
                }
                for (int i = 0; i < 5; i++) {
                    int base = 2 + i * 3;
                    t.spellCooldown[i] = rs.getInt(base);
                    t.spellCategory[i] = rs.getInt(base + 1);
                    t.spellCategoryCooldown[i] = rs.getInt(base + 2);
                }
            }
        } catch (Exception e) {
            log.debug("item_template spell cooldown columns skipped: {}", e.getMessage());
        }
    }

    /**
     * item_template.sheath — not in the base SELECT. Client uses this for sheathed
     * attachment points (back/hip/shield); 0 = SHEATHETYPE_NONE (models despawn).
     */
    private void loadItemSheath(Connection c) {
        String sql = "SELECT entry, sheath FROM item_template";
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ItemTemplate t = items.get(rs.getInt(1));
                if (t == null) {
                    continue;
                }
                t.sheath = rs.getInt(2);
            }
        } catch (Exception e) {
            log.warn("item_template sheath load failed: {}", e.getMessage());
        }
    }

    /** item_template.buycount. Arrows and bullets are 200, so a vendor sells that stack per click. */
    private void loadItemBuyCount(Connection c) {
        String sql = "SELECT entry, buycount FROM item_template WHERE buycount > 1";
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ItemTemplate t = items.get(rs.getInt(1));
                if (t != null) {
                    t.buyCount = Math.max(1, rs.getInt(2));
                }
            }
        } catch (Exception e) {
            log.debug("item buycount load skipped: {}", e.getMessage());
        }
    }

    /**
     * item_template.RangedModRange and ammo_type. The 8606 client multiplies Auto Shot's range by
     * RangedModRange/100 and will only fire the ammo sitting in the gear slot when ammo_type matches.
     * Leaving both at 0 makes every bow and gun report out of range.
     */
    private void loadItemRanged(Connection c) {
        String sql = "SELECT entry, RangedModRange, ammo_type FROM item_template";
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ItemTemplate t = items.get(rs.getInt(1));
                if (t == null) {
                    continue;
                }
                t.rangedModRange = rs.getFloat(2);
                t.ammoType = rs.getInt(3);
            }
        } catch (Exception e) {
            log.warn("item_template ranged columns load failed: {}", e.getMessage());
        }
    }

    /** item_template.dmg_type1: a wand shoots fire, frost, shadow and so on. */
    private void loadWeaponSchool(Connection c) {
        try (PreparedStatement ps = c.prepareStatement("SELECT entry, dmg_type1 FROM item_template WHERE dmg_type1 > 0");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ItemTemplate t = items.get(rs.getInt(1));
                if (t != null) {
                    t.dmgType[0] = rs.getInt(2);
                }
            }
        } catch (Exception e) {
            log.warn("item_template weapon schools load failed: {}", e.getMessage());
        }
    }

    /**
     * item_template.TotemCategory — Skinning Knife is 1. The item query must publish it or the
     * 8606 client reports "requires skinning knife" even when the knife is in the bags.
     */
    private void loadItemTotemCategory(Connection c) {
        String sql = "SELECT entry, TotemCategory FROM item_template WHERE TotemCategory <> 0";
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ItemTemplate t = items.get(rs.getInt(1));
                if (t == null) {
                    continue;
                }
                t.totemCategory = rs.getInt(2);
            }
        } catch (Exception e) {
            log.warn("item_template TotemCategory load failed: {}", e.getMessage());
        }
    }

    private void loadItems(Connection c) {
        String[] sqls = {
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill, dmg_min1, dmg_max1, stat_type1, stat_value1, "
                        + "stat_type2, stat_value2, stat_type3, stat_value3, stat_type4, stat_value4, "
                        + "stat_type5, stat_value5, fire_res, nature_res, frost_res, shadow_res, arcane_res, "
                        + "dmg_min2, dmg_max2, dmg_type2, stat_type6, stat_value6, stat_type7, stat_value7, "
                        + "`block`, dmg_min3, dmg_max3, dmg_type3, dmg_min4, dmg_max4, dmg_type4, "
                        + "dmg_min5, dmg_max5, dmg_type5, stat_type8, stat_value8, stat_type9, stat_value9, "
                        + "stat_type10, stat_value10 FROM item_template LIMIT 50000",
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill, dmg_min1, dmg_max1, stat_type1, stat_value1, "
                        + "stat_type2, stat_value2, stat_type3, stat_value3, stat_type4, stat_value4, "
                        + "stat_type5, stat_value5, fire_res, nature_res, frost_res, shadow_res, arcane_res, "
                        + "dmg_min2, dmg_max2, dmg_type2, stat_type6, stat_value6, stat_type7, stat_value7, "
                        + "`block`, dmg_min3, dmg_max3, dmg_type3, dmg_min4, dmg_max4, dmg_type4, "
                        + "dmg_min5, dmg_max5, dmg_type5 FROM item_template LIMIT 50000",
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill, dmg_min1, dmg_max1, stat_type1, stat_value1, "
                        + "stat_type2, stat_value2, stat_type3, stat_value3, stat_type4, stat_value4, "
                        + "stat_type5, stat_value5, fire_res, nature_res, frost_res, shadow_res, arcane_res, "
                        + "dmg_min2, dmg_max2, dmg_type2, stat_type6, stat_value6, stat_type7, stat_value7, "
                        + "`block`, dmg_min3, dmg_max3, dmg_type3 FROM item_template LIMIT 50000",
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill, dmg_min1, dmg_max1, stat_type1, stat_value1, "
                        + "stat_type2, stat_value2, stat_type3, stat_value3, stat_type4, stat_value4, "
                        + "stat_type5, stat_value5, fire_res, nature_res, frost_res, shadow_res, arcane_res, "
                        + "dmg_min2, dmg_max2, dmg_type2, stat_type6, stat_value6, stat_type7, stat_value7, "
                        + "`block` FROM item_template LIMIT 50000",
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill, dmg_min1, dmg_max1, stat_type1, stat_value1, "
                        + "stat_type2, stat_value2, stat_type3, stat_value3, stat_type4, stat_value4, "
                        + "stat_type5, stat_value5, fire_res, nature_res, frost_res, shadow_res, arcane_res, "
                        + "dmg_min2, dmg_max2, dmg_type2, stat_type6, stat_value6, stat_type7, stat_value7 "
                        + "FROM item_template LIMIT 50000",
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill, dmg_min1, dmg_max1, stat_type1, stat_value1, "
                        + "stat_type2, stat_value2, stat_type3, stat_value3, stat_type4, stat_value4, "
                        + "stat_type5, stat_value5, fire_res, nature_res, frost_res, shadow_res, arcane_res, "
                        + "dmg_min2, dmg_max2, dmg_type2, stat_type6, stat_value6 FROM item_template LIMIT 50000",
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill, dmg_min1, dmg_max1, stat_type1, stat_value1, "
                        + "stat_type2, stat_value2, stat_type3, stat_value3, stat_type4, stat_value4, "
                        + "stat_type5, stat_value5, fire_res, nature_res, frost_res, shadow_res, arcane_res, "
                        + "dmg_min2, dmg_max2, dmg_type2 FROM item_template LIMIT 50000",
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill, dmg_min1, dmg_max1, stat_type1, stat_value1, "
                        + "stat_type2, stat_value2, stat_type3, stat_value3, stat_type4, stat_value4, "
                        + "stat_type5, stat_value5, fire_res, nature_res, frost_res, shadow_res, arcane_res FROM item_template LIMIT 50000",
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill, dmg_min1, dmg_max1, stat_type1, stat_value1, "
                        + "stat_type2, stat_value2, stat_type3, stat_value3, stat_type4, stat_value4, "
                        + "stat_type5, stat_value5, fire_res, nature_res, frost_res, shadow_res FROM item_template LIMIT 50000",
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill, dmg_min1, dmg_max1, stat_type1, stat_value1, "
                        + "stat_type2, stat_value2, stat_type3, stat_value3, stat_type4, stat_value4, "
                        + "stat_type5, stat_value5, fire_res, nature_res, frost_res FROM item_template LIMIT 50000",
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill, dmg_min1, dmg_max1, stat_type1, stat_value1, "
                        + "stat_type2, stat_value2, stat_type3, stat_value3, stat_type4, stat_value4, "
                        + "stat_type5, stat_value5, fire_res, nature_res FROM item_template LIMIT 50000",
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill, dmg_min1, dmg_max1, stat_type1, stat_value1, "
                        + "stat_type2, stat_value2, stat_type3, stat_value3, stat_type4, stat_value4, "
                        + "stat_type5, stat_value5, fire_res FROM item_template LIMIT 50000",
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill, dmg_min1, dmg_max1, stat_type1, stat_value1, "
                        + "stat_type2, stat_value2, stat_type3, stat_value3, stat_type4, stat_value4, "
                        + "stat_type5, stat_value5 FROM item_template LIMIT 50000",
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill, dmg_min1, dmg_max1, stat_type1, stat_value1, "
                        + "stat_type2, stat_value2, stat_type3, stat_value3, stat_type4, stat_value4 FROM item_template LIMIT 50000",
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill, dmg_min1, dmg_max1, stat_type1, stat_value1, "
                        + "stat_type2, stat_value2, stat_type3, stat_value3 FROM item_template LIMIT 50000",
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill, dmg_min1, dmg_max1, stat_type1, stat_value1, "
                        + "stat_type2, stat_value2 FROM item_template LIMIT 50000",
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill, dmg_min1, dmg_max1, stat_type1, stat_value1 FROM item_template LIMIT 50000",
                "SELECT entry, class, subclass, name, displayid, Quality, Flags, BuyPrice, SellPrice, "
                        + "InventoryType, AllowableClass, AllowableRace, ItemLevel, RequiredLevel, maxcount, stackable, "
                        + "ContainerSlots, armor, delay, bonding, description, MaxDurability, Duration, "
                        + "RequiredDisenchantSkill FROM item_template LIMIT 50000"
        };
        for (String sql : sqls) {
            try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                int cols = rs.getMetaData().getColumnCount();
                while (rs.next()) {
                    ItemTemplate t = new ItemTemplate();
                    t.entry = rs.getInt(1);
                    t.itemClass = rs.getInt(2);
                    t.subClass = rs.getInt(3);
                    t.name = text(rs.getString(4));
                    t.displayId = rs.getInt(5);
                    t.quality = rs.getInt(6);
                    t.flags = rs.getInt(7);
                    t.buyPrice = rs.getInt(8);
                    t.sellPrice = rs.getInt(9);
                    t.inventoryType = rs.getInt(10);
                    t.allowableClass = rs.getInt(11);
                    t.allowableRace = rs.getInt(12);
                    t.itemLevel = rs.getInt(13);
                    t.requiredLevel = rs.getInt(14);
                    t.maxCount = rs.getInt(15);
                    t.stackable = Math.max(1, rs.getInt(16));
                    t.containerSlots = rs.getInt(17);
                    t.armor = rs.getInt(18);
                    t.delay = rs.getInt(19);
                    t.bonding = rs.getInt(20);
                    t.description = text(rs.getString(21));
                    t.maxDurability = rs.getInt(22);
                    t.duration = rs.getInt(23);
                    t.requiredDisenchantSkill = rs.getInt(24);
                    t.unk = -1;
                    if (cols >= 28) {
                        t.dmgMin[0] = rs.getFloat(25);
                        t.dmgMax[0] = rs.getFloat(26);
                        t.statType[0] = rs.getInt(27);
                        t.statValue[0] = rs.getInt(28);
                    }
                    if (cols >= 30) {
                        t.statType[1] = rs.getInt(29);
                        t.statValue[1] = rs.getInt(30);
                    }
                    if (cols >= 32) {
                        t.statType[2] = rs.getInt(31);
                        t.statValue[2] = rs.getInt(32);
                    }
                    if (cols >= 34) {
                        t.statType[3] = rs.getInt(33);
                        t.statValue[3] = rs.getInt(34);
                    }
                    if (cols >= 36) {
                        t.statType[4] = rs.getInt(35);
                        t.statValue[4] = rs.getInt(36);
                    }
                    if (cols >= 37) {
                        t.fireRes = rs.getInt(37);
                    }
                    if (cols >= 38) {
                        t.natureRes = rs.getInt(38);
                    }
                    if (cols >= 39) {
                        t.frostRes = rs.getInt(39);
                    }
                    if (cols >= 40) {
                        t.shadowRes = rs.getInt(40);
                    }
                    if (cols >= 41) {
                        t.arcaneRes = rs.getInt(41);
                    }
                    if (cols >= 44) {
                        t.dmgMin[1] = rs.getFloat(42);
                        t.dmgMax[1] = rs.getFloat(43);
                        t.dmgType[1] = rs.getInt(44);
                    }
                    if (cols >= 46) {
                        t.statType[5] = rs.getInt(45);
                        t.statValue[5] = rs.getInt(46);
                    }
                    if (cols >= 48) {
                        t.statType[6] = rs.getInt(47);
                        t.statValue[6] = rs.getInt(48);
                    }
                    if (cols >= 49) {
                        t.block = rs.getInt(49);
                    }
                    if (cols >= 52) {
                        t.dmgMin[2] = rs.getFloat(50);
                        t.dmgMax[2] = rs.getFloat(51);
                        t.dmgType[2] = rs.getInt(52);
                    }
                    if (cols >= 55) {
                        t.dmgMin[3] = rs.getFloat(53);
                        t.dmgMax[3] = rs.getFloat(54);
                        t.dmgType[3] = rs.getInt(55);
                    }
                    if (cols >= 58) {
                        t.dmgMin[4] = rs.getFloat(56);
                        t.dmgMax[4] = rs.getFloat(57);
                        t.dmgType[4] = rs.getInt(58);
                    }
                    if (cols >= 60) {
                        t.statType[7] = rs.getInt(59);
                        t.statValue[7] = rs.getInt(60);
                    }
                    if (cols >= 62) {
                        t.statType[8] = rs.getInt(61);
                        t.statValue[8] = rs.getInt(62);
                    }
                    if (cols >= 64) {
                        t.statType[9] = rs.getInt(63);
                        t.statValue[9] = rs.getInt(64);
                    }
                    items.put(t.entry, t);
                }
                return;
            } catch (Exception e) {
                log.debug("item_template load skipped: {}", e.getMessage());
            }
        }
    }
}
