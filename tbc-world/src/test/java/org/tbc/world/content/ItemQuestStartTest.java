package org.tbc.world.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.Companion;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;

/** Tainted Arcane Sliver (20483) starts quest 8338 and is unique (maxcount 1). */
class ItemQuestStartTest {
    private static final int SLIVER = 20483;
    private static final int QUEST = 8338;

    @Test
    void queryWhenSliverIsInTheBagShouldOfferItsQuest() {
        ObjectMgr mgr = new ObjectMgr();
        ItemTemplate proto = sliver();
        mgr.items.put(SLIVER, proto);
        mgr.quests.put(QUEST, new QuestTemplate(QUEST, "Aiding the Outrunners", 1, 0));
        Player p = new Player();
        p.guid = 1;
        Item it = new Item(7, SLIVER);
        it.bag = 0;
        it.slot = 23;
        it.count = 1;
        p.items.put(7, it);
        Content content = new Content(mgr);
        WowBuffer in = new WowBuffer(16);
        in.putU64(UpdateBuilder.itemGuid(it));
        in.putU32(QUEST);
        java.util.Map<Integer, byte[]> sent = new java.util.HashMap<>();
        GameMap map = new GameMap(0, 0);
        content.queryQuest(p, map, in, sent::put);
        assertTrue(sent.containsKey(Opcodes.SMSG_QUESTGIVER_QUEST_DETAILS));

        sent.clear();
        WowBuffer raw = new WowBuffer(16);
        raw.putU64(it.guid);
        raw.putU32(QUEST);
        content.queryQuest(p, map, raw, sent::put);
        assertTrue(sent.containsKey(Opcodes.SMSG_QUESTGIVER_QUEST_DETAILS));

        sent.clear();
        WowBuffer other = new WowBuffer(16);
        other.putU64(UpdateBuilder.itemGuid(it));
        other.putU32(1);
        content.queryQuest(p, map, other, sent::put);
        assertTrue(sent.isEmpty());

        p.items.put(99, null);
        Item unknown = new Item(8, 1);
        p.items.put(8, unknown);
        WowBuffer missingProto = new WowBuffer(16);
        missingProto.putU64(unknown.guid);
        missingProto.putU32(QUEST);
        content.queryQuest(p, map, missingProto, sent::put);
        assertTrue(sent.isEmpty());

        WowBuffer absent = new WowBuffer(16);
        absent.putU64(999);
        absent.putU32(QUEST);
        content.queryQuest(p, map, absent, sent::put);
        assertTrue(sent.isEmpty());

        WowBuffer reward = new WowBuffer(16);
        reward.putU64(UpdateBuilder.itemGuid(it));
        reward.putU32(QUEST);
        content.requestReward(p, map, reward, sent::put);
        assertTrue(sent.isEmpty());
    }

    @Test
    void storeWhenUniqueSliverIsAlreadyCarriedShouldRefuseAnother() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.items.put(SLIVER, sliver());
        Player p = new Player();
        p.guid = 1;
        AtomicLong next = new AtomicLong(10);
        List<StoredItem> first = mgr.storeNewItem(p, SLIVER, 1, next::getAndIncrement);
        assertEquals(1, first.size());
        List<StoredItem> second = mgr.storeNewItem(p, SLIVER, 1, next::getAndIncrement);
        assertTrue(second.isEmpty());
        assertEquals(1, p.items.size());

        Player owner = new Player();
        owner.guid = 2;
        Player mate = new Player();
        mate.guid = 3;
        Item held = new Item(40, SLIVER);
        held.count = 1;
        mate.items.put(40, held);
        owner.companions[0] = new Companion(3, mate, null);
        assertTrue(mgr.storeNewItem(owner, SLIVER, 1, next::getAndIncrement).isEmpty());
    }

    private static ItemTemplate sliver() {
        ItemTemplate t = new ItemTemplate();
        t.entry = SLIVER;
        t.name = "Tainted Arcane Sliver";
        t.startQuest = QUEST;
        t.maxCount = 1;
        t.stackable = 1;
        return t;
    }
}
