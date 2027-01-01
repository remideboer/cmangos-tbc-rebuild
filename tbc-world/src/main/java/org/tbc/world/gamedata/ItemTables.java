package org.tbc.world.gamedata;

import org.tbc.world.content.ItemTemplate;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.function.ToIntFunction;
import java.util.stream.IntStream;

/**
 * Which table of {@code db/content/0002_items.sql} holds what of an item. Each has the way to its rows beside the way
 * back, so that the builder and the reader cannot disagree about a column.
 *
 * <p>Changes when: an item gets another table or column.
 * <p>Works with: {@link ItemReader} (reads them), {@code ContentBuilder} (writes them), {@link ItemWords} (the words in
 * them).
 */
public final class ItemTables {
    private static final List<Integer> CLASSES = bits(Items.CLASSES);
    private static final List<Integer> RACES = bits(Items.RACES);

    /** Puts one row into the item. Column 1 is the number of the item, so the rest starts at 2. */
    interface Reading {
        void take(ItemTemplate t, ResultSet rs) throws SQLException;
    }

    /** {@code rows} leaves the number of the item out; no rows means that the item does not have it. */
    public record Part(String table, String columns, Function<ItemTemplate, List<List<Object>>> rows, Reading reading) {
    }

    /** All but {@code item_kind} itself and {@code item_kind_disenchant}, which names a loot table. */
    public static final List<Part> PARTS = List.of(
            new Part("item_kind_description", "description", t -> t.description.isEmpty() ? none() : row(t.description),
                    (t, rs) -> t.description = rs.getString(2)),
            new Part("item_kind_flag", "flag", t -> each(ItemWords.FLAG.ofBits(t.flags)),
                    (t, rs) -> t.flags |= ItemWords.FLAG.bit(rs.getString(2))),
            number("item_kind_max_owned", "max_owned", t -> t.maxCount, (t, v) -> t.maxCount = v),
            number("item_kind_lifetime", "lifetime_seconds", t -> t.duration, (t, v) -> t.duration = v),
            new Part("item_kind_worn", "worn_as, sheath", t -> t.inventoryType == 0 ? none()
                    : row(ItemWords.WORN_AS.word(t.inventoryType), ItemWords.SHEATH.word(t.sheath)), (t, rs) -> {
                        t.inventoryType = ItemWords.WORN_AS.number(rs.getString(2));
                        t.sheath = ItemWords.SHEATH.number(rs.getString(3));
                    }),
            number("item_kind_durability", "max_durability", t -> t.maxDurability, (t, v) -> t.maxDurability = v),
            number("item_kind_armor", "armor", t -> t.armor, (t, v) -> t.armor = v),
            new Part("item_kind_bonus", "amount", t -> t.armorDamageModifier == 0 ? none() : row(exact(t.armorDamageModifier)),
                    (t, rs) -> t.armorDamageModifier = rs.getFloat(2)),
            number("item_kind_block", "block_value", t -> t.block, (t, v) -> t.block = v),
            new Part("item_kind_resistance", "school, amount", ItemTables::resistances, ItemTables::resistance),
            new Part("item_kind_stat", "position, stat, amount", t -> lines(t.statType.length, i -> t.statValue[i] != 0,
                    i -> List.of(i + 1, ItemWords.STAT.word(t.statType[i]), t.statValue[i])), (t, rs) -> {
                        t.statType[rs.getInt(2) - 1] = ItemWords.STAT.number(rs.getString(3));
                        t.statValue[rs.getInt(2) - 1] = rs.getInt(4);
                    }),
            number("item_kind_set", "set_id", t -> t.itemSet, (t, v) -> t.itemSet = v),
            number("item_kind_swing", "swing_ms", t -> t.delay, (t, v) -> t.delay = v),
            new Part("item_kind_damage", "position, school, min_damage, max_damage",
                    t -> lines(t.dmgType.length, i -> t.dmgMin[i] != 0 || t.dmgMax[i] != 0, i -> List.of(i + 1,
                            ItemWords.SCHOOL.word(t.dmgType[i]), exact(t.dmgMin[i]), exact(t.dmgMax[i]))), (t, rs) -> {
                        int i = rs.getInt(2) - 1;
                        t.dmgType[i] = ItemWords.SCHOOL.number(rs.getString(3));
                        t.dmgMin[i] = rs.getFloat(4);
                        t.dmgMax[i] = rs.getFloat(5);
                    }),
            new Part("item_kind_range", "range_percent", t -> t.rangedModRange == 0 ? none() : row(exact(t.rangedModRange)),
                    (t, rs) -> t.rangedModRange = rs.getFloat(2)),
            new Part("item_kind_ammo", "ammo", t -> t.ammoType == 0 ? none() : row(ItemWords.AMMO.word(t.ammoType)),
                    (t, rs) -> t.ammoType = ItemWords.AMMO.number(rs.getString(2))),
            new Part("item_kind_class", "class_id", t -> allowed(t.allowableClass, CLASSES),
                    (t, rs) -> t.allowableClass = allow(t.allowableClass, rs.getInt(2))),
            new Part("item_kind_race", "race_id", t -> allowed(t.allowableRace, RACES),
                    (t, rs) -> t.allowableRace = allow(t.allowableRace, rs.getInt(2))),
            new Part("item_kind_required_skill", "skill_id, skill_rank",
                    t -> t.requiredSkill == 0 ? none() : row(t.requiredSkill, t.requiredSkillRank), (t, rs) -> {
                        t.requiredSkill = rs.getInt(2);
                        t.requiredSkillRank = rs.getInt(3);
                    }),
            number("item_kind_required_spell", "spell_id", t -> t.requiredSpell, (t, v) -> t.requiredSpell = v),
            number("item_kind_required_honor", "honor_rank", t -> t.requiredHonorRank, (t, v) -> t.requiredHonorRank = v),
            new Part("item_kind_required_reputation", "faction_id, standing", t -> t.requiredReputationFaction == 0 ? none()
                    : row(t.requiredReputationFaction, ItemWords.STANDING.word(t.requiredReputationRank)), (t, rs) -> {
                        t.requiredReputationFaction = rs.getInt(2);
                        t.requiredReputationRank = ItemWords.STANDING.number(rs.getString(3));
                    }),
            number("item_kind_only_in_area", "area_id", t -> t.area, (t, v) -> t.area = v),
            number("item_kind_only_on_map", "map_id", t -> t.map, (t, v) -> t.map = v),
            new Part("item_kind_spell", "position, spell_id, cast_when", t -> spells(t, i -> true,
                    i -> List.of(i + 1, t.spellId[i], ItemWords.CAST_WHEN.word(t.spellTrigger[i]))), (t, rs) -> {
                        t.spellId[rs.getInt(2) - 1] = rs.getInt(3);
                        t.spellTrigger[rs.getInt(2) - 1] = ItemWords.CAST_WHEN.number(rs.getString(4));
                    }),
            new Part("item_kind_spell_charges", "position, charges, gone_when_empty", t -> spells(t, i -> t.spellCharges[i] != 0,
                    i -> List.of(i + 1, Math.abs(t.spellCharges[i]), t.spellCharges[i] < 0 ? 1 : 0)),
                    (t, rs) -> t.spellCharges[rs.getInt(2) - 1] = rs.getInt(3) * (rs.getInt(4) == 1 ? -1 : 1)),
            ofSpell("item_kind_spell_cooldown", "cooldown_ms", 0, t -> t.spellCooldown),
            ofSpell("item_kind_spell_category", "category_id", 1, t -> t.spellCategory),
            ofSpell("item_kind_spell_category_cooldown", "cooldown_ms", 0, t -> t.spellCategoryCooldown),
            new Part("item_kind_spell_proc", "position, procs_per_minute", t -> spells(t, i -> t.spellPerMinute[i] > 0,
                    i -> List.of(i + 1, exact(t.spellPerMinute[i]))),
                    (t, rs) -> t.spellPerMinute[rs.getInt(2) - 1] = rs.getFloat(3)),
            number("item_kind_quest", "quest_id", t -> t.startQuest, (t, v) -> t.startQuest = v),
            new Part("item_kind_food", "food", t -> t.foodType == 0 ? none() : row(ItemWords.FOOD.word(t.foodType)),
                    (t, rs) -> t.foodType = ItemWords.FOOD.number(rs.getString(2))),
            number("item_kind_tool", "tool_id", t -> t.totemCategory, (t, v) -> t.totemCategory = v),
            number("item_kind_bag", "slots", t -> t.containerSlots, (t, v) -> t.containerSlots = v),
            new Part("item_kind_bag_family", "family", t -> each(ItemWords.BAG_FAMILY.ofBits(t.bagFamily)),
                    (t, rs) -> t.bagFamily |= ItemWords.BAG_FAMILY.bit(rs.getString(2))),
            number("item_kind_lock", "lock_id", t -> t.lockId, (t, v) -> t.lockId = v),
            new Part("item_kind_money", "min_copper, max_copper",
                    t -> t.minMoney == 0 && t.maxMoney == 0 ? none() : row(t.minMoney, t.maxMoney), (t, rs) -> {
                        t.minMoney = rs.getInt(2);
                        t.maxMoney = rs.getInt(3);
                    }),
            new Part("item_kind_socket", "position, color", t -> lines(t.socketColor.length, i -> t.socketColor[i] != 0,
                    i -> List.of(i + 1, ItemWords.SOCKET.word(t.socketColor[i]))),
                    (t, rs) -> t.socketColor[rs.getInt(2) - 1] = ItemWords.SOCKET.number(rs.getString(3))),
            number("item_kind_socket_bonus", "enchantment_id", t -> t.socketBonus, (t, v) -> t.socketBonus = v),
            number("item_kind_gem", "gem_property_id", t -> t.gemProperties, (t, v) -> t.gemProperties = v),
            new Part("item_kind_random", "random_list_id", t -> t.randomProperty == 0 && t.randomSuffix == 0 ? none()
                    : row(t.randomProperty != 0 ? t.randomProperty : t.randomSuffix), null),
            new Part("item_kind_page", "page_id, language_id, background", t -> t.pageText == 0 ? none()
                    : row(t.pageText, t.languageId, ItemWords.BACKGROUND.word(t.pageMaterial)), (t, rs) -> {
                        t.pageText = rs.getInt(2);
                        t.languageId = rs.getInt(3);
                        t.pageMaterial = ItemWords.BACKGROUND.number(rs.getString(4));
                    }));

