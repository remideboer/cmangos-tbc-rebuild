package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** AreaAura party copies: players plus player-controlled pets, without scanning every creature. */
class PartyAreaAuraServiceTest {
    @Test
    void updateWhenEmptyShouldNoOp() {
        PartyAreaAuraService.update(List.of(), new SpellEngine());
    }

    @Test
    void mapShouldIndexPetsAndPlayerControlledCreaturesOnly() {
        GameMap map = new GameMap(0, 0);
        Creature mob = creature(1);
        Creature pet = creature(2);
        pet.pet = true;
        pet.playerControlledPet = true;
        map.add(mob);
        map.add(pet);
        assertEquals(List.of(pet), List.copyOf(map.controlledPets()));
        map.remove(pet);
        assertTrue(map.controlledPets().isEmpty());
    }

    /** Micro-benchmark: 200 000 world creatures; was a full scan per tick (≈5-6 ms per tick in the lab). */
    @Test
    void updateWithAFullWorldShouldNotScanEveryCreature() {
        GameMap map = new GameMap(0, 0);
        for (int i = 0; i < 200_000; i++) {
            Creature c = creature(10 + i);
            c.relocate(i % 5000, i / 5000, 0, 0);
            map.add(c);
        }
        SpellEngine spells = new SpellEngine();
        PartyAreaAuraService.update(List.of(map), spells);
        long start = System.nanoTime();
        for (int i = 0; i < 1_000; i++) {
            PartyAreaAuraService.update(List.of(map), spells);
        }
        long perTickUs = (System.nanoTime() - start) / 1_000 / 1_000;
        assertTrue(perTickUs < 200, "per tick " + perTickUs + " µs (a full scan of 200k creatures takes ms)");
    }

    private static Creature creature(long guid) {
        Creature c = new Creature();
        c.guid = 0xF130000000000000L | guid;
        return c;
    }
}
