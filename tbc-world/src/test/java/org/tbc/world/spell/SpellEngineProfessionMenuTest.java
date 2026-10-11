package org.tbc.world.spell;

import org.tbc.world.content.CreateSecondaries;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cooking / First Aid TRADE_SKILL catalog + Basic Campfire TRANS_DOOR (GO 29784). */
class SpellEngineProfessionMenuTest {

    @Test
    void infoWhenCookingOrFirstAidShouldBeTradeSkillInstant() {
        SpellEngine eng = new SpellEngine();
        SpellEngine.SpellInfo cook = eng.info(CreateSecondaries.SPELL_APPRENTICE_COOKING);
        assertNotNull(cook);
        assertEquals(SpellEngine.EFFECT_TRADE_SKILL, cook.effect());
        assertEquals(0, cook.castTimeMs());
        SpellEngine.SpellInfo aid = eng.info(CreateSecondaries.SPELL_APPRENTICE_FIRST_AID);
        assertNotNull(aid);
        assertEquals(SpellEngine.EFFECT_TRADE_SKILL, aid.effect());
    }

    @Test
    void infoWhenFishingOrRidingShouldBeCatalogedDummy() {
        SpellEngine eng = new SpellEngine();
        SpellEngine.SpellInfo fish = eng.info(CreateSecondaries.SPELL_APPRENTICE_FISHING);
        assertNotNull(fish);
        assertEquals(SpellEngine.EFFECT_DUMMY, fish.effect());
        SpellEngine.SpellInfo ride = eng.info(CreateSecondaries.SPELL_APPRENTICE_RIDING);
        assertNotNull(ride);
        assertEquals(SpellEngine.EFFECT_DUMMY, ride.effect());
    }

    @Test
    void infoWhenStarterRecipesShouldBeCreateItem() {
        SpellEngine eng = new SpellEngine();
        assertEquals(SpellEngine.EFFECT_CREATE_ITEM,
                eng.info(CreateSecondaries.SPELL_CHARRED_WOLF_MEAT).effect());
        assertEquals(SpellProfessionSeed.ITEM_CHARRED_WOLF_MEAT,
                eng.info(CreateSecondaries.SPELL_CHARRED_WOLF_MEAT).misc());
        assertEquals(SpellProfessionSeed.ITEM_ROASTED_BOAR_MEAT,
                eng.info(CreateSecondaries.SPELL_ROASTED_BOAR_MEAT).misc());
        assertEquals(SpellProfessionSeed.ITEM_HERB_BAKED_EGG,
                eng.info(CreateSecondaries.SPELL_HERB_BAKED_EGG).misc());
        assertEquals(SpellProfessionSeed.ITEM_LINEN_BANDAGE,
                eng.info(CreateSecondaries.SPELL_LINEN_BANDAGE).misc());
    }

    @Test
    void applyCampfireWhenKnownShouldTransmitBasicCampfireGo() {
        SpellEngine eng = new SpellEngine();
        SpellEngine.SpellInfo camp = eng.info(CreateSecondaries.SPELL_BASIC_CAMPFIRE);
        assertNotNull(camp);
        assertEquals(SpellEngine.EFFECT_TRANS_DOOR, camp.effect());
        assertEquals(SpellProfessionSeed.GO_BASIC_CAMPFIRE, camp.misc());
        assertEquals(SpellProfessionSeed.CAMPFIRE_CAST_MS, camp.castTimeMs());
        Player p = new Player();
        p.guid = 1L;
        p.relocate(10f, 20f, 30f, 0f);
        assertEquals(0, eng.apply(p, p, camp));
        GameObject go = p.lastTransmittedObject();
        assertNotNull(go);
        assertEquals(SpellProfessionSeed.GO_BASIC_CAMPFIRE, go.entry);
        assertTrue(go.x == 10f && go.y == 20f && go.z == 30f);
    }
}