    public static final String KIND = "name, class_number, subclass_number, quality, binds, material, display_id, "
            + "item_level, required_level, max_stack, buy_price_copper, buy_count, sell_price_copper";

    private ItemTables() {
    }

    public static List<Object> kind(ItemTemplate t) {
        return List.of(t.entry, t.name, t.itemClass, t.subClass, ItemWords.QUALITY.word(t.quality),
                ItemWords.BINDS.word(t.bonding), ItemWords.MATERIAL.word(t.material), t.displayId, t.itemLevel,
                t.requiredLevel, t.stackable, t.buyPrice, t.buyCount, t.sellPrice);
    }

    static ItemTemplate kind(ResultSet rs) throws SQLException {
        ItemTemplate t = new ItemTemplate();
        t.entry = rs.getInt(1);
        t.name = rs.getString(2);
        t.itemClass = rs.getInt(3);
        t.subClass = rs.getInt(4);
        t.quality = ItemWords.QUALITY.number(rs.getString(5));
        t.bonding = ItemWords.BINDS.number(rs.getString(6));
        t.material = ItemWords.MATERIAL.number(rs.getString(7));
        t.displayId = rs.getInt(8);
        t.itemLevel = rs.getInt(9);
        t.requiredLevel = rs.getInt(10);
        t.stackable = rs.getInt(11);
        t.buyPrice = rs.getInt(12);
        t.buyCount = rs.getInt(13);
        t.sellPrice = rs.getInt(14);
        t.delay = 0; // no row: it does not swing
        return t;
    }

