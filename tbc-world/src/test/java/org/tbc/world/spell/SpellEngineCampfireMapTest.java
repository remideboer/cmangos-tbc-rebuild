package org.tbc.world.spell;

import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.profession.CoinFromOre;
import org.junit.jupiter.api.Test;
import org.tbc.world.spell.effects.SummonEffects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TRANS_DOOR Basic Campfire lands on the map as cooking SPELL_FOCUS (plan cycle 1). */
class SpellEngineCampfireMapTest {

    @Test
    void transmittedWhenBasicCampfireAndMapShouldAddCookingFocus() {
        SpellEngine eng = new SpellEngine();
        eng.effectMap = new GameMap(0, 0);
        Player p = new Player();
        p.guid = 3L;
        p.relocate(1f, 2f, 3f, 0f);
        SummonEffects.transmitted(eng, p, SpellProfessionSeed.GO_BASIC_CAMPFIRE);
        GameObject go = p.lastTransmittedObject();
        assertNotNull(go);
        assertEquals(GameObjectUse.TYPE_SPELL_FOCUS, go.type);
        assertEquals(SpellTransmitted.CAMPFIRE_DISPLAY_ID, go.displayId);
        assertEquals(CoinFromOre.SPELL_FOCUS_COOKING, go.spellFocusId);
        assertEquals(10, go.spellFocusDist);
        assertEquals(1f + SpellTransmitted.PLACE_AHEAD_YARDS, go.x, 0.001f);
        assertEquals(2f, go.y, 0.001f);
        assertTrue(eng.effectMap.gameObjects.containsKey(go.guid));
    }

    @Test
    void transmittedWhenObjectMgrTemplateShouldCopyFocusFields() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.gameObjects.put(SpellProfessionSeed.GO_BASIC_CAMPFIRE, new GameObjectTemplate(
                SpellProfessionSeed.GO_BASIC_CAMPFIRE, GameObjectUse.TYPE_SPELL_FOCUS, 192,
                "Basic Campfire", "", "", "",
                new int[]{CoinFromOre.SPELL_FOCUS_COOKING, 12}, 1.5f));
        SpellEngine eng = new SpellEngine(SpellWiring.defaults().withObjectMgr(mgr));
        Player p = new Player();
        p.guid = 4L;
        SummonEffects.transmitted(eng, p, SpellProfessionSeed.GO_BASIC_CAMPFIRE);
        GameObject go = p.lastTransmittedObject();
        assertEquals(GameObjectUse.TYPE_SPELL_FOCUS, go.type);
        assertEquals(192, go.displayId);
        assertEquals(CoinFromOre.SPELL_FOCUS_COOKING, go.spellFocusId);
        assertEquals(12, go.spellFocusDist);
        assertEquals(1.5f, go.size, 0.001f);
    }

    @Test
    void transmittedWhenTemplateNotSpellFocusShouldSkipFocusFields() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.gameObjects.put(181102, new GameObjectTemplate(
                181102, 6, 1, "Lightwell", "", "", "", new int[]{0, 0}, 0f));
        SpellEngine eng = new SpellEngine(SpellWiring.defaults().withObjectMgr(mgr));
        Player p = new Player();
        p.guid = 5L;
        SummonEffects.transmitted(eng, p, 181102);
        GameObject go = p.lastTransmittedObject();
        assertEquals(6, go.type);
        assertEquals(0, go.spellFocusId);
        assertEquals(1f, go.size, 0.001f);
    }

    @Test
    void transmittedWhenUnknownEntryWithoutMapShouldOnlyRememberObject() {
        SpellEngine eng = new SpellEngine();
        Player p = new Player();
        p.guid = 6L;
        SummonEffects.transmitted(eng, p, 999001);
        GameObject go = p.lastTransmittedObject();
        assertNotNull(go);
        assertEquals(999001, go.entry);
        assertEquals(0, go.type);
        assertFalse(eng.effectMap != null && eng.effectMap.gameObjects.containsKey(go.guid));
    }

    @Test
    void transmittedWhenTemplateFocusButShortDataShouldNotReadFocus() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.gameObjects.put(1001, new GameObjectTemplate(
                1001, GameObjectUse.TYPE_SPELL_FOCUS, 1, "Short", "", "", "", new int[]{4}, 1f));
        SpellEngine eng = new SpellEngine(SpellWiring.defaults().withObjectMgr(mgr));
        Player p = new Player();
        p.guid = 7L;
        SummonEffects.transmitted(eng, p, 1001);
        assertEquals(0, p.lastTransmittedObject().spellFocusId);
    }
}
