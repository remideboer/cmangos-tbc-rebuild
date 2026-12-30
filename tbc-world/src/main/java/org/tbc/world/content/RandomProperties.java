package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Item;
import org.tbc.world.net.wow8606.DbcFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * "of the Bear" and the like. item_enchantment_template says which ones an item can roll. A property (positive id) has
 * fixed enchants. A suffix (negative id) has a share per enchant, taken from the points for the level, quality and
 * slot of the item. CMaNGOS Item::GenerateItemRandomPropertyId, GenerateEnchSuffixFactor, SetItemRandomProperties.
 *
 * <p>Changes when: such a name is rolled, or its enchants worked out, in another way.
 * <p>Works with: {@link ItemStore}, {@link LootTables} and {@link CreateItemApplier} (roll for a new item),
 * {@link ItemTemplate} (what an item can roll), {@link DbcFile} (reads the client files).
 */
public final class RandomProperties {
    private static final Logger log = LoggerFactory.getLogger(RandomProperties.class);
    private static final int ENCHANTS = 3;
    /** Suffixes fill the first three of the five enchantment slots, properties the last three. */
    private static final int FIRST_PROPERTY = 2;
    private static final int PROPERTY_ENCHANT = 2;
    private static final int SUFFIX_ENCHANT = 19;
    private static final int SUFFIX_SHARE = 22;
    private static final float SHARE_OF = 10_000f;
    private static final int COLUMNS_PER_QUALITY = 5;
    private static final int UNCOMMON = 2;
    private static final int EPIC = 4;
    /** Column in RandPropPoints.dbc per InventoryType; -1 has no points. */
    private static final int[] COLUMN = {-1, 0, 2, 1, 0, 0, 1, 0, 1, 2, 1, 2, 1, 3, 2, 4, 2, 0, -1, -1, 0, 3, 3, 2,
        -1, 4, 4, -1, -1};

    /** {@code shares}: ten-thousandths of the points of the item, or null for a fixed enchant. */
    public record Kind(int[] enchants, int[] shares) {
    }

    private record Chance(int id, float percent) {
    }

    private final Map<Integer, List<Chance>> lists = new HashMap<>();
    private final Map<Integer, Kind> kinds = new HashMap<>();
    /** Item level to epic, rare and uncommon points, five columns each. */
    private final Map<Integer, int[]> points = new HashMap<>();

    static void load(Connection c, Path dataDir, Collection<ItemTemplate> items) {
        RandomProperties all = new RandomProperties();
        all.read(dataDir);
        try (PreparedStatement ps = c.prepareStatement("SELECT entry, ench, chance FROM item_enchantment_template");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                all.putChance(rs.getInt(1), rs.getInt(2), rs.getFloat(3));
            }
        } catch (Exception e) {
            log.warn("item_enchantment_template not loaded, no item is \"of the Bear\": {}", e.getMessage());
        }
        for (ItemTemplate t : items) {
            if (t.randomProperty != 0 || t.randomSuffix != 0) {
                t.rolls = all;
            }
        }
    }

    private void read(Path dataDir) {
        rows(dataDir, "ItemRandomProperties.dbc").forEach(r -> put(r[0], new Kind(three(r, PROPERTY_ENCHANT), null)));
        rows(dataDir, "ItemRandomSuffix.dbc").forEach(r ->
                put(-r[0], new Kind(three(r, SUFFIX_ENCHANT), three(r, SUFFIX_SHARE))));
        rows(dataDir, "RandPropPoints.dbc").forEach(r -> putPoints(r[0], java.util.Arrays.copyOfRange(r, 1, r.length)));
    }

    private static List<int[]> rows(Path dataDir, String name) {
        Path file = dataDir == null ? null : dataDir.resolve("dbc").resolve(name);
        if (file == null || !Files.isRegularFile(file)) {
            return List.of();
        }
        try {
            return DbcFile.load(file).records;
        } catch (Exception e) {
            log.warn("{} load failed: {}", name, e.getMessage());
            return List.of();
        }
    }

    private static int[] three(int[] row, int from) {
        return java.util.Arrays.copyOfRange(row, from, from + ENCHANTS);
    }

    /** {@code id} is negative for a suffix. */
    public void put(int id, Kind kind) {
        kinds.put(id, kind);
    }

    public void putChance(int list, int id, float percent) {
        lists.computeIfAbsent(list, k -> new ArrayList<>()).add(new Chance(id, percent));
    }

    public void putPoints(int itemLevel, int[] columns) {
        points.put(itemLevel, columns);
    }

    /** What a new item becomes: 0 for nothing, negative for a suffix. */
    public static int roll(ItemTemplate t) {
        if (t == null || t.rolls == null) {
            return 0;
        }
        int sign = t.randomProperty != 0 ? 1 : -1;
        List<Chance> list = t.rolls.lists.getOrDefault(t.randomProperty != 0 ? t.randomProperty : t.randomSuffix,
                List.of());
        double sum = list.stream().mapToDouble(Chance::percent).sum();
        double left = ThreadLocalRandom.current().nextDouble() * sum;
        for (Chance chance : list) {
            left -= chance.percent;
            if (left < 0 && t.rolls.kinds.containsKey(sign * chance.id)) {
                return sign * chance.id;
            }
        }
        return 0;
    }

    /** The points a suffix shares out on this item; the client reckons its tooltip from them. */
    public static int seed(ItemTemplate t) {
        int[] row = t == null || t.rolls == null || t.randomSuffix == 0 ? null : t.rolls.points.get(t.itemLevel);
        int column = t == null || t.inventoryType < 0 || t.inventoryType >= COLUMN.length ? -1 : COLUMN[t.inventoryType];
        if (row == null || column < 0 || t.quality < UNCOMMON || t.quality > EPIC) {
            return 0;
        }
        return row[(EPIC - t.quality) * COLUMNS_PER_QUALITY + column];
    }

    /** The enchants that belong to the property of the item. */
    public static void apply(Item it, ItemTemplate t) {
        Kind kind = it.randomProperty == 0 || t == null || t.rolls == null ? null : t.rolls.kinds.get(it.randomProperty);
        if (kind == null) {
            return;
        }
        boolean suffix = kind.shares != null;
        it.propertySeed = suffix ? seed(t) : 0;
        for (int i = 0; i < ENCHANTS; i++) {
            int slot = suffix ? i : FIRST_PROPERTY + i;
            it.propertyEnchants[slot] = kind.enchants[i];
            it.propertyAmounts[slot] = suffix ? (int) (kind.shares[i] * (long) it.propertySeed / SHARE_OF) : 0;
        }
    }
}
