package org.tbc.world.spell;

import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.junit.jupiter.api.Test;
import org.tbc.world.spell.effects.EffectTable;
import org.tbc.world.spell.effects.SummonEffects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-081 — SPELL_EFFECT_SUMMON_OBJECT_WILD (76). Summon Rusty Chest 6464 misc 19021.
 * CMaNGOS EffectSummonObjectWild: GO at caster, no object slot, no SMSG_TOTEM_CREATED.
 */
class SpellEngineSummonObjectWildTest {
    @Test
    void applySummonObjectWildWhenPlayerShouldPlaceChestWithoutSlot() {
        SpellEngine eng = new SpellEngine();
        assertTrue(EffectTable.known(SpellEngine.EFFECT_SUMMON_OBJECT_WILD));
        Player p = new Player();
        p.guid = 9;
        p.relocate(1f, 2f, 3f, 0.5f);
        SpellEngine.SpellInfo chest = new SpellEngine.SpellInfo(
                6464, SpellEngine.EFFECT_SUMMON_OBJECT_WILD, 0, 0, 0, 0, 0, 0f, 19021);
        eng.apply(p, p, chest);
        GameObject go = p.lastWildObject();
        assertNotNull(go);
        assertEquals(19021, go.entry);
        assertEquals(1f, go.x, 0.01f);
        assertEquals(2f, go.y, 0.01f);
        assertEquals(3f, go.z, 0.01f);
        assertNull(p.objectSlot(0));
        assertNull(p.objectSlot(1));
        assertEquals(0, p.lastTotemCreatedSlot());
        assertEquals(0L, p.lastTotemCreatedGuid());
    }

    @Test
    void applySummonObjectWildWhenMissingEntryShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player p = new Player();
        SpellEngine.SpellInfo none = new SpellEngine.SpellInfo(
                6464, SpellEngine.EFFECT_SUMMON_OBJECT_WILD, 0, 0, 0, 0, 0, 0f, 0);
        eng.apply(p, p, none);
        assertNull(p.lastWildObject());
        SummonEffects.summonObjectWild(null, 19021);
        SummonEffects.summonObjectWild(p, 0);
        assertNull(p.lastWildObject());
    }

    /** With a map and a template the object really stands there; nobody lays nothing. */
    @Test
    void applyWhenMapAndTemplateShouldPutTheObjectOnTheMap() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.gameObjects.put(2561, new GameObjectTemplate(2561, 5, 1, "Object", "", "", "", new int[24], 1f));
        SpellEngine eng = new SpellEngine(SpellWiring.defaults().withObjectMgr(mgr));
        eng.effectMap = new GameMap(0, 0);
        Player p = new Player();
        p.guid = 9;
        SpellEngine.SpellInfo sp = new SpellEngine.SpellInfo(6464, SpellEngine.EFFECT_SUMMON_OBJECT_WILD, 0, 0, 0, 0, 0, 0f, 2561);
        eng.apply(null, p, sp);
        assertTrue(eng.effectMap.gameObjects.isEmpty());
        eng.apply(p, p, sp);
        assertEquals(1, eng.effectMap.gameObjects.size());
        assertTrue(eng.effectMap.gameObjects.containsValue(p.lastWildObject()));
    }
}
