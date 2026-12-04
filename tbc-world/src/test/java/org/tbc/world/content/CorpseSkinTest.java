package org.tbc.world.content;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.loot.LootSlot;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A beast with nothing left to loot is skinnable before the death values packet. */
class CorpseSkinTest {
    @Test
    void markIfNothingToLootWhenSkinningLootIdShouldSetTheFlag() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.skinning.lootIdByEntry.put(113, 113);
        Creature boar = new Creature();
        boar.entry = 113;
        boar.lootable = true;
        CorpseSkin.markIfNothingToLoot(boar, mgr);
        assertFalse(boar.lootable);
        assertTrue((boar.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_SKINNABLE) != 0);
    }

    @Test
    void markIfNothingToLootWhenMeatRemainsOrNoSkinShouldStayLootable() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.skinning.lootIdByEntry.put(113, 113);
        Creature boar = new Creature();
        boar.entry = 113;
        boar.lootable = true;
        boar.lootItems.add(new LootSlot(0, Content.ITEM_REFRESHING_SPRING_WATER, 1, 0));
        CorpseSkin.markIfNothingToLoot(boar, mgr);
        assertTrue(boar.lootable);
        assertEquals(0, boar.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_SKINNABLE);
        Creature plain = new Creature();
        plain.entry = 6;
        plain.lootable = true;
        CorpseSkin.markIfNothingToLoot(plain, mgr);
        assertTrue(plain.lootable);
        CorpseSkin.markIfNothingToLoot(null, mgr);
        CorpseSkin.markIfNothingToLoot(boar, null);
    }
}
