package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreateSecondaries;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.profession.CoinFromOre;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Successful cook puts food in the bag and pushes ITEM_PUSH; reagents required. */
class SpellEngineCookingCraftTest {

    @Test
    void castWhenCharredWolfMeatNearFireShouldPutFoodInBagAndPush() {
        SpellEngine eng = SpellEngine.alwaysHit();
        Player p = cook(eng);
        give(p, SpellProfessionSeed.REAGENT_STRINGY_WOLF_MEAT, 1);
        GameMap map = new GameMap(0, 0);
        map.add(p);
        map.add(fire(p));
        Map<Integer, byte[]> last = new HashMap<>();
        List<Integer> ops = new ArrayList<>();
        assertTrue(eng.cast(p, map, 0, CreateSecondaries.SPELL_CHARRED_WOLF_MEAT, 1,
                new WowBuffer(new byte[0]), (op, pay) -> {
                    ops.add(op);
                    last.put(op, pay);
                }));
        assertTrue(ops.contains(Opcodes.SMSG_ITEM_PUSH_RESULT));
        assertTrue(p.items.values().stream()
                .anyMatch(it -> it.entry == SpellProfessionSeed.ITEM_CHARRED_WOLF_MEAT && it.count == 1));
        assertEquals(0, SpellReagents.count(p, SpellProfessionSeed.REAGENT_STRINGY_WOLF_MEAT));
        WowBuffer b = new WowBuffer(last.get(Opcodes.SMSG_ITEM_PUSH_RESULT));
        assertEquals(p.guid, b.getU64());
        b.getU32();
        b.getU32();
        b.getU32();
        b.getU8();
        b.getU32();
        assertEquals(SpellProfessionSeed.ITEM_CHARRED_WOLF_MEAT, b.getU32());
    }

    @Test
    void castWhenMissingReagentShouldFailReagentsWithoutCrafting() {
        SpellEngine eng = SpellEngine.alwaysHit();
        Player p = cook(eng);
        GameMap map = new GameMap(0, 0);
        map.add(p);
        map.add(fire(p));
        Map<Integer, byte[]> last = new HashMap<>();
        assertFalse(eng.cast(p, map, 0, CreateSecondaries.SPELL_CHARRED_WOLF_MEAT, 1,
                new WowBuffer(new byte[0]), (op, pay) -> last.put(op, pay)));
        WowBuffer b = new WowBuffer(last.get(Opcodes.SMSG_CAST_RESULT));
        assertEquals(CreateSecondaries.SPELL_CHARRED_WOLF_MEAT, b.getU32());
        assertEquals(SpellEngine.SPELL_FAILED_REAGENTS, b.getU8() & 0xFF);
        b.getU8();
        assertEquals(SpellProfessionSeed.REAGENT_STRINGY_WOLF_MEAT, b.getU32());
        assertTrue(p.items.isEmpty());
    }

    @Test
    void castWhenBagsFullShouldFailWithoutEatingReagent() {
        SpellEngine eng = SpellEngine.alwaysHit();
        Player p = cook(eng);
        give(p, SpellProfessionSeed.REAGENT_STRINGY_WOLF_MEAT, 1);
        for (int slot = Player.INVENTORY_SLOT_ITEM_START; slot < Player.INVENTORY_SLOT_ITEM_END; slot++) {
            Item filler = new Item(100L + slot, 25);
            filler.bag = 0;
            filler.slot = slot;
            filler.count = 1;
            p.items.put(Guid.low(filler.guid), filler);
        }
        GameMap map = new GameMap(0, 0);
        map.add(p);
        map.add(fire(p));
        assertFalse(eng.cast(p, map, 0, CreateSecondaries.SPELL_CHARRED_WOLF_MEAT, 1,
                new WowBuffer(new byte[0]), (op, pay) -> {}));
        assertEquals(1, SpellReagents.count(p, SpellProfessionSeed.REAGENT_STRINGY_WOLF_MEAT));
        assertFalse(p.items.values().stream()
                .anyMatch(it -> it.entry == SpellProfessionSeed.ITEM_CHARRED_WOLF_MEAT));
    }

    private static Player cook(SpellEngine eng) {
        Player p = new Player();
        p.setHealth(100);
        p.guid = 1L;
        p.spells.add(CreateSecondaries.SPELL_CHARRED_WOLF_MEAT);
        p.relocate(0f, 0f, 0f, 0f);
        return p;
    }

    private static void give(Player p, int entry, int count) {
        Item it = new Item(50L, entry);
        it.bag = 0;
        it.slot = p.firstFreeBagSlot();
        it.count = count;
        p.items.put(Guid.low(it.guid), it);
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
