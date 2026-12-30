package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.DbcFile;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-223: the client tables of gems, meta gems and sets. */
class GearTablesTest {
    private static final int RED = 2;
    private static final int MORE_BLUE_THAN_RED = 40;
    private static final int TWO_RED_LESS_YELLOW = 41;

    @Test
    void aMetaGemReadsItsDemandsFromTheTable() throws IOException {
        Gems gems = new Gems();
        gems.read(enchants(new int[] {100, 500, 0}, new int[] {101, 501, 0}, new int[] {102, 502, MORE_BLUE_THAN_RED},
                new int[] {103, 503, TWO_RED_LESS_YELLOW}, new int[] {104, 0, 0}),
                dbc(5, new int[] {1, 100, 0, 0, RED}, new int[] {2, 101, 0, 0, 8}),
                DbcFile.read(conditions()));
        Map<Integer, ItemTemplate> items = Map.of(500, gem(1), 501, gem(2), 502, gem(0));
        assertEquals(new Gems.Gem(100, RED), gems.of(items.get(500)));
        assertNull(gems.of(items.get(502)));
        assertNull(gems.of(null));

        Player p = new Player();
        Item chest = new Item(1, 1);
        chest.slot = 4;
        p.items.put(1, chest);
        chest.gems[0] = 100;
        chest.gems[1] = 101;
        assertTrue(gems.active(p, 100, items::get), "an ordinary gem asks nothing");
        assertFalse(gems.active(p, 102, items::get), "as many blue as red");
        chest.gems[2] = 101;
        assertTrue(gems.active(p, 102, items::get));
        assertFalse(gems.active(p, 103, items::get));
        chest.gems[1] = 100;
        chest.gems[2] = 104;
        assertTrue(gems.active(p, 103, items::get), "two red, fewer than one yellow");
    }

    @Test
    void aSetReadsItsBonusesAndItsSkill() throws IOException {
        int[] row = new int[53];
        row[0] = 7;
        row[35] = 900;
        row[43] = 4;
        row[37] = 901;
        row[45] = 2;
        int[] craft = row.clone();
        craft[0] = 8;
        craft[51] = 164;
        craft[52] = 300;
        ItemSets sets = new ItemSets();
        sets.read(dbc(53, row, craft));
        Player p = new Player();
        assertEquals(List.of(), sets.spells(p, 7, 1));
        assertEquals(List.of(901), sets.spells(p, 7, 3));
        assertEquals(List.of(900, 901), sets.spells(p, 7, 4));
        assertEquals(List.of(), sets.spells(p, 8, 4));
        p.skills.setSkill(0, 164, 300, 375);
        assertEquals(List.of(900, 901), sets.spells(p, 8, 4));
        assertEquals(List.of(), sets.spells(p, 9, 4));
    }

    @Test
    void aMissingOrBrokenTableLeavesGearWithoutBonuses(@TempDir Path dir) throws IOException {
        Gems gems = new Gems();
        ItemSets sets = new ItemSets();
        gems.load(null);
        sets.load(null);
        gems.load(dir);
        sets.load(dir);
        Path dbc = Files.createDirectory(dir.resolve("dbc"));
        for (String name : List.of("SpellItemEnchantment", "GemProperties", "SpellItemEnchantmentCondition", "ItemSet")) {
            Files.writeString(dbc.resolve(name + ".dbc"), "no table");
        }
        gems.load(dir);
        sets.load(dir);
        assertNull(gems.of(gem(1)));
        assertEquals(List.of(), sets.spells(new Player(), 7, 8));
    }

    private static ItemTemplate gem(int property) {
        ItemTemplate t = new ItemTemplate();
        t.gemProperties = property;
        return t;
    }

    /** Id, gem item and condition per row. */
    private static DbcFile enchants(int[]... rows) throws IOException {
        int[][] all = new int[rows.length][34];
        for (int i = 0; i < rows.length; i++) {
            all[i][0] = rows[i][0];
            all[i][32] = rows[i][1];
            all[i][33] = rows[i][2];
        }
        return dbc(34, all);
    }

    private static DbcFile dbc(int columns, int[]... rows) throws IOException {
        ByteBuffer b = header(rows.length, columns, columns * 4);
        for (int[] row : rows) {
            for (int v : row) {
                b.putInt(v);
            }
        }
        return DbcFile.read(b.array());
    }

    /** Five colors, five unused numbers, five comparators, five other colors, five numbers, five unused bytes. */
    private static byte[] conditions() {
        ByteBuffer b = header(2, 31, 64);
        b.putInt(MORE_BLUE_THAN_RED).put(new byte[] {4, 0, 0, 0, 0}).put(new byte[20])
                .put(new byte[] {3, 0, 0, 0, 0}).put(new byte[] {2, 0, 0, 0, 0}).put(new byte[20]).put(new byte[5]);
        b.putInt(TWO_RED_LESS_YELLOW).put(new byte[] {2, 3, 1, 0, 0}).put(new byte[20])
                .put(new byte[] {5, 2, 9, 0, 0}).put(new byte[5]).putInt(2).putInt(1).put(new byte[12]).put(new byte[5]);
        return b.array();
    }

    private static ByteBuffer header(int rows, int columns, int size) {
        return ByteBuffer.allocate(20 + rows * size + 1).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(0x43424457).putInt(rows).putInt(columns).putInt(size).putInt(1);
    }
}
