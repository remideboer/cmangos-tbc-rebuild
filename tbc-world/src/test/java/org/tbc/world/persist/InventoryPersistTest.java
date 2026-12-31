package org.tbc.world.persist;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;

/** What an item keeps, and what happens when items change places. */
class InventoryPersistTest {

    @Test
    void writeThenLoadShouldRestoreBagSlotCountAndDurability() throws Exception {
        try (DbPool db = GameDb.h2("items"); Connection c = db.get()) {
            GameDb.character(db, 11, 1, "Owner");
            Player p = new Player();
            p.guid = 11;
            Item it = new Item(501, 2362);
            it.bag = 0;
            it.slot = 23;
            it.count = 3;
            it.durability = 17;
            it.charges[0] = -4;
            it.charges[1] = -1;
            it.soulbound = true;
            it.enchant = 1900;
            it.tempEnchant = 323;
            it.tempEnchantUntilMs = System.currentTimeMillis() + 600_000;
            it.gems[0] = 2829;
            it.gems[2] = 2725;
            it.socketBonus = 2927;
            it.randomProperty = -36;
            p.items.put(501, it);

            InventoryPersist.write(c, p, new SavedRows());
            Player loaded = new Player();
            loaded.guid = 11;
            InventoryPersist.load(c, loaded);

            Item back = loaded.items.get(501);
            assertEquals(2362, back.entry);
            assertEquals(23, back.slot);
            assertEquals(3, back.count);
            assertEquals(17, back.durability);
            assertEquals(-4, back.charges[0], "a half-used Fel Salve");
            assertEquals(-1, back.charges[1]);
            assertTrue(back.soulbound);
            assertEquals(1900, back.enchant);
            assertArrayEquals(new int[] {2829, 0, 2725}, back.gems);
            assertEquals(2927, back.socketBonus);
            assertEquals(-36, back.randomProperty);
            assertEquals(323, back.tempEnchant);
            assertEquals(600_000, back.tempEnchantMs, 5_000, "the poison goes on where it stopped");
            assertTrue(back.tempEnchantUntilMs > System.currentTimeMillis() + 590_000);
            assertEquals(11, back.ownerGuid);
        }
    }
}
