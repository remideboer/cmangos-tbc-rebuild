package org.tbc.world.spell;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.tbc.world.content.LootRow;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.loot.LootSlot;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.World;

import java.util.List;

/** What a chest or a vein does between two openings (Loot::Release, GameObject::Update). */
class ChestLifeTest {
    private static final int LOOT = 1731;
    private final World world = World.inMemory();
    private final Player player = new Player();
    private final GameObject chest = new GameObject();

    ChestLifeTest() {
        chest.guid = 1731L;
        chest.type = GameObjectUse.TYPE_CHEST;
        chest.lootId = LOOT;
        chest.consumable = true;
        chest.respawnDelayMs = 3_600_000;
        world.objectMgr.gameObjectLoot.put(LOOT, List.of(new LootRow(2770, 0f, 1, 9, false, 1),
                new LootRow(774, 0f, 1, 9, false, 1), new LootRow(818, 0f, 1, 9, false, 1)));
    }

    private List<LootSlot> open() {
        Gathering.openChest(world, player, chest);
        return List.copyOf(chest.lootItems);
    }

    private byte[] emptyAndClose() {
        chest.lootItems.clear();
        return Gathering.release(world, chest);
    }

    @Test
    void whatWasLeftBehindIsStillThereAndIsNotRolledAgain() {
        List<LootSlot> first = open();
        for (int i = 0; i < 20; i++) {
            assertNull(Gathering.release(world, chest));
            assertTrue(Gathering.canOpen(world, player, chest));
            assertEquals(first, open());
        }
        assertEquals(8, emptyAndClose().length, "the empty chest leaves the screen");
        assertFalse(chest.spawned);
    }

    @Test
    void anOpenedChestGoesAfterFiveMinutesEvenWithLootInIt() {
        GameMap map = world.map(0, 0);
        map.add(chest);
        open();
        Gathering.release(world, chest);
        world.advanceMs(299_000);
        Gathering.release(world, chest);
        Gathering.tickRespawn(world, map);
        assertTrue(chest.spawned);
        world.advanceMs(2_000);
        Gathering.tickRespawn(world, map);
        assertFalse(chest.spawned);
        assertTrue(chest.lootItems.isEmpty());
    }

    @Test
    void aVeinCanBeMinedTwoToFourTimes() {
        chest.minOpens = 2;
        chest.maxOpens = 4;
        int[] times = new int[5];
        for (int vein = 0; vein < 300; vein++) {
            chest.spawned = true;
            int taps = 0;
            do {
                assertEquals(1, open().size());
                taps++;
            } while (emptyAndClose() == null);
            times[taps]++;
        }
        assertEquals(0, times[1]);
        assertTrue(times[2] > 0 && times[3] > 0 && times[4] > 0);
        assertEquals(300, times[2] + times[3] + times[4]);
    }

    @Test
    void aChestThatStaysIsEmptyUntilItRestocks() {
        chest.consumable = false;
        chest.restockMs = 60_000;
        open();
        assertNull(emptyAndClose());
        assertTrue(chest.spawned);
        assertFalse(Gathering.canOpen(world, player, chest));
        world.advanceMs(60_000);
        assertTrue(Gathering.canOpen(world, player, chest));
        assertEquals(1, open().size());
    }

    @Test
    void closingAWindowThatWasNeverOpenChangesNothing() {
        assertNull(Gathering.release(world, chest));
        assertTrue(chest.spawned);
    }
}
