package org.tbc.world.content;

import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ObjectMgrItemVisualsTest {
    @Test
    void fillItemVisualsWhenPlayerMissingShouldNoOp() {
        new ObjectMgr().fillItemVisuals(null);
    }

    @Test
    void fillItemVisualsWhenTemplateMissingShouldLeaveTheItem() {
        ObjectMgr mgr = new ObjectMgr();
        Player p = new Player();
        Item it = new Item(1, 99);
        it.displayId = 7;
        it.durability = 3;
        p.items.put(1, it);
        mgr.fillItemVisuals(p);
        assertEquals(7, it.displayId);
        assertEquals(3, it.durability);
    }

    @Test
    void fillItemVisualsWhenDisplayMatchesEntryShouldClearDisplayAndFillEmptyDurability() {
        ObjectMgr mgr = new ObjectMgr();
        ItemTemplate t = new ItemTemplate();
        t.entry = 25;
        t.displayId = 25;
        t.quality = 2;
        t.maxDurability = 40;
        mgr.items.put(25, t);
        Player p = new Player();
        Item it = new Item(1, 25);
        it.durability = 0;
        p.items.put(1, it);
        Item plain = new Item(2, 26);
        ItemTemplate plainTemplate = new ItemTemplate();
        plainTemplate.displayId = 0;
        plainTemplate.maxDurability = 5;
        mgr.items.put(26, plainTemplate);
        p.items.put(2, plain);
        mgr.fillItemVisuals(p);
        assertEquals(0, it.displayId);
        assertEquals(2, it.quality);
        assertEquals(40, it.durability);
        assertEquals(0, plain.displayId);
        assertEquals(5, plain.durability);
    }

    @Test
    void fillItemVisualsWhenDurabilityAlreadySetShouldKeepIt() {
        ObjectMgr mgr = new ObjectMgr();
        ItemTemplate t = new ItemTemplate();
        t.entry = 25;
        t.displayId = 1542;
        t.maxDurability = 40;
        mgr.items.put(25, t);
        Player p = new Player();
        Item it = new Item(1, 25);
        it.durability = 12;
        p.items.put(1, it);
        mgr.fillItemVisuals(p);
        assertEquals(1542, it.displayId);
        assertEquals(12, it.durability);
    }
}
