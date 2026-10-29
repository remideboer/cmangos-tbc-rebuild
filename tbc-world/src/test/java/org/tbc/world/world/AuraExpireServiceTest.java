package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

/** Characterization: empty map list is a no-op. */
class AuraExpireServiceTest {
    @Test
    void expireMapsWhenEmptyShouldNoOp() {
        AuraExpireService.expireMaps(List.of(), new SpellEngine(), () -> 0L);
    }
}
