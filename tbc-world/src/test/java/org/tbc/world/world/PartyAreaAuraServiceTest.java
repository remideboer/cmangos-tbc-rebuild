package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

/** Characterization: empty map list is a no-op. */
class PartyAreaAuraServiceTest {
    @Test
    void updateWhenEmptyShouldNoOp() {
        PartyAreaAuraService.update(List.of(), new SpellEngine());
    }
}