    private interface Setting {
        void set(ItemTemplate t, int value);
    }

    /** A table with one number, where 0 is the same as not having it. */
    private static Part number(String table, String column, ToIntFunction<ItemTemplate> get, Setting set) {
        return new Part(table, column, t -> get.applyAsInt(t) == 0 ? none() : row(get.applyAsInt(t)),
                (t, rs) -> set.set(t, rs.getInt(2)));
    }

    /** A number beside a spell of the item, which has it from {@code least} up. */
    private static Part ofSpell(String table, String column, int least, Function<ItemTemplate, int[]> values) {
        return new Part(table, "position, " + column, t -> spells(t, i -> values.apply(t)[i] >= least,
                i -> List.of(i + 1, values.apply(t)[i])), (t, rs) -> values.apply(t)[rs.getInt(2) - 1] = rs.getInt(3));
    }

    private static List<List<Object>> none() {
        return List.of();
    }

    private static List<List<Object>> row(Object... values) {
        return List.of(List.of(values));
    }

    private static List<List<Object>> each(List<?> values) {
        return values.stream().map(v -> List.<Object>of(v)).toList();
    }

    private static List<List<Object>> lines(int places, IntPredicate has, IntFunction<List<Object>> line) {
        return IntStream.range(0, places).filter(has).mapToObj(line).toList();
    }

    private static List<List<Object>> spells(ItemTemplate t, IntPredicate has, IntFunction<List<Object>> line) {
        return lines(t.spellId.length, i -> t.spellId[i] != 0 && has.test(i), line);
    }

    /** By way of the text, or 0.1 becomes 0.10000000149. */
    private static double exact(float value) {
        return Double.parseDouble(Float.toString(value));
    }

    private static List<List<Object>> allowed(int mask, List<Integer> all) {
        return mask == -1 ? none() : each(all.stream().filter(id -> (mask >> id - 1 & 1) != 0).toList());
    }

    /** -1 is everyone: the first row makes it a list. */
    private static int allow(int mask, int id) {
        return (mask == -1 ? 0 : mask) | 1 << id - 1;
    }

    private static List<Integer> bits(int mask) {
        return IntStream.rangeClosed(1, Integer.SIZE).filter(id -> (mask >> id - 1 & 1) != 0).boxed().toList();
    }

    private static List<List<Object>> resistances(ItemTemplate t) {
        List<List<Object>> out = new ArrayList<>();
        int[] amounts = {t.fireRes, t.natureRes, t.frostRes, t.shadowRes, t.arcaneRes};
        for (int i = 0; i < amounts.length; i++) {
            if (amounts[i] != 0) {
                out.add(List.of(ItemWords.SCHOOL.word(i + 2), amounts[i]));
            }
        }
        return out;
    }

    private static void resistance(ItemTemplate t, ResultSet rs) throws SQLException {
        int amount = rs.getInt(3);
        switch (rs.getString(2)) {
            case "fire" -> t.fireRes = amount;
            case "nature" -> t.natureRes = amount;
            case "frost" -> t.frostRes = amount;
            case "shadow" -> t.shadowRes = amount;
            default -> t.arcaneRes = amount;
        }
    }
}
