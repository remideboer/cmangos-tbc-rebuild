package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;
import org.tbc.world.spell.effects.PetEffects;
import org.tbc.world.spell.effects.SummonEffects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Summon bodies land on the bound effect map with owner GUID fields. */
class SpellEnginePetBodyTest {
    @Test
    void summonWhenEffectMapBoundShouldPlaceGuardianWithCreatedBy() {
        SpellEngine eng = new SpellEngine();
        GameMap map = new GameMap(0, 0);
        eng.bindEffectMap(map);
        Player p = new Player();
        p.guid = 11;
        p.faction = 1;
        p.relocate(1f, 2f, 3f, 0f);
        SummonEffects.summon(eng, p, 4277);
        Creature g = p.lastSummon();
        assertNotNull(g);
        assertTrue(map.creatures.containsKey(g.guid));
        assertEquals(p.guid, g.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY));
    }

    @Test
    void summonPetWhenWarlockAndMapBoundShouldPlaceImpBody() {
        SpellEngine eng = new SpellEngine();
        GameMap map = new GameMap(0, 0);
        eng.bindEffectMap(map);
        Player lock = new Player();
        lock.clazz = Player.CLASS_WARLOCK;
        lock.guid = 22;
        lock.faction = 1;
        lock.relocate(0f, 0f, 0f, 0f);
        PetEffects.summonPet(eng, lock, 416);
        assertNotNull(lock.pet);
        assertTrue(lock.pet.guid != 0);
        Creature body = map.creatures.get(lock.pet.guid);
        assertNotNull(body);
        assertEquals(lock.guid, body.getGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY));
        assertEquals(lock.guid, body.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY));
    }
}
