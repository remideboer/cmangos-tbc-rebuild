package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreateSecondaries;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.profession.CoinFromOre;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Multi-craft: each finish yields food; guids must not overwrite; stackables merge.
 */
class SpellEngineCookingMultiCraftTest {

    @Test
    void castWhenFiveCooksShouldYieldFiveFoodNotOverwrite() {
        ObjectMgr mgr = new ObjectMgr();
        ensureCookFood(mgr);
        AtomicLong next = new AtomicLong(1_000);
        SpellEngine eng = SpellEngine.alwaysHit(SpellWiring.defaults()
                .withObjectMgr(mgr)
                .withNextItemGuid(next::getAndIncrement));
        Player p = cook();
        GameMap map = new GameMap(0, 0);
        map.add(p);
        map.add(fire(p));
        for (int i = 0; i < 5; i++) {
            giveReagent(p, 10L + i);
            assertTrue(eng.cast(p, map, 0, CreateSecondaries.SPELL_CHARRED_WOLF_MEAT, 1,
                    new WowBuffer(new byte[0]), (op, pay) -> {}));
        }
        int food = 0;
        for (Item it : p.items.values()) {
            if (it.entry == SpellProfessionSeed.ITEM_CHARRED_WOLF_MEAT) {
                food += it.count;
            }
        }
        assertEquals(5, food, "five crafts must leave five food (no guid overwrite)");
        assertEquals(0, SpellReagents.count(p, SpellProfessionSeed.REAGENT_STRINGY_WOLF_MEAT));
    }

    @Test
    void castWhenCookStackableShouldMergeIntoExistingStack() {
        ObjectMgr mgr = new ObjectMgr();
        ensureCookFood(mgr);
        AtomicLong next = new AtomicLong(2_000);
        SpellEngine eng = SpellEngine.alwaysHit(SpellWiring.defaults()
                .withObjectMgr(mgr)
                .withNextItemGuid(next::getAndIncrement));
        Player p = cook();
        Item existing = new Item(50L, SpellProfessionSeed.ITEM_CHARRED_WOLF_MEAT);
        existing.bag = 0;
        existing.slot = p.firstFreeBagSlot();
        existing.count = 2;
        p.items.put(Guid.low(existing.guid), existing);
        p.setGuid(UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + existing.slot * 2,
                Guid.HIGH_ITEM | (Guid.low(existing.guid) & 0xFFFFFFFFL));
        GameMap map = new GameMap(0, 0);
        map.add(p);
        map.add(fire(p));
        giveReagent(p, 60L);
        List<Integer> ops = new ArrayList<>();
        assertTrue(eng.cast(p, map, 0, CreateSecondaries.SPELL_CHARRED_WOLF_MEAT, 1,
                new WowBuffer(new byte[0]), (op, pay) -> ops.add(op)));
        assertEquals(3, existing.count);
        assertEquals(1, p.items.values().stream()
                .filter(it -> it.entry == SpellProfessionSeed.ITEM_CHARRED_WOLF_MEAT).count());
        assertTrue(ops.contains(Opcodes.SMSG_ITEM_PUSH_RESULT));
    }

    private static void ensureCookFood(ObjectMgr mgr) {
        ItemTemplate t = new ItemTemplate();
        t.entry = SpellProfessionSeed.ITEM_CHARRED_WOLF_MEAT;
        t.name = "Charred Wolf Meat";
        t.stackable = 20;
        mgr.items.put(t.entry, t);
    }

    private static Player cook() {
        Player p = new Player();
        p.setHealth(100);
        p.guid = 1L;
        p.spells.add(CreateSecondaries.SPELL_CHARRED_WOLF_MEAT);
        p.relocate(0f, 0f, 0f, 0f);
        return p;
    }

    private static void giveReagent(Player p, long lowGuid) {
        Item it = new Item(lowGuid, SpellProfessionSeed.REAGENT_STRINGY_WOLF_MEAT);
        it.bag = 0;
        it.slot = p.firstFreeBagSlot();
        it.count = 1;
        p.items.put(Guid.low(it.guid), it);
        p.setGuid(UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + it.slot * 2, Guid.HIGH_ITEM | (lowGuid & 0xFFFFFFFFL));
    }

    private static GameObject fire(Player p) {
        GameObject go = new GameObject();
        go.guid = Guid.HIGH_GAMEOBJECT | 77L;
        go.type = GameObjectUse.TYPE_SPELL_FOCUS;
        go.spellFocusId = CoinFromOre.SPELL_FOCUS_COOKING;
        go.spellFocusDist = 10;
        go.relocate(p.x, p.y, p.z, 0f);
        return go;
    }
}
