package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;
import org.junit.jupiter.api.Test;
import org.tbc.world.spell.effects.EffectTable;
import org.tbc.world.spell.effects.PetEffects;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL26-067 — SPELL_EFFECT_FEED_PET (101). Feed Pet 6991 consumes one food. */
class SpellEngineFeedPetTest {
    @Test
    void applyFeedPetWhenLivingPetAndFoodShouldConsumeOne() {
        SpellEngine eng = new SpellEngine();
        assertTrue(EffectTable.known(SpellEngine.EFFECT_FEED_PET));
        Player caster = new Player();
        Creature boar = beast(caster);
        eng.putTemplate(1539, SpellEngine.EFFECT_APPLY_AURA, 24, 1, 0, 10_000, 10_000, 0f, 0, 0, 0, 20_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 0, 0);
        eng.rules.petCare.putFood(117, 1, 5);
        Item food = new Item(1, 117);
        food.count = 2;
        caster.items.put(1, food);
        caster.setSpellItemTarget(food);
        SpellEngine.SpellInfo feed = new SpellEngine.SpellInfo(
                6991, SpellEngine.EFFECT_FEED_PET, 0, 0, 0, 0, 0, 0f, 1539);
        eng.apply(caster, new Creature(), feed);
        assertEquals(1, food.count);
        assertTrue(caster.items.containsKey(1));
        assertTrue(boar.hasAura(1539));
        food.count = 1;
        eng.apply(caster, new Creature(), feed);
        assertEquals(0, food.count);
        assertFalse(caster.items.containsKey(1));
    }

    private static Creature beast(Player owner) {
        Creature body = new Creature();
        body.playerControlledPet = true;
        body.level = 5;
        body.setHealth(100);
        owner.pet = new Pet();
        owner.pet.summoned = true;
        owner.pet.bindBody(body);
        return body;
    }

    @Test
    void applyFeedPetWhenMissingPetFoodOrNonPlayerShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        Item food = new Item(2, 117);
        food.count = 1;
        caster.items.put(2, food);
        caster.setSpellItemTarget(food);
        SpellEngine.SpellInfo feed = new SpellEngine.SpellInfo(
                6991, SpellEngine.EFFECT_FEED_PET, 0, 0, 0, 0, 0, 0f, 1539);
        eng.apply(caster, new Creature(), feed);
        assertEquals(1, food.count);
        Pet dead = new Pet();
        dead.summoned = false;
        caster.pet = dead;
        eng.apply(caster, new Creature(), feed);
        assertEquals(1, food.count);
        beast(caster);
        eng.apply(new Creature(), new Creature(), feed);
        assertEquals(1, food.count);
        PetEffects.feedPet(eng, null, food, 1539, 0L);
        PetEffects.feedPet(eng, caster, null, 1539, 0L);
        Item empty = new Item(3, 117);
        empty.count = 0;
        PetEffects.feedPet(eng, caster, empty, 1539, 0L);
        assertEquals(1, food.count);
        assertTrue(caster.items.containsKey(2));
    }

    /** Without any food named the cast ends at once, and the player hears why. */
    @Test
    void castFeedPetOnNothingShouldBeRefusedWithAReason() {
        World world = World.inMemory();
        Player p = new Player();
        p.setHealth(100);
        beast(p);
        p.spells.add(6991);
        world.spells.putTemplate(6991, SpellEngine.EFFECT_FEED_PET, 0, 0, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1539);
        List<Integer> opcodes = new ArrayList<>();
        List<byte[]> payloads = new ArrayList<>();
        assertFalse(world.spells.cast(p, world.map(0, 0), 0, 6991, 1, new WowBuffer(new byte[4]),
                (opcode, payload) -> {
                    opcodes.add(opcode);
                    payloads.add(payload);
                }));
        assertEquals(List.of(Opcodes.SMSG_CAST_RESULT), opcodes);
        assertEquals(SpellEngine.SPELL_FAILED_BAD_TARGETS, payloads.get(0)[4]);
    }
}
