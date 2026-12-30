package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreateSecondaries;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.profession.CoinFromOre;
import org.tbc.world.spell.GameObjectUse;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cooking / First Aid TRADE_SKILL catalog + Basic Campfire TRANS_DOOR (GO 29784). */
class SpellEngineProfessionMenuTest {

    @Test
    void infoWhenCookingOrFirstAidShouldBeTradeSkillInstant() {
        SpellEngine eng = new SpellEngine();
        SpellInfo cook = eng.catalog.info(CreateSecondaries.SPELL_APPRENTICE_COOKING);
        assertNotNull(cook);
        assertEquals(SpellEngine.EFFECT_TRADE_SKILL, cook.effect());
        assertEquals(0, cook.castTimeMs());
        SpellInfo aid = eng.catalog.info(CreateSecondaries.SPELL_APPRENTICE_FIRST_AID);
        assertNotNull(aid);
        assertEquals(SpellEngine.EFFECT_TRADE_SKILL, aid.effect());
    }

    @Test
    void infoWhenFishingOrRidingShouldBeCatalogedDummy() {
        SpellEngine eng = new SpellEngine();
        SpellInfo fish = eng.catalog.info(CreateSecondaries.SPELL_APPRENTICE_FISHING);
        assertNotNull(fish);
        assertEquals(SpellEngine.EFFECT_DUMMY, fish.effect());
        SpellInfo ride = eng.catalog.info(CreateSecondaries.SPELL_APPRENTICE_RIDING);
        assertNotNull(ride);
        assertEquals(SpellEngine.EFFECT_DUMMY, ride.effect());
    }

    @Test
    void infoWhenStarterRecipesShouldBeCreateItem() {
        SpellEngine eng = new SpellEngine();
        assertEquals(SpellEngine.EFFECT_CREATE_ITEM,
                eng.catalog.info(CreateSecondaries.SPELL_CHARRED_WOLF_MEAT).effect());
        assertEquals(SpellProfessionSeed.ITEM_CHARRED_WOLF_MEAT,
                eng.catalog.info(CreateSecondaries.SPELL_CHARRED_WOLF_MEAT).misc());
        assertEquals(SpellProfessionSeed.ITEM_ROASTED_BOAR_MEAT,
                eng.catalog.info(CreateSecondaries.SPELL_ROASTED_BOAR_MEAT).misc());
        assertEquals(SpellProfessionSeed.ITEM_HERB_BAKED_EGG,
                eng.catalog.info(CreateSecondaries.SPELL_HERB_BAKED_EGG).misc());
        assertEquals(SpellProfessionSeed.ITEM_LINEN_BANDAGE,
                eng.catalog.info(CreateSecondaries.SPELL_LINEN_BANDAGE).misc());
    }

    @Test
    void applyCampfireWhenKnownShouldTransmitBasicCampfireGo() {
        SpellEngine eng = new SpellEngine();
        SpellInfo camp = eng.catalog.info(CreateSecondaries.SPELL_BASIC_CAMPFIRE);
        assertNotNull(camp);
        assertEquals(SpellEngine.EFFECT_TRANS_DOOR, camp.effect());
        assertEquals(SpellProfessionSeed.GO_BASIC_CAMPFIRE, camp.misc());
        assertEquals(SpellProfessionSeed.CAMPFIRE_CAST_MS, camp.castTimeMs());
        Player p = new Player();
        p.setHealth(100);
        p.guid = 1L;
        p.relocate(10f, 20f, 30f, 0f);
        assertEquals(0, eng.apply(p, p, camp));
        GameObject go = p.lastTransmittedObject();
        assertNotNull(go);
        assertEquals(SpellProfessionSeed.GO_BASIC_CAMPFIRE, go.entry);
        assertEquals(SpellTransmitted.CAMPFIRE_DISPLAY_ID, go.displayId);
        assertEquals(30f, go.z, 0.001f);
        assertEquals(10f + SpellTransmitted.PLACE_AHEAD_YARDS, go.x, 0.001f);
        assertEquals(20f, go.y, 0.001f);
    }

    /** Basic Campfire must land on the map as SPELL_FOCUS cooking fire — no flint/tinder needed. */
    @Test
    void castCampfireWhenFinishedShouldPlaceCookingFocusOnMapWithoutReagents() {
        SpellEngine eng = SpellEngine.alwaysHit();
        eng.catalog.putTemplate(CreateSecondaries.SPELL_BASIC_CAMPFIRE, SpellEngine.EFFECT_TRANS_DOOR,
                0, 0, 0, 0, 0, 0f,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, SpellProfessionSeed.GO_BASIC_CAMPFIRE, 0, 0);
        Player p = new Player();
        p.setHealth(100);
        p.guid = 1L;
        p.spells.add(CreateSecondaries.SPELL_BASIC_CAMPFIRE);
        p.relocate(10f, 20f, 30f, 0f);
        assertTrue(p.items.isEmpty());
        GameMap map = new GameMap(0, 0);
        map.add(p);
        assertTrue(eng.cast(p, map, 0, CreateSecondaries.SPELL_BASIC_CAMPFIRE, 1,
                new WowBuffer(new byte[0]), (op, payload) -> {}));
        GameObject go = p.lastTransmittedObject();
        assertNotNull(go);
        assertEquals(SpellProfessionSeed.GO_BASIC_CAMPFIRE, go.entry);
        assertEquals(GameObjectUse.TYPE_SPELL_FOCUS, go.type);
        assertEquals(SpellTransmitted.CAMPFIRE_DISPLAY_ID, go.displayId);
        assertEquals(CoinFromOre.SPELL_FOCUS_COOKING, go.spellFocusId);
        assertEquals(10, go.spellFocusDist);
        assertEquals(10f + SpellTransmitted.PLACE_AHEAD_YARDS, go.x, 0.001f);
        assertEquals(20f, go.y, 0.001f);
        assertTrue(map.gameObjects.containsKey(go.guid));
        assertFalse(p.items.values().stream().anyMatch(it -> it.entry == 4470 || it.entry == 4471));
    }
}
