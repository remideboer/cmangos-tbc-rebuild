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

/** Cooking recipes require SPELL_FOCUS Cooking (4) nearby — CAST_RESULT 0x61. */
class SpellEngineCookingFocusTest {

    @Test
    void castWhenCharredWolfMeatWithoutFireShouldFailRequiresSpellFocus() {
        SpellEngine eng = SpellEngine.alwaysHit();
        Player p = cook(eng);
        GameMap map = new GameMap(0, 0);
        map.add(p);
        List<Integer> ops = new ArrayList<>();
        Map<Integer, byte[]> last = new HashMap<>();
        assertFalse(eng.cast(p, map, 0, CreateSecondaries.SPELL_CHARRED_WOLF_MEAT, 1,
                new WowBuffer(new byte[0]), (op, pay) -> {
                    ops.add(op);
                    last.put(op, pay);
                }));
        assertTrue(ops.contains(Opcodes.SMSG_CAST_RESULT));
        WowBuffer b = new WowBuffer(last.get(Opcodes.SMSG_CAST_RESULT));
        assertEquals(CreateSecondaries.SPELL_CHARRED_WOLF_MEAT, b.getU32());
        assertEquals(SpellEngine.SPELL_FAILED_REQUIRES_SPELL_FOCUS, b.getU8() & 0xFF);
        assertEquals(1, b.getU8() & 0xFF);
        assertEquals(CoinFromOre.SPELL_FOCUS_COOKING, b.getU32());
    }

    @Test
    void castWhenCharredWolfMeatNearCookingFireShouldSpellGo() {
        SpellEngine eng = SpellEngine.alwaysHit();
        Player p = cook(eng);
        Item meat = new Item(50L, SpellProfessionSeed.REAGENT_STRINGY_WOLF_MEAT);
        meat.bag = 0;
        meat.slot = p.firstFreeBagSlot();
        meat.count = 1;
        p.items.put(Guid.low(meat.guid), meat);
        GameMap map = new GameMap(0, 0);
        map.add(p);
        map.add(cookingFire(p.x, p.y, p.z));
        List<Integer> ops = new ArrayList<>();
        assertTrue(eng.cast(p, map, 0, CreateSecondaries.SPELL_CHARRED_WOLF_MEAT, 1,
                new WowBuffer(new byte[0]), (op, pay) -> ops.add(op)));
        assertTrue(ops.contains(Opcodes.SMSG_SPELL_GO));
        assertFalse(ops.contains(Opcodes.SMSG_CAST_RESULT));
    }

    private static Player cook(SpellEngine eng) {
        Player p = new Player();
        p.setHealth(100);
        p.guid = 1L;
        p.spells.add(CreateSecondaries.SPELL_CHARRED_WOLF_MEAT);
        p.relocate(10f, 20f, 30f, 0f);
        assertEquals(CoinFromOre.SPELL_FOCUS_COOKING,
                eng.catalog.requiresSpellFocus(CreateSecondaries.SPELL_CHARRED_WOLF_MEAT));
        return p;
    }

    private static GameObject cookingFire(float x, float y, float z) {
        GameObject go = new GameObject();
        go.guid = Guid.HIGH_GAMEOBJECT | 99L;
        go.entry = SpellProfessionSeed.GO_BASIC_CAMPFIRE;
        go.type = GameObjectUse.TYPE_SPELL_FOCUS;
        go.spellFocusId = CoinFromOre.SPELL_FOCUS_COOKING;
        go.spellFocusDist = 10;
        go.relocate(x, y, z, 0f);
        return go;
    }
}
