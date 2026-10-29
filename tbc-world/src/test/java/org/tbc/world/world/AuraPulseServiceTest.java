package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

/** Characterization: empty map list is a no-op (no NPE). */
class AuraPulseServiceTest {
    @Test
    void tickMapsWhenEmptyShouldNoOp() {
        SpellEngine spells = new SpellEngine();
        AuraPulseService.tickMaps(List.of(), spells, () -> 0L, (map, inst) -> null);
    }
}
