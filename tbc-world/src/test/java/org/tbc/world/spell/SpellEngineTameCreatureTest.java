package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;
import org.tbc.world.spell.effects.EffectTable;
import org.tbc.world.spell.effects.PetEffects;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-082 — SPELL_EFFECT_TAMECREATURE (55). Tame Beast 13481.
 * CMaNGOS EffectTameCreature: hunter caster, pet from creature target, ForcedDespawn target.
 */
class SpellEngineTameCreatureTest {
    @Test
    void applyTameCreatureWhenHunterShouldCreatePetAndDespawnBeast() {
        SpellEngine eng = new SpellEngine();
        List<Creature> despawned = new ArrayList<>();
        eng.rules.scripts = new SpellRules.ScriptStart() {
            @Override
            public void spell(Unit caster, Unit target, int spellId) {
            }

            @Override
            public void event(Unit caster, Unit target, int eventId) {
            }

            @Override
            public void despawn(GameMap on, Creature c, int delayMs) {
                despawned.add(c);
            }
        };
        assertTrue(EffectTable.known(SpellEngine.EFFECT_TAME_CREATURE));
        Player hunter = new Player();
        hunter.clazz = Player.CLASS_HUNTER;
        Creature beast = new Creature();
        beast.entry = 26037;
        beast.level = 10;
        beast.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        beast.setHealth(100);
        SpellEngine.SpellInfo tame = new SpellEngine.SpellInfo(
                13481, SpellEngine.EFFECT_TAME_CREATURE, 0, 0, 0, 0, 0, 0f);
        eng.apply(hunter, beast, tame);
        assertNotNull(hunter.pet);
        assertEquals(26037, hunter.pet.entry);
        assertEquals(10, hunter.pet.level);
        assertTrue(hunter.pet.summoned);
        assertEquals(List.of(beast), despawned, "ForcedDespawn, which also brings it back later");
    }

    @Test
    void applyTameCreatureWhenNonHunterOrNonCreatureShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        SpellEngine.SpellInfo tame = new SpellEngine.SpellInfo(
                13481, SpellEngine.EFFECT_TAME_CREATURE, 0, 0, 0, 0, 0, 0f);
        Player warrior = new Player();
        warrior.clazz = 1;
        Creature beast = new Creature();
        beast.entry = 26037;
        beast.setHealth(50);
        eng.apply(warrior, beast, tame);
        assertNull(warrior.pet);
        assertEquals(50, beast.health());
        eng.apply(new Creature(), beast, tame);
        assertEquals(50, beast.health());
        Player hunter = new Player();
        hunter.clazz = Player.CLASS_HUNTER;
        eng.apply(hunter, hunter, tame);
        assertNull(hunter.pet);
        Creature none = new Creature();
        none.entry = 0;
        none.setHealth(40);
        eng.apply(hunter, none, tame);
        assertNull(hunter.pet);
        assertEquals(40, none.health());
        PetEffects.tameCreature(eng, null, beast);
        PetEffects.tameCreature(eng, hunter, null);
    }
}
