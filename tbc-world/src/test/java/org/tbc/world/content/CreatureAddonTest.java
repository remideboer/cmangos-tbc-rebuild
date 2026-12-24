package org.tbc.world.content;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CreatureAddonTest {
    @Test
    void theAurasColumnHoldsSpellIdsWithSpaces() {
        assertEquals(List.of(7939, 22766), CreatureAddon.spells("7939 22766"));
        assertEquals(List.of(8876), CreatureAddon.spells("  8876  "));
    }

    @Test
    void anEmptyColumnOrRubbishGivesNone() {
        assertEquals(List.of(), CreatureAddon.spells(null));
        assertEquals(List.of(), CreatureAddon.spells(" "));
        assertEquals(List.of(12544), CreatureAddon.spells("0 x 12544"));
    }
}
