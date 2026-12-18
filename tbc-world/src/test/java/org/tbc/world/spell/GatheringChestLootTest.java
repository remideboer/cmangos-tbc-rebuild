package org.tbc.world.spell;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.world.World;

/** A quest chest offers its quest-only item only while the log still needs it. */
class GatheringChestLootTest {
    private static final int LOOT = 17809;
    private static final int SOIL = 20771;
    private static final int QUEST = 8487;

    @Test
    void openChestWhenQuestNeedsTheItemShouldOfferIt() {
        World world = chestWorld();
        Player p = hunterOnQuest();
        GameObject go = soil();
        byte[] loot = Gathering.openChest(world, p, go);
        assertEquals(go.guid, p.lootGuid);
        assertEquals(SOIL, firstItem(loot));
        assertTrue(go.spawned);
    }

    @Test
    void openChestWhenQuestIsAbsentShouldStayEmpty() {
        World world = chestWorld();
        Player p = new Player();
        GameObject go = soil();
        byte[] loot = Gathering.openChest(world, p, go);
        assertEquals(0, itemCount(loot));
        assertTrue(go.spawned);
    }

    private static World chestWorld() {
        World world = World.inMemory();
        world.objectMgr.gameObjectLoot.put(LOOT, List.of(new LootRow(SOIL, 100f, 1, 1, true)));
        world.objectMgr.quests.put(QUEST, new QuestTemplate(
                QUEST, "Corrupted Soil", 1, 0, 0, "", "", 0, 0, SOIL, 8));
        return world;
    }

    private static Player hunterOnQuest() {
        Player p = new Player();
        p.questLogId[0] = QUEST;
        return p;
    }

    private static GameObject soil() {
        GameObject go = new GameObject();
        go.guid = 180921L;
        go.entry = 180921;
        go.type = GameObjectUse.TYPE_CHEST;
        go.lootId = LOOT;
        return go;
    }

    private static int firstItem(byte[] loot) {
        WowBuffer b = new WowBuffer(loot);
        b.getU64();
        b.getU8();
        b.getU32();
        assertEquals(1, b.getU8());
        b.getU8();
        return b.getU32();
    }

    private static int itemCount(byte[] loot) {
        WowBuffer b = new WowBuffer(loot);
        b.getU64();
        b.getU8();
        b.getU32();
        return b.getU8();
    }
}
