package org.tbc.world.content;

import org.junit.jupiter.api.Test;
import org.tbc.world.spell.SpellEngine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class ObjectMgrUsableItemSpellsTest {
    @Test
    void mergeUsableItemSpellsWhenEntryMissingShouldStoreTheSeed() {
        ObjectMgr mgr = new ObjectMgr();
        ItemTemplate seed = ItemSeed.hearthstone();
        mgr.mergeUsableItemSpells(seed);
        assertSame(seed, mgr.items.get(seed.entry));
    }

    @Test
    void mergeUsableItemSpellsWhenEntryExistsShouldCopyOnlyNonZeroSpellSlots() {
        ObjectMgr mgr = new ObjectMgr();
        ItemTemplate existing = new ItemTemplate();
        existing.entry = Content.ITEM_HEARTHSTONE;
        existing.spellId[0] = 1;
        existing.spellTrigger[0] = 9;
        existing.spellCharges[0] = 4;
        existing.spellId[1] = 77;
        mgr.items.put(existing.entry, existing);

        ItemTemplate seed = ItemSeed.hearthstone();
        seed.spellId[1] = 0;
        seed.spellTrigger[0] = 2;
        seed.spellCharges[0] = -1;
        mgr.mergeUsableItemSpells(seed);

        assertSame(existing, mgr.items.get(existing.entry));
        assertEquals(SpellEngine.HEARTHSTONE, existing.spellId[0]);
        assertEquals(2, existing.spellTrigger[0]);
        assertEquals(-1, existing.spellCharges[0]);
        assertEquals(77, existing.spellId[1]);
    }
}
