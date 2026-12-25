package org.tbc.world.content;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.world.entity.Item;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Item::GenerateItemRandomPropertyId and GenerateEnchSuffixFactor. */
class RandomPropertiesTest {
    private static final int HEAD = 1;
    private static final int SHIELD = 14;
    private static final int BAG = 18;
    private static final int ROBE = 20;
    private static final int GUN = 26;

    @TempDir
    Path data;

    private static ItemTemplate item(int property, int suffix, int inventoryType, int quality) {
        ItemTemplate t = new ItemTemplate();
        t.randomProperty = property;
        t.randomSuffix = suffix;
        t.inventoryType = inventoryType;
        t.quality = quality;
        t.itemLevel = 100;
        return t;
    }

    private void load(ItemTemplate... items) throws Exception {
        Files.createDirectories(data.resolve("dbc"));
        int[] fixed = {7, 0, 70, 71, 72, 0, 0};
        dbc("ItemRandomProperties.dbc", fixed);
        int[] suffix = new int[25];
        suffix[0] = 5;
        System.arraycopy(new int[] {2805, 2803, 0, 5000, 10000, 0}, 0, suffix, 19, 6);
        dbc("ItemRandomSuffix.dbc", suffix);
        dbc("RandPropPoints.dbc", new int[] {100, 61, 62, 63, 64, 65, 41, 42, 43, 44, 45, 21, 22, 23, 24, 25});
        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:;MODE=MySQL", "sa", "");
             Statement st = c.createStatement()) {
            st.execute("CREATE TABLE item_enchantment_template (entry INT, ench INT, chance FLOAT)");
            st.execute("INSERT INTO item_enchantment_template VALUES (1, 7, 30), (1, 8, 30), (2, 5, 12)");
            RandomProperties.load(c, data, List.of(items));
        }
    }

    private void dbc(String name, int[] row) throws Exception {
        ByteBuffer b = ByteBuffer.allocate(20 + row.length * 4 + 1).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x43424457).putInt(1).putInt(row.length).putInt(row.length * 4).putInt(1);
        for (int v : row) {
            b.putInt(v);
        }
        Files.write(data.resolve("dbc").resolve(name), b.array());
    }

    @Test
    void anItemRollsFromItsOwnList() throws Exception {
        ItemTemplate property = item(1, 0, HEAD, 2);
        ItemTemplate suffix = item(0, 2, HEAD, 2);
        ItemTemplate plain = item(0, 0, HEAD, 2);
        load(property, suffix, plain);
        Map<Integer, Integer> seen = new HashMap<>();
        for (int i = 0; i < 2000; i++) {
            seen.merge(RandomProperties.roll(property), 1, Integer::sum);
            assertEquals(-5, RandomProperties.roll(suffix), "chances below 100 in total still give one");
        }
        assertTrue(seen.get(7) > 850 && seen.get(0) > 850, "8 is not in the client table: " + seen);
        assertNull(plain.rolls);
        assertEquals(0, RandomProperties.roll(plain));
        assertEquals(0, RandomProperties.roll(null));
    }

    @Test
    void pointsFollowSlotAndQuality() throws Exception {
        ItemTemplate[] all = {item(0, 2, HEAD, 2), item(0, 2, ROBE, 3), item(0, 2, SHIELD, 4), item(0, 2, GUN, 2),
            item(0, 2, BAG, 2), item(0, 2, HEAD, 5), item(0, 2, HEAD, 1), item(1, 0, HEAD, 2)};
        load(all);
        int[] points = new int[all.length];
        for (int i = 0; i < all.length; i++) {
            points[i] = RandomProperties.seed(all[i]);
        }
        assertArrayEquals(new int[] {21, 41, 63, 25, 0, 0, 0, 0}, points);
        all[0].itemLevel = 99;
        assertEquals(0, RandomProperties.seed(all[0]));
    }

    @Test
    void aSuffixSharesThePointsAndAPropertyIsFixed() throws Exception {
        ItemTemplate head = item(0, 2, HEAD, 3);
        load(head);
        Item helm = new Item(1, 1);
        helm.randomProperty = -5;
        ItemVisuals.applyProto(helm, head);
        assertEquals(41, helm.propertySeed);
        assertArrayEquals(new int[] {2805, 2803, 0, 0, 0}, helm.propertyEnchants);
        assertArrayEquals(new int[] {20, 41, 0, 0, 0}, helm.propertyAmounts);
        Item other = new Item(2, 1);
        other.randomProperty = 7;
        ItemVisuals.applyProto(other, head);
        assertEquals(0, other.propertySeed);
        assertArrayEquals(new int[] {0, 0, 70, 71, 72}, other.propertyEnchants);
        assertArrayEquals(new int[5], other.propertyAmounts);
    }

    @Test
    void withoutTablesEveryItemIsPlain() throws Exception {
        ItemTemplate t = item(1, 0, HEAD, 2);
        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:;MODE=MySQL", "sa", "")) {
            RandomProperties.load(c, null, List.of(t));
        }
        assertEquals(0, RandomProperties.roll(t));
    }
}
